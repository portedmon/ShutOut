package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.AppSettingsEntity
import com.example.data.BlockRepository
import com.example.data.BlockRuleEntity
import com.example.domain.AppLanguage
import com.example.domain.BlockRuleEngine
import com.example.domain.BlockTarget
import com.example.ui.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class ShutoutAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lastTriggerTimes = ConcurrentHashMap<String, Long>()

    @Volatile
    private var rulesByTarget: Map<BlockTarget, BlockRuleEntity> = emptyMap()

    @Volatile
    private var monitoredTargets: Set<BlockTarget> = emptySet()

    @Volatile
    private var currentSettings: AppSettingsEntity = AppSettingsEntity()

    @Volatile
    private var currentForegroundPackage: String = ""

    @Volatile
    private var activeViewingTarget: BlockTarget? = null

    private var currentShieldOverlay: View? = null
    private var partialBlackoutOverlay: View? = null
    private var lastBlackoutBounds: InstagramHomeBlackoutBounds? = null
    private var lastCurtainLanguage: AppLanguage? = null
    @Volatile
    private var isHomeBlackoutLatched: Boolean = false
    @Volatile
    private var latchedBlackoutBounds: InstagramHomeBlackoutBounds? = null

    private var reelsTabMaskView: View? = null
    private var lastReelsTabRect: BlackoutRect? = null
    private val inFeedReelMaskViews = mutableListOf<View>()
    private var lastInFeedRects: List<BlackoutRect> = emptyList()
    private var lastInFeedMaskLanguage: AppLanguage? = null

    private var isRefreshLoopScheduled = false
    private val periodicRefreshRunnable = object : Runnable {
        override fun run() {
            if (!isRefreshLoopScheduled) return
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            val isScreenOn = powerManager?.isInteractive ?: true
            if (isScreenOn) {
                evaluateCurrentApplicationWindow()
            }
            if (currentForegroundPackage in BlockTarget.INSTAGRAM_REELS.watchedPackages) {
                mainHandler.postDelayed(this, INSTAGRAM_REFRESH_INTERVAL_MS)
            } else {
                isRefreshLoopScheduled = false
            }
        }
    }

    private val repository: BlockRepository by lazy {
        BlockRepository.getInstance(applicationContext)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceScope.launch {
            repository.ensureInitialized()
            launch {
                repository.rulesFlow.collectLatest { rules ->
                    val now = System.currentTimeMillis()
                    val map = mutableMapOf<BlockTarget, BlockRuleEntity>()
                    val monitored = mutableSetOf<BlockTarget>()
                    for (rule in rules) {
                        val settled = BlockRuleEngine.resolveIfExpired(rule, now).updatedRule
                        val target = BlockTarget.fromId(settled.targetId) ?: continue
                        map[target] = settled
                        if (settled.dailyLimitMinutes >= 0) {
                            monitored.add(target)
                        }
                    }
                    rulesByTarget = map
                    monitoredTargets = monitored
                }
            }
            launch {
                repository.settingsFlow.collectLatest { settings ->
                    currentSettings = settings
                }
            }
            launch {
                runUsageTrackingLoop()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventPkg = event.packageName?.toString().orEmpty()
        // Ignore transient events from our own overlay or SystemUI/IME so overlays never flicker or disappear
        if (eventPkg == applicationContext.packageName ||
            eventPkg == "com.android.systemui" ||
            eventPkg.contains("inputmethod") ||
            eventPkg.contains("keyboard")
        ) {
            return
        }

        evaluateCurrentApplicationWindow()
    }

    private fun findActiveApplicationRoot(): Pair<String, AccessibilityNodeInfo>? {
        // Prefer scanning TYPE_APPLICATION windows so our own TYPE_ACCESSIBILITY_OVERLAY never shadows the app
        val appWindows = runCatching { windows }.getOrNull()
            ?.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .orEmpty()

        val preferredWindow = appWindows.firstOrNull { it.isActive || it.isFocused }
            ?: appWindows.firstOrNull()

        val windowRoot = preferredWindow?.root
        if (windowRoot != null) {
            val pkg = windowRoot.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg != applicationContext.packageName) {
                return pkg to windowRoot
            }
        }

        val fallbackRoot = rootInActiveWindow ?: return null
        val fallbackPkg = fallbackRoot.packageName?.toString().orEmpty()
        if (fallbackPkg.isBlank() || fallbackPkg == applicationContext.packageName) return null
        return fallbackPkg to fallbackRoot
    }

    private fun evaluateCurrentApplicationWindow() {
        val active = findActiveApplicationRoot() ?: return
        val (pkg, root) = active
        currentForegroundPackage = pkg

        if (pkg in BlockTarget.INSTAGRAM_REELS.watchedPackages) {
            ensureInstagramRefreshLoopRunning()
        } else {
            clearAllInstagramBlackouts()
        }

        val monitored = monitoredTargets
        if (monitored.isEmpty()) {
            activeViewingTarget = null
            clearAllInstagramBlackouts()
            return
        }

        val relevantPackage = pkg in BlockTarget.browserPackages ||
            monitored.any { pkg in it.watchedPackages }
        if (!relevantPackage) {
            activeViewingTarget = null
            return
        }

        val metrics = resources.displayMetrics
        val snapshot = TargetDetector.collectSnapshot(
            root = root,
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
        )
        // Skip transient empty frames mid-animation so overlays don't vanish briefly
        if (snapshot.size < 4 && pkg in BlockTarget.INSTAGRAM_REELS.watchedPackages) {
            return
        }

        val eval = TargetDetector.evaluateScreen(
            packageName = pkg,
            nodes = snapshot,
            monitoredTargets = monitored,
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
        )

        if (pkg in BlockTarget.INSTAGRAM_REELS.watchedPackages) {
            handleInstagramBlackoutIfNeeded(eval)
        }

        val matchedTarget = eval.detectedTarget
        activeViewingTarget = matchedTarget
        if (matchedTarget == null) return

        val isPartialBlackoutHandlingPhotos = eval.isInstagramHomeFeed &&
            matchedTarget == BlockTarget.INSTAGRAM_PHOTOS &&
            shouldUseInstagramPartialBlackout()
        if (isPartialBlackoutHandlingPhotos) {
            return
        }

        val now = System.currentTimeMillis()
        val todayKey = BlockRuleEngine.todayDateKey(now)
        val rule = rulesByTarget[matchedTarget] ?: return
        val isAtLimit = BlockRuleEngine.isCurrentlyAtOrOverLimit(rule, todayKey)
        if (!isAtLimit) {
            return
        }

        val lastTriggered = lastTriggerTimes[matchedTarget.id] ?: 0L
        if (now - lastTriggered < DEBOUNCE_MILLIS) return
        lastTriggerTimes[matchedTarget.id] = now

        serviceScope.launch {
            val outcome = repository.recordAttemptDetected(matchedTarget, now)
            if (outcome.shouldBlock) {
                val settings = currentSettings
                mainHandler.post {
                    clearAllInstagramBlackouts()
                    enforceBlockAction(matchedTarget, outcome.wasRelapseReset, rule.dailyLimitMinutes, settings)
                }
            }
        }
    }

    private fun ensureInstagramRefreshLoopRunning() {
        if (!isRefreshLoopScheduled) {
            isRefreshLoopScheduled = true
            mainHandler.postDelayed(periodicRefreshRunnable, INSTAGRAM_REFRESH_INTERVAL_MS)
        }
    }

    private suspend fun runUsageTrackingLoop() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        while (serviceScope.isActive) {
            delay(1000L)
            val isScreenOn = powerManager?.isInteractive ?: true
            if (!isScreenOn) continue

            val pkg = currentForegroundPackage
            val monitored = monitoredTargets
            if (pkg.isBlank() || monitored.isEmpty()) continue

            val relevantPackage = pkg in BlockTarget.browserPackages ||
                monitored.any { pkg in it.watchedPackages }
            if (!relevantPackage) continue

            val target = activeViewingTarget ?: continue
            val rule = rulesByTarget[target] ?: continue
            if (rule.dailyLimitMinutes <= 0) continue

            val now = System.currentTimeMillis()
            val outcome = repository.recordUsageTick(target, 1000L, now)
            if (outcome.shouldBlock) {
                val lastTriggered = lastTriggerTimes[target.id] ?: 0L
                if (now - lastTriggered >= DEBOUNCE_MILLIS) {
                    lastTriggerTimes[target.id] = now
                    val settings = currentSettings
                    mainHandler.post {
                        clearAllInstagramBlackouts()
                        enforceBlockAction(target, outcome.wasRelapseReset, rule.dailyLimitMinutes, settings)
                    }
                }
            }
        }
    }

    private fun isTargetBlockedRightNow(target: BlockTarget): Boolean {
        val now = System.currentTimeMillis()
        val todayKey = BlockRuleEngine.todayDateKey(now)
        val rule = rulesByTarget[target] ?: return false
        return BlockRuleEngine.isCurrentlyAtOrOverLimit(rule, todayKey)
    }

    private fun shouldUseInstagramPartialBlackout(): Boolean {
        val settings = currentSettings
        if (!settings.useInstagramPartialBlackout) return false
        return isTargetBlockedRightNow(BlockTarget.INSTAGRAM_REELS) ||
            isTargetBlockedRightNow(BlockTarget.INSTAGRAM_PHOTOS)
    }

    private fun handleInstagramBlackoutIfNeeded(eval: DetectionEvaluation) {
        val blackoutActive = shouldUseInstagramPartialBlackout()
        val reelsBlocked = isTargetBlockedRightNow(BlockTarget.INSTAGRAM_REELS)

        val effectiveBounds: InstagramHomeBlackoutBounds? = when {
            !blackoutActive -> {
                isHomeBlackoutLatched = false
                latchedBlackoutBounds = null
                null
            }
            eval.isInstagramHomeFeed && eval.blackoutBounds != null -> {
                isHomeBlackoutLatched = true
                latchedBlackoutBounds = eval.blackoutBounds
                eval.blackoutBounds
            }
            eval.isConfirmedNonHomeInstagram -> {
                isHomeBlackoutLatched = false
                latchedBlackoutBounds = null
                null
            }
            isHomeBlackoutLatched && latchedBlackoutBounds != null -> {
                // Keep lower Home blackout latched across ambiguous scroll/animation frames until another screen is confirmed
                latchedBlackoutBounds
            }
            else -> null
        }

        val tabMask = when {
            !reelsBlocked -> null
            eval.reelsTabMask != null -> eval.reelsTabMask
            !eval.isConfirmedNonHomeInstagram && isHomeBlackoutLatched -> lastReelsTabRect
            else -> null
        }

        val feedReelMasks = if (reelsBlocked && effectiveBounds == null) eval.inFeedReelMasks else emptyList()

        mainHandler.post {
            if (effectiveBounds != null) {
                showOrUpdatePartialBlackoutOverlay(effectiveBounds)
            } else {
                removePartialBlackoutOverlay()
            }

            updateReelsTabMask(tabMask)
            updateInFeedReelMasks(feedReelMasks)
        }
    }

    override fun onInterrupt() {
        isRefreshLoopScheduled = false
        mainHandler.removeCallbacks(periodicRefreshRunnable)
        removeShieldOverlay()
        clearAllInstagramBlackouts()
    }

    override fun onDestroy() {
        isRefreshLoopScheduled = false
        mainHandler.removeCallbacks(periodicRefreshRunnable)
        removeShieldOverlay()
        clearAllInstagramBlackouts()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun enforceBlockAction(
        target: BlockTarget,
        wasRelapseReset: Boolean,
        limitMinutes: Int,
        settings: AppSettingsEntity,
    ) {
        if (settings.goHomeOnBlock ||
            target == BlockTarget.GOOGLE_DISCOVER ||
            target == BlockTarget.X_TIMELINE
        ) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }

        if (settings.showInterceptionOverlay) {
            showInterceptionOverlay(target, wasRelapseReset, limitMinutes, settings.language)
        }
    }

    private fun clearAllInstagramBlackouts() {
        isHomeBlackoutLatched = false
        latchedBlackoutBounds = null
        removePartialBlackoutOverlay()
        updateReelsTabMask(null)
        updateInFeedReelMasks(emptyList())
    }

    private fun updateReelsTabMask(rect: BlackoutRect?) {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        if (rect == null) {
            val view = reelsTabMaskView ?: return
            reelsTabMaskView = null
            lastReelsTabRect = null
            runCatching { windowManager.removeViewImmediate(view) }
            return
        }

        if (reelsTabMaskView != null && lastReelsTabRect == rect) return

        val width = (rect.right - rect.left).coerceAtLeast(48)
        val height = (rect.bottom - rect.top).coerceAtLeast(48)
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = rect.left
            y = rect.top
        }

        val existing = reelsTabMaskView
        if (existing != null) {
            runCatching {
                windowManager.updateViewLayout(existing, params)
                lastReelsTabRect = rect
            }
            return
        }

        val tabCover = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF05070B"))
                cornerRadius = (8 * resources.displayMetrics.density)
                setStroke((1 * resources.displayMetrics.density).toInt(), Color.parseColor("#334155"))
            }
        }
        val iconText = TextView(this).apply {
            text = "×"
            setTextColor(Color.parseColor("#EF4444"))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        tabCover.addView(iconText)

        runCatching {
            windowManager.addView(tabCover, params)
            reelsTabMaskView = tabCover
            lastReelsTabRect = rect
        }
    }

    private fun updateInFeedReelMasks(rects: List<BlackoutRect>) {
        val lang = currentSettings.language
        val languageChanged = lastInFeedMaskLanguage != null && lastInFeedMaskLanguage != lang
        if (!languageChanged && rects == lastInFeedRects && inFeedReelMaskViews.size == rects.size) return
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return

        if (languageChanged) {
            for (view in inFeedReelMaskViews) {
                runCatching { windowManager.removeViewImmediate(view) }
            }
            inFeedReelMaskViews.clear()
            lastInFeedRects = emptyList()
        }

        while (inFeedReelMaskViews.size > rects.size) {
            val removed = inFeedReelMaskViews.removeAt(inFeedReelMaskViews.lastIndex)
            runCatching { windowManager.removeViewImmediate(removed) }
        }

        rects.forEachIndexed { index, rect ->
            val width = (rect.right - rect.left).coerceAtLeast(64)
            val height = (rect.bottom - rect.top).coerceAtLeast(64)
            val params = WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = rect.left
                y = rect.top
            }

            if (index < inFeedReelMaskViews.size) {
                runCatching {
                    windowManager.updateViewLayout(inFeedReelMaskViews[index], params)
                }
            } else {
                val maskView = createInFeedReelMaskView(lang)
                runCatching {
                    windowManager.addView(maskView, params)
                    inFeedReelMaskViews.add(maskView)
                }
            }
        }
        lastInFeedRects = rects
        lastInFeedMaskLanguage = lang
    }

    private fun createInFeedReelMaskView(lang: AppLanguage): View {
        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF05070B"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))

            val label = TextView(this@ShutoutAccessibilityService).apply {
                text = AppStrings.inFeedReelMaskLabel(lang)
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }
            addView(label)
        }
    }

    private fun showOrUpdatePartialBlackoutOverlay(bounds: InstagramHomeBlackoutBounds) {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val lang = currentSettings.language
        if (partialBlackoutOverlay != null && lastBlackoutBounds == bounds && lastCurtainLanguage == lang) {
            return
        }
        if (partialBlackoutOverlay != null && lastCurtainLanguage != lang) {
            removePartialBlackoutOverlay()
        }

        val heightPx = (bounds.coverBottomPx - bounds.coverTopPx).coerceAtLeast(120)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = bounds.coverTopPx
        }

        val existing = partialBlackoutOverlay
        if (existing != null) {
            runCatching {
                windowManager.updateViewLayout(existing, params)
                lastBlackoutBounds = bounds
                lastCurtainLanguage = lang
            }
            return
        }

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val curtain = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#FF05070B"))
            setPadding(dp(24), dp(16), dp(24), dp(16))
            isClickable = true
            isFocusable = false
            setOnTouchListener { _, _ -> true }
        }

        val badge = TextView(this).apply {
            text = AppStrings.curtainBadge(lang)
            setTextColor(Color.parseColor("#2DD4BF"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#134E4A"))
                cornerRadius = dp(99).toFloat()
            }
        }

        val message = TextView(this).apply {
            text = AppStrings.curtainMessage(lang)
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }

        curtain.addView(badge, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))
        curtain.addView(message)

        try {
            windowManager.addView(curtain, params)
            partialBlackoutOverlay = curtain
            lastBlackoutBounds = bounds
            lastCurtainLanguage = lang
        } catch (_: Throwable) {
        }
    }

    private fun removePartialBlackoutOverlay() {
        val view = partialBlackoutOverlay ?: return
        partialBlackoutOverlay = null
        lastBlackoutBounds = null
        lastCurtainLanguage = null
        try {
            val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            windowManager?.removeViewImmediate(view)
        } catch (_: Throwable) {
        }
    }

    private fun showInterceptionOverlay(
        target: BlockTarget,
        wasRelapseReset: Boolean,
        limitMinutes: Int,
        lang: AppLanguage,
    ) {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        removeShieldOverlay()

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val accentColor = if (wasRelapseReset) Color.parseColor("#EF4444") else Color.parseColor("#2DD4BF")
        val badgeBgColor = if (wasRelapseReset) Color.parseColor("#451A1A") else Color.parseColor("#134E4A")
        val targetDisplayName = AppStrings.targetDisplayName(target, lang)

        val backdrop = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#CC070B14"))
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(2), accentColor)
            }
        }

        val badge = TextView(this).apply {
            text = AppStrings.shieldOverlayBadge(wasRelapseReset, lang)
            setTextColor(accentColor)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setColor(badgeBgColor)
                cornerRadius = dp(99).toFloat()
            }
        }

        val title = TextView(this).apply {
            text = AppStrings.shieldOverlayTitle(targetDisplayName, lang)
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(16), 0, dp(8))
        }

        val body = TextView(this).apply {
            text = AppStrings.shieldOverlayBody(wasRelapseReset, limitMinutes, lang)
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 14f
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, 0, 0, dp(20))
        }

        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        val dismissButton = Button(this).apply {
            text = AppStrings.closeButton(lang)
            setTextColor(Color.parseColor("#94A3B8"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener {
                removeShieldOverlay()
            }
        }

        val homeButton = Button(this).apply {
            text = AppStrings.goHomeButton(lang)
            setTextColor(Color.parseColor("#0F172A"))
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(accentColor)
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener {
                removeShieldOverlay()
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(12), 0)
        }

        buttonsRow.addView(dismissButton)
        buttonsRow.addView(spacer)
        buttonsRow.addView(homeButton)

        card.addView(badge, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))
        card.addView(title)
        card.addView(body)
        card.addView(buttonsRow)

        backdrop.addView(card, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT,
        ).apply {
            dimAmount = 0.55f
            gravity = Gravity.CENTER
        }

        try {
            windowManager.addView(backdrop, params)
            currentShieldOverlay = backdrop
        } catch (_: Throwable) {
        }
    }

    private fun removeShieldOverlay() {
        val view = currentShieldOverlay ?: return
        currentShieldOverlay = null
        try {
            val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            windowManager?.removeViewImmediate(view)
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val DEBOUNCE_MILLIS = 1500L
        private const val INSTAGRAM_REFRESH_INTERVAL_MS = 280L
    }
}
