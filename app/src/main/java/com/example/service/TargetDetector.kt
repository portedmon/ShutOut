package com.example.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.example.domain.BlockTarget
import kotlin.math.abs

data class UiNodeSnapshot(
    val viewId: String,
    val className: String,
    val text: String,
    val contentDescription: String,
    val isSelected: Boolean,
    val isFocused: Boolean,
    val boundsLeft: Int = 0,
    val boundsTop: Int = 0,
    val boundsRight: Int = 0,
    val boundsBottom: Int = 0,
    val depth: Int = 0,
    val parentIndex: Int = -1,
)

data class BlackoutRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val blockTouches: Boolean,
    val label: String,
)

data class InstagramHomeBlackoutBounds(
    val coverTopPx: Int,
    val coverBottomPx: Int,
)

data class DetectionEvaluation(
    val detectedTarget: BlockTarget? = null,
    val isInstagramHomeFeed: Boolean = false,
    val isConfirmedNonHomeInstagram: Boolean = false,
    val blackoutBounds: InstagramHomeBlackoutBounds? = null,
    val reelsTabMask: BlackoutRect? = null,
    val inFeedReelMasks: List<BlackoutRect> = emptyList(),
)

object TargetDetector {
    private const val MAX_TRAVERSAL_NODES = 1200
    private const val MAX_TRAVERSAL_DEPTH = 24
    private val REEL_WORD_REGEX = Regex("\\breels?\\b", RegexOption.IGNORE_CASE)

    fun collectSnapshot(
        root: AccessibilityNodeInfo?,
        screenWidthPx: Int = 0,
        screenHeightPx: Int = 0,
    ): List<UiNodeSnapshot> {
        if (root == null) return emptyList()
        val result = ArrayList<UiNodeSnapshot>(160)
        val queue = ArrayDeque<Triple<AccessibilityNodeInfo, Int, Int>>()
        queue.add(Triple(root, 0, -1))
        val rect = Rect()

        while (queue.isNotEmpty() && result.size < MAX_TRAVERSAL_NODES) {
            val (node, depth, parentIdx) = queue.removeFirst()
            node.getBoundsInScreen(rect)
            if (depth > 0) {
                val hasWidth = rect.right > rect.left
                val hasHeight = rect.bottom > rect.top
                if (screenWidthPx > 0 && hasWidth && (rect.right <= 0 || rect.left >= screenWidthPx)) {
                    continue
                }
                if (screenHeightPx > 0 && hasHeight && (rect.bottom <= 0 || rect.top >= screenHeightPx)) {
                    continue
                }
            }
            val currentIdx = result.size
            result.add(
                UiNodeSnapshot(
                    viewId = node.viewIdResourceName.orEmpty().lowercase(),
                    className = node.className?.toString().orEmpty().lowercase(),
                    text = node.text?.toString().orEmpty().trim(),
                    contentDescription = node.contentDescription?.toString().orEmpty().trim(),
                    isSelected = node.isSelected,
                    isFocused = node.isFocused,
                    boundsLeft = rect.left,
                    boundsTop = rect.top,
                    boundsRight = rect.right,
                    boundsBottom = rect.bottom,
                    depth = depth,
                    parentIndex = parentIdx,
                )
            )
            if (depth < MAX_TRAVERSAL_DEPTH) {
                val childCount = node.childCount
                for (i in 0 until childCount) {
                    val child = node.getChild(i) ?: continue
                    queue.add(Triple(child, depth + 1, currentIdx))
                }
            }
        }
        return result
    }

    fun evaluateScreen(
        packageName: String,
        nodes: List<UiNodeSnapshot>,
        monitoredTargets: Set<BlockTarget>,
        screenWidthPx: Int = 1080,
        screenHeightPx: Int = 2400,
    ): DetectionEvaluation {
        if (monitoredTargets.isEmpty()) return DetectionEvaluation()

        if (packageName in BlockTarget.browserPackages) {
            val browserTarget = detectInBrowser(nodes, monitoredTargets)
            return DetectionEvaluation(detectedTarget = browserTarget)
        }

        // X (Twitter): block the entire X app
        if (BlockTarget.X_TIMELINE in monitoredTargets &&
            packageName in BlockTarget.X_TIMELINE.watchedPackages
        ) {
            return DetectionEvaluation(detectedTarget = BlockTarget.X_TIMELINE)
        }

        if (nodes.isEmpty()) return DetectionEvaluation()

        if (BlockTarget.YOUTUBE_SHORTS in monitoredTargets &&
            packageName in BlockTarget.YOUTUBE_SHORTS.watchedPackages
        ) {
            if (isYouTubeShorts(nodes)) {
                return DetectionEvaluation(detectedTarget = BlockTarget.YOUTUBE_SHORTS)
            }
        }

        if (packageName in BlockTarget.INSTAGRAM_REELS.watchedPackages) {
            // 1. Fullscreen Reels player or selected Reels tab -> immediate full shutout
            if (BlockTarget.INSTAGRAM_REELS in monitoredTargets &&
                isFullscreenInstagramReels(nodes, screenHeightPx)
            ) {
                return DetectionEvaluation(
                    detectedTarget = BlockTarget.INSTAGRAM_REELS,
                    isConfirmedNonHomeInstagram = true,
                )
            }

            // 2. Stories viewer -> block only if INSTAGRAM_STORIES is monitored
            val inStoriesViewer = isInstagramStories(nodes)
            if (inStoriesViewer) {
                return DetectionEvaluation(
                    detectedTarget = if (BlockTarget.INSTAGRAM_STORIES in monitoredTargets) {
                        BlockTarget.INSTAGRAM_STORIES
                    } else {
                        null
                    },
                    isConfirmedNonHomeInstagram = true,
                )
            }

            // 3. Home / Explore / Profile surfaces -> keep Instagram open while masking Reels button & Home feed
            val onHome = isInstagramHomeSurface(nodes, screenHeightPx, screenWidthPx)
            val confirmedNonHome = !onHome && isConfirmedNonHomeInstagramScreen(nodes, screenHeightPx, screenWidthPx)
            val onExplore = isInstagramExploreSurface(nodes, screenHeightPx)

            val reelsTabMask = if (BlockTarget.INSTAGRAM_REELS in monitoredTargets) {
                findInstagramReelsTabMask(nodes, screenHeightPx)
            } else {
                null
            }

            val inFeedReelMasks = if (BlockTarget.INSTAGRAM_REELS in monitoredTargets && onExplore) {
                findInFeedReelMasks(nodes, screenWidthPx, screenHeightPx, isHomeSurface = false)
            } else {
                emptyList()
            }

            if (onHome) {
                val blackout = computeInstagramHomeBlackout(nodes, screenHeightPx)
                val target = if (BlockTarget.INSTAGRAM_PHOTOS in monitoredTargets) {
                    BlockTarget.INSTAGRAM_PHOTOS
                } else {
                    null
                }
                return DetectionEvaluation(
                    detectedTarget = target,
                    isInstagramHomeFeed = true,
                    isConfirmedNonHomeInstagram = false,
                    blackoutBounds = blackout,
                    reelsTabMask = reelsTabMask,
                    inFeedReelMasks = emptyList(),
                )
            }

            if (BlockTarget.INSTAGRAM_PHOTOS in monitoredTargets && isInstagramPhotosFeed(nodes)) {
                return DetectionEvaluation(
                    detectedTarget = BlockTarget.INSTAGRAM_PHOTOS,
                    isConfirmedNonHomeInstagram = confirmedNonHome,
                    reelsTabMask = reelsTabMask,
                    inFeedReelMasks = inFeedReelMasks,
                )
            }

            return DetectionEvaluation(
                isConfirmedNonHomeInstagram = confirmedNonHome,
                reelsTabMask = reelsTabMask,
                inFeedReelMasks = inFeedReelMasks,
            )
        }

        if (BlockTarget.GOOGLE_DISCOVER in monitoredTargets &&
            packageName in BlockTarget.GOOGLE_DISCOVER.watchedPackages
        ) {
            if (isGoogleDiscover(nodes)) {
                return DetectionEvaluation(detectedTarget = BlockTarget.GOOGLE_DISCOVER)
            }
        }

        return DetectionEvaluation()
    }

    fun detectBlockedTarget(
        packageName: String,
        nodes: List<UiNodeSnapshot>,
        activeTargets: Set<BlockTarget>,
    ): BlockTarget? = evaluateScreen(packageName, nodes, activeTargets).detectedTarget

    internal fun isYouTubeShorts(nodes: List<UiNodeSnapshot>): Boolean {
        val shortsViewIds = listOf(
            "reel_recycler",
            "reel_player_page_container",
            "reel_watch_fragment_root",
            "shorts_player",
            "shorts_video_container",
            "reel_pivot_button",
            "shorts_pivot_button",
            "reel_dyn_share",
            "reel_progress_bar",
        )
        for (node in nodes) {
            if (shortsViewIds.any { node.viewId.contains(it) }) return true
            if (node.isSelected &&
                (node.contentDescription.equals("Shorts", ignoreCase = true) ||
                    node.contentDescription == "ショート" ||
                    node.contentDescription == "쇼츠" ||
                    node.text.equals("Shorts", ignoreCase = true) ||
                    node.text == "ショート" ||
                    node.text == "쇼츠")
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Returns true ONLY when the user has entered the Reels tab or a fullscreen Reels player
     * (opened from Reels tab, Home feed tap, Search, Explore, Profile, or DM).
     * Carefully avoids false positives on Instagram Home / Stories / Explore grid / Profile / DM.
     */
    internal fun isFullscreenInstagramReels(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int = 2400,
    ): Boolean {
        val visibleNodes = nodes.filter { it.boundsRight > it.boundsLeft && it.boundsBottom > it.boundsTop }
        val activeNodes = if (visibleNodes.isNotEmpty()) visibleNodes else nodes

        // 1. Stories viewer is NEVER Reels
        if (isInstagramStories(activeNodes)) return false

        // 2. Explicit Reels tab selected in bottom bar
        val bottomTabTop = (screenHeightPx * 0.80f).toInt()
        val reelsTabSelected = activeNodes.any { node ->
            node.isSelected &&
                (node.contentDescription.contains("Reels", ignoreCase = true) ||
                    node.contentDescription.contains("リール") ||
                    node.contentDescription.contains("릴스"))
        }
        if (reelsTabSelected) return true

        // 3. Exclude Instagram Home and DM screens BEFORE checking clips_* ids (Home feed posts may carry clips_media_component)
        val topHeaderBottom = (screenHeightPx * 0.18f).toInt()
        val homeTabSelected = activeNodes.any { node ->
            node.isSelected && node.boundsTop >= bottomTabTop && (
                node.contentDescription.equals("Home", ignoreCase = true) ||
                    node.contentDescription == "ホーム" ||
                    node.contentDescription == "홈"
                )
        }
        if (homeTabSelected) return false

        val hasHomeOrDmMarker = activeNodes.any { node ->
            node.viewId.contains("tray_list_view") ||
                node.viewId.contains("stories_tray") ||
                node.viewId.contains("reel_tray") ||
                node.viewId.contains("main_feed_listview") ||
                node.viewId.contains("feed_timeline") ||
                node.viewId.contains("direct_inbox") ||
                node.viewId.contains("direct_thread") ||
                node.viewId.contains("thread_fragment") ||
                node.viewId.contains("row_thread_item") ||
                node.text == "あなたのストーリー" ||
                node.text == "내 스토리" ||
                node.text.equals("Your story", ignoreCase = true) ||
                node.contentDescription.contains("あなたのストーリー") ||
                node.contentDescription.contains("내 스토리") ||
                node.contentDescription.contains("Your story", ignoreCase = true) ||
                (node.boundsTop in 0..topHeaderBottom && (
                    node.text.equals("For you", ignoreCase = true) ||
                        node.text.equals("Following", ignoreCase = true) ||
                        node.text == "おすすめ" ||
                        node.text == "フォロー中" ||
                        node.text == "추천" ||
                        node.text == "팔로잉"
                    ))
        }
        if (hasHomeOrDmMarker) return false

        // 4. Explicit fullscreen Reels viewer viewIds (wins even if Search/Explore/Profile stays in backstack)
        val fullscreenReelsIds = listOf(
            "clips_viewer",
            "clips_swipe_refresh",
            "reels_viewer",
            "clips_ufi",
            "clips_media_component",
            "clips_video_container",
        )
        if (activeNodes.any { node -> fullscreenReelsIds.any { node.viewId.contains(it) } }) {
            return true
        }

        // 5. Fullscreen Reel opened from Search/Explore/Profile/DM when viewIds are obfuscated:
        val hasTopReelsTitle = activeNodes.any { node ->
            node.boundsTop <= topHeaderBottom &&
                node.boundsBottom > 0 &&
                (node.text.equals("Reels", ignoreCase = true) ||
                    node.text.equals("Reel", ignoreCase = true) ||
                    node.text == "リール" ||
                    node.text == "릴스" ||
                    node.contentDescription.equals("Reels", ignoreCase = true) ||
                    node.contentDescription.equals("Reel", ignoreCase = true) ||
                    node.contentDescription == "リール" ||
                    node.contentDescription == "릴스")
        }
        val hasAudioOrTemplate = activeNodes.any { node ->
            node.text.contains("Original audio", ignoreCase = true) ||
                node.text.contains("元の音源") ||
                node.text.contains("オリジナル音源") ||
                node.text.contains("원본 오디오") ||
                node.contentDescription.contains("Original audio", ignoreCase = true) ||
                node.contentDescription.contains("元の音源") ||
                node.contentDescription.contains("원본 오디오") ||
                node.text.contains("Use template", ignoreCase = true) ||
                node.text.contains("テンプレートを使用") ||
                node.text.contains("템플릿 사용")
        }
        val hasVerticalActions = activeNodes.any {
            it.contentDescription.equals("Like", ignoreCase = true) ||
                it.contentDescription == "いいね！" ||
                it.contentDescription == "좋아요"
        } && activeNodes.any {
            it.contentDescription.equals("Comment", ignoreCase = true) ||
                it.contentDescription == "コメント" ||
                it.contentDescription == "댓글"
        }
        val hasTopSearchInput = activeNodes.any {
            it.className.contains("edittext") && it.boundsTop <= topHeaderBottom
        }
        val hasClipsOrReelOverlay = activeNodes.any { node ->
            node.boundsTop < bottomTabTop && (
                node.viewId.contains("clips") ||
                    REEL_WORD_REGEX.containsMatchIn(node.text) ||
                    REEL_WORD_REGEX.containsMatchIn(node.contentDescription) ||
                    node.text.contains("リール") ||
                    node.contentDescription.contains("リール") ||
                    node.text.contains("릴스") ||
                    node.contentDescription.contains("릴스")
                )
        }

        return (hasTopReelsTitle && (hasAudioOrTemplate || hasVerticalActions || !hasTopSearchInput)) ||
            (hasAudioOrTemplate && hasVerticalActions && !hasTopSearchInput) ||
            (hasVerticalActions && hasClipsOrReelOverlay && !hasTopSearchInput)
    }

    internal fun findInstagramReelsTabMask(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int,
    ): BlackoutRect? {
        val minTop = (screenHeightPx * 0.80f).toInt()
        val tabNode = nodes.firstOrNull { node ->
            val inBottomBar = node.boundsTop >= minTop &&
                node.boundsBottom > node.boundsTop &&
                node.boundsRight > node.boundsLeft &&
                (node.boundsBottom - node.boundsTop) <= (screenHeightPx * 0.16f).toInt()

            inBottomBar && (
                node.viewId.contains("clips_tab") ||
                    node.viewId.contains("reels_tab") ||
                    node.contentDescription.equals("Reels", ignoreCase = true) ||
                    node.contentDescription == "リール" ||
                    node.contentDescription == "릴스"
                )
        } ?: return null

        return BlackoutRect(
            left = tabNode.boundsLeft,
            top = tabNode.boundsTop,
            right = tabNode.boundsRight,
            bottom = tabNode.boundsBottom,
            blockTouches = true,
            label = "Reels",
        )
    }

    internal fun findInFeedReelMasks(
        nodes: List<UiNodeSnapshot>,
        screenWidthPx: Int,
        screenHeightPx: Int,
        isHomeSurface: Boolean = true,
    ): List<BlackoutRect> {
        // Locate Stories tray strictly so we NEVER black out Stories on Home
        val storiesTrayNode = nodes.firstOrNull { node ->
            (node.viewId.contains("tray_list_view") ||
                node.viewId.contains("stories_tray") ||
                node.viewId.contains("reel_tray") ||
                node.viewId.contains("story_tray")) &&
                node.boundsBottom > 0
        } ?: if (isHomeSurface) {
            // Fallback: horizontal Stories row in the upper 10%..44% of Home
            nodes.firstOrNull { node ->
                (node.className.contains("recyclerview") || node.className.contains("horizontalscrollview")) &&
                    node.boundsTop in (screenHeightPx * 0.07f).toInt()..(screenHeightPx * 0.30f).toInt() &&
                    node.boundsBottom in (screenHeightPx * 0.14f).toInt()..(screenHeightPx * 0.44f).toInt() &&
                    (node.boundsBottom - node.boundsTop) in 120..(screenHeightPx * 0.30f).toInt()
            }
        } else {
            null
        }

        // Also protect the "Your story" / "あなたのストーリー" / "내 스토리" region if tray ID is obfuscated
        val yourStoryBottom = nodes.firstOrNull { node ->
            node.boundsBottom in 1..(screenHeightPx * 0.44f).toInt() && (
                node.text == "あなたのストーリー" ||
                    node.text == "내 스토리" ||
                    node.text.equals("Your story", ignoreCase = true) ||
                    node.contentDescription.contains("あなたのストーリー") ||
                    node.contentDescription.contains("내 스토리") ||
                    node.contentDescription.contains("Your story", ignoreCase = true)
                )
        }?.let { it.boundsBottom + 24 }

        val hasStoriesHeaderOnScreen = storiesTrayNode != null || yourStoryBottom != null
        val minSafeTop = when {
            isHomeSurface && hasStoriesHeaderOnScreen -> (screenHeightPx * 0.22f).toInt()
            isHomeSurface -> (screenHeightPx * 0.12f).toInt()
            else -> (screenHeightPx * 0.10f).toInt()
        }
        val safeTop = maxOf(
            storiesTrayNode?.boundsBottom ?: 0,
            yourStoryBottom ?: 0,
            minSafeTop,
        )

        val tabBarTop = findBottomTabBarTop(nodes, screenHeightPx) ?: (screenHeightPx * 0.90f).toInt()

        val safeBottom = tabBarTop.coerceAtLeast(safeTop + 80)

        // Helper: ensure a node or its subtree is NOT part of the Stories tray!
        fun isInsideStoriesArea(n: UiNodeSnapshot): Boolean {
            if (n.boundsBottom in 1..safeTop) return true
            if (n.viewId.contains("reel_tray") ||
                n.viewId.contains("tray_list_view") ||
                n.viewId.contains("stories_tray") ||
                n.viewId.contains("story_tray") ||
                n.viewId.contains("reel_badge") ||
                n.viewId.contains("reel_ring")
            ) return true
            if (n.text == "あなたのストーリー" ||
                n.text == "내 스토리" ||
                n.text.equals("Your story", ignoreCase = true) ||
                n.contentDescription.contains("ストーリー") ||
                n.contentDescription.contains("스토리") ||
                n.contentDescription.contains("story", ignoreCase = true)
            ) return true
            return false
        }

        // ONLY match actual Reels (clips_* or explicit Reels/Video feed signals) — NEVER match Stories ("reel_tray"/"reel_badge") or bottom tab bar!
        val reelWordRegex = REEL_WORD_REGEX
        val reelSignalIndices = nodes.indices.filter { idx ->
            val n = nodes[idx]
            if (n.boundsTop >= tabBarTop) return@filter false
            if (n.viewId.contains("tab_bar") ||
                n.viewId.contains("clips_tab") ||
                n.viewId.contains("reels_tab")
            ) return@filter false
            if (isInsideStoriesArea(n)) return@filter false

            val hasReelViewId = n.viewId.contains("clips") ||
                n.viewId.contains("reel_player") ||
                n.viewId.contains("feed_reel") ||
                n.viewId.contains("row_feed_reel") ||
                n.viewId.contains("watch_more_reels") ||
                n.viewId.contains("simple_video") ||
                n.viewId.contains("feed_video") ||
                n.viewId.contains("video_player")

            val hasReelText = reelWordRegex.containsMatchIn(n.text) ||
                reelWordRegex.containsMatchIn(n.contentDescription) ||
                n.text.contains("リール") ||
                n.contentDescription.contains("リール") ||
                n.text.contains("릴스") ||
                n.contentDescription.contains("릴스") ||
                n.text.contains("元の音源") ||
                n.text.contains("オリジナル音源") ||
                n.text.contains("원본 오디오") ||
                n.text.contains("Original audio", ignoreCase = true) ||
                n.text.contains("Watch more reels", ignoreCase = true) ||
                n.text.contains("See more reels", ignoreCase = true) ||
                n.text.contains("Suggested reel", ignoreCase = true) ||
                n.text.contains("릴스 더 보기") ||
                n.text.contains("추천 릴스") ||
                n.text.contains("テンプレートを使用") ||
                n.text.contains("템플릿 사용") ||
                n.text.contains("Use template", ignoreCase = true) ||
                n.contentDescription.contains("Video by ", ignoreCase = true) ||
                n.contentDescription.contains("による動画") ||
                n.contentDescription.contains("さんの動画") ||
                n.contentDescription.contains("動画を再生") ||
                n.contentDescription.contains("님의 동영상") ||
                n.contentDescription.contains("동영상 재생")

            hasReelViewId || hasReelText
        }

        if (reelSignalIndices.isEmpty()) return emptyList()

        val rawRects = mutableListOf<BlackoutRect>()
        val minCardWidth = (screenWidthPx * 0.25f).toInt()
        val maxCardHeight = (screenHeightPx * 0.88f).toInt()

        for (signalIdx in reelSignalIndices) {
            val signalNode = nodes[signalIdx]
            var cursor = signalIdx
            var bestCard: UiNodeSnapshot? = null

            while (cursor in nodes.indices) {
                val candidate = nodes[cursor]
                val w = candidate.boundsRight - candidate.boundsLeft
                val h = candidate.boundsBottom - candidate.boundsTop
                val isViewportWrapper = candidate.boundsLeft <= (screenWidthPx * 0.05f).toInt() &&
                    candidate.boundsRight >= (screenWidthPx * 0.95f).toInt() &&
                    candidate.boundsTop <= (screenHeightPx * 0.08f).toInt() &&
                    h >= (screenHeightPx * 0.86f).toInt()
                val isFeedRoot = candidate.viewId.contains("feed_timeline") ||
                    candidate.viewId.contains("main_feed") ||
                    candidate.viewId.contains("explore_grid") ||
                    candidate.viewId.contains("swipe_refresh") ||
                    candidate.viewId.contains("android:id/content") ||
                    candidate.className.contains("viewpager") ||
                    isViewportWrapper ||
                    isInsideStoriesArea(candidate) ||
                    (candidate.className.contains("recyclerview") && h > (screenHeightPx * 0.65f).toInt())

                if (isFeedRoot) break

                val isReasonableCard = w >= minCardWidth && h in 140..maxCardHeight &&
                    candidate.boundsBottom > safeTop
                if (isReasonableCard) {
                    bestCard = candidate
                    if (candidate.viewId.contains("row_feed") ||
                        candidate.viewId.contains("media_group") ||
                        candidate.viewId.contains("media_container") ||
                        candidate.viewId.contains("video_container")
                    ) {
                        break
                    }
                }
                cursor = candidate.parentIndex
            }

            // If signal was inside a thin header/subtitle/badge row (< 320px), look for an adjacent or overlapping
            // large media ViewHolder strictly BELOW safeTop (never reaching up into the Stories tray!)
            val cardHeight = bestCard?.let { it.boundsBottom - it.boundsTop } ?: (signalNode.boundsBottom - signalNode.boundsTop)
            if (cardHeight < 320) {
                val anchorTop = bestCard?.boundsTop ?: signalNode.boundsTop
                val anchorBottom = bestCard?.boundsBottom ?: signalNode.boundsBottom
                val adjacentMedia = nodes.filter { candidate ->
                    val cw = candidate.boundsRight - candidate.boundsLeft
                    val ch = candidate.boundsBottom - candidate.boundsTop
                    val isViewportWrapper = candidate.boundsLeft <= (screenWidthPx * 0.05f).toInt() &&
                        candidate.boundsRight >= (screenWidthPx * 0.95f).toInt() &&
                        candidate.boundsTop <= (screenHeightPx * 0.08f).toInt() &&
                        ch >= (screenHeightPx * 0.86f).toInt()
                    val isLargeMedia = cw >= (screenWidthPx * 0.55f).toInt() &&
                        ch in 320..maxCardHeight &&
                        candidate.boundsTop >= safeTop - 20 &&
                        !isViewportWrapper &&
                        !isInsideStoriesArea(candidate) &&
                        !candidate.className.contains("viewpager") &&
                        !candidate.className.contains("recyclerview") &&
                        !candidate.viewId.contains("main_feed") &&
                        !candidate.viewId.contains("feed_timeline") &&
                        !candidate.viewId.contains("explore_grid") &&
                        !candidate.viewId.contains("android:id/content")
                    val isDirectlyBelow = candidate.boundsTop in (anchorBottom - 40)..(anchorBottom + 180)
                    val isDirectlyAbove = candidate.boundsBottom in (anchorTop - 180)..(anchorTop + 40) &&
                        candidate.boundsTop >= safeTop
                    val overlapsAnchor = candidate.boundsTop <= anchorBottom + 40 &&
                        candidate.boundsBottom >= anchorTop - 40 &&
                        candidate.boundsTop >= safeTop - 40
                    isLargeMedia && (isDirectlyBelow || isDirectlyAbove || overlapsAnchor)
                }.maxByOrNull { it.boundsBottom - it.boundsTop }
                if (adjacentMedia != null) {
                    val clampedTop = adjacentMedia.boundsTop.coerceAtLeast(safeTop)
                    val clampedBottom = adjacentMedia.boundsBottom.coerceAtMost(safeBottom)
                    if (clampedBottom - clampedTop >= 120) {
                        rawRects.add(
                            BlackoutRect(
                                left = adjacentMedia.boundsLeft.coerceAtLeast(0),
                                top = clampedTop,
                                right = adjacentMedia.boundsRight.coerceAtMost(screenWidthPx),
                                bottom = clampedBottom,
                                blockTouches = false,
                                label = "リール表示を遮断中",
                            )
                        )
                    }
                }
            }

            if (bestCard != null) {
                val clampedTop = bestCard.boundsTop.coerceAtLeast(safeTop)
                val clampedBottom = bestCard.boundsBottom.coerceAtMost(safeBottom)
                if (clampedBottom - clampedTop >= 90 && bestCard.boundsRight - bestCard.boundsLeft >= 120) {
                    rawRects.add(
                        BlackoutRect(
                            left = bestCard.boundsLeft.coerceAtLeast(0),
                            top = clampedTop,
                            right = bestCard.boundsRight.coerceAtMost(screenWidthPx),
                            bottom = clampedBottom,
                            blockTouches = false,
                            label = "リール表示を遮断中",
                        )
                    )
                }
            }
        }

        // Deduplicate overlapping rectangles
        val merged = mutableListOf<BlackoutRect>()
        for (rect in rawRects.sortedByDescending { (it.right - it.left) * (it.bottom - it.top) }) {
            val overlapsExisting = merged.any { existing ->
                val interLeft = maxOf(existing.left, rect.left)
                val interTop = maxOf(existing.top, rect.top)
                val interRight = minOf(existing.right, rect.right)
                val interBottom = minOf(existing.bottom, rect.bottom)
                interRight > interLeft && interBottom > interTop &&
                    abs(existing.top - rect.top) < 120
            }
            if (!overlapsExisting) {
                merged.add(rect)
            }
            if (merged.size >= 4) break
        }
        return merged
    }

    internal fun isInstagramStories(nodes: List<UiNodeSnapshot>): Boolean {
        val hasClipsMarker = nodes.any {
            it.viewId.contains("clips_viewer") || it.viewId.contains("clips_swipe_refresh")
        }
        if (hasClipsMarker) return false

        val storyIds = listOf(
            "reel_viewer_root",
            "reel_viewer_container",
            "reel_viewer_progress_bar",
            "stories_progress_bar",
            "reel_viewer_media_container",
            "story_viewer",
            "reel_viewer_header",
        )
        return nodes.any { node -> storyIds.any { node.viewId.contains(it) } }
    }

    private data class BottomBarState(
        val homeTabSelected: Boolean,
        val nonHomeTabSelected: Boolean,
    )

    private fun isHomeTabNode(node: UiNodeSnapshot): Boolean =
        node.viewId.contains("feed_tab") ||
            node.contentDescription.equals("Home", ignoreCase = true) ||
            node.contentDescription == "ホーム" ||
            node.contentDescription == "홈"

    private fun detectBottomBarState(
        nodes: List<UiNodeSnapshot>,
        screenWidthPx: Int,
        screenHeightPx: Int,
    ): BottomBarState {
        val bottomTabTop = (screenHeightPx * 0.80f).toInt()
        val maxTabHeight = (screenHeightPx * 0.16f).toInt()
        val maxSingleTabWidth = (screenWidthPx * 0.45f).toInt()
        val homeRightEdge = (screenWidthPx * 0.22f).toInt()

        val bottomNodes = nodes.filter { node ->
            val w = node.boundsRight - node.boundsLeft
            val h = node.boundsBottom - node.boundsTop
            node.boundsTop >= bottomTabTop &&
                h in 12..maxTabHeight &&
                w in 12..maxSingleTabWidth
        }

        val selectedNodes = bottomNodes.filter { it.isSelected }
        if (selectedNodes.isEmpty()) {
            return BottomBarState(homeTabSelected = false, nonHomeTabSelected = false)
        }

        var homeSelected = false
        var nonHomeSelected = false

        for (selected in selectedNodes) {
            val overlapsHomeLabel = bottomNodes.any { candidate ->
                isHomeTabNode(candidate) &&
                    candidate.boundsLeft >= selected.boundsLeft - 12 &&
                    candidate.boundsRight <= selected.boundsRight + 12 &&
                    candidate.boundsTop >= selected.boundsTop - 12 &&
                    candidate.boundsBottom <= selected.boundsBottom + 12
            }
            val insideLeftmostHomeSlot = selected.boundsLeft < homeRightEdge &&
                selected.contentDescription.isBlank() &&
                bottomNodes.none { !isHomeTabNode(it) && it.contentDescription.isNotBlank() && it.boundsLeft >= selected.boundsLeft - 12 && it.boundsRight <= selected.boundsRight + 12 }

            if (isHomeTabNode(selected) || overlapsHomeLabel || insideLeftmostHomeSlot) {
                homeSelected = true
            } else {
                nonHomeSelected = true
            }
        }

        return BottomBarState(
            homeTabSelected = homeSelected,
            nonHomeTabSelected = nonHomeSelected,
        )
    }

    internal fun isInstagramHomeSurface(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int = 2400,
        screenWidthPx: Int = 1080,
    ): Boolean {
        val visibleNodes = nodes.filter { it.boundsRight > it.boundsLeft && it.boundsBottom > it.boundsTop }
        val activeNodes = if (visibleNodes.isNotEmpty()) visibleNodes else nodes

        // Explicit fullscreen viewers or Create camera/gallery are never Home
        val blockingNonHomeMarkers = listOf(
            "clips_viewer",
            "clips_swipe_refresh",
            "reel_viewer_root",
            "reel_viewer_progress_bar",
            "gallery_grid",
            "creation_activity",
        )
        if (activeNodes.any { node -> blockingNonHomeMarkers.any { node.viewId.contains(it) } }) {
            return false
        }

        // 1. Trust bottom navigation active tab FIRST when present (handles Home <-> DM/Search/Profile SPAs cleanly)
        val bottomState = detectBottomBarState(activeNodes, screenWidthPx, screenHeightPx)
        if (bottomState.nonHomeTabSelected && !bottomState.homeTabSelected) {
            return false
        }
        if (bottomState.homeTabSelected && !bottomState.nonHomeTabSelected) {
            return true
        }

        // 2. If DM / Profile / Explore view markers exist without Home tab active, we are NOT on Home
        val otherTabMarkers = listOf(
            "direct_inbox",
            "direct_thread",
            "thread_fragment",
            "row_thread_item",
            "notes_tray",
            "profile_header",
            "profile_tabs_container",
            "explore_grid",
        )
        if (activeNodes.any { node -> otherTabMarkers.any { node.viewId.contains(it) } }) {
            return false
        }

        // 3. Fallback Home signals when bottom bar selection is unavailable (e.g. launch/animation frames)
        val topBarBottom = (screenHeightPx * 0.16f).toInt()
        val hasHomeHeaderOrStories = activeNodes.any { node ->
            node.text == "あなたのストーリー" ||
                node.text == "내 스토리" ||
                node.text.equals("Your story", ignoreCase = true) ||
                (node.boundsTop in 0..topBarBottom && (
                    node.text.equals("For you", ignoreCase = true) ||
                        node.text.equals("Following", ignoreCase = true) ||
                        node.text == "おすすめ" ||
                        node.text == "フォロー中" ||
                        node.text == "추천" ||
                        node.text == "팔로잉"
                    )) ||
                ((node.viewId.contains("tray_list_view") ||
                    node.viewId.contains("stories_tray") ||
                    node.viewId.contains("reel_tray") ||
                    node.viewId.contains("story_tray")) &&
                    node.boundsTop in 0..(screenHeightPx * 0.45f).toInt())
        }
        if (hasHomeHeaderOrStories) return true

        return activeNodes.any {
            it.viewId.contains("main_feed_listview") ||
                it.viewId.contains("feed_timeline")
        }
    }

    internal fun isInstagramExploreSurface(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int = 2400,
    ): Boolean {
        val bottomTabTop = (screenHeightPx * 0.80f).toInt()
        return nodes.any { it.viewId.contains("explore_grid") } ||
            nodes.any {
                it.isSelected && it.boundsTop >= bottomTabTop && (
                    it.contentDescription.contains("Explore", ignoreCase = true) ||
                        it.contentDescription.contains("検索と発見") ||
                        it.contentDescription == "検索" ||
                        it.contentDescription.contains("검색 및 탐색") ||
                        it.contentDescription == "검색"
                    )
            }
    }

    internal fun isInstagramPhotosFeed(nodes: List<UiNodeSnapshot>): Boolean {
        val nonFeedMarkers = listOf(
            "direct_inbox",
            "direct_thread",
            "thread_fragment",
            "row_thread_item",
            "profile_header",
            "profile_tabs_container",
            "clips_viewer",
            "clips_swipe_refresh",
            "reel_viewer_root",
            "reel_viewer_progress_bar",
            "creation_",
        )
        if (nodes.any { node -> nonFeedMarkers.any { node.viewId.contains(it) } }) {
            return false
        }

        val feedIds = listOf(
            "row_feed_photo",
            "row_feed_profile_header",
            "row_feed_media_notice",
            "feed_timeline",
            "main_feed_listview",
            "carousel_media_group",
            "explore_grid",
            "row_feed_button_like",
        )
        if (nodes.any { node -> feedIds.any { node.viewId.contains(it) } }) {
            return true
        }

        return nodes.any { node ->
            node.isSelected && (
                node.contentDescription.equals("Home", ignoreCase = true) ||
                    node.contentDescription == "ホーム" ||
                    node.contentDescription == "홈" ||
                    node.contentDescription.contains("Explore", ignoreCase = true) ||
                    node.contentDescription.contains("検索と発見") ||
                    node.contentDescription.contains("검색 및 탐색")
                )
        }
    }

    private fun findBottomTabBarTop(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int,
    ): Int? {
        val minTabBarTop = (screenHeightPx * 0.72f).toInt()
        val explicitTabBar = nodes.firstOrNull { node ->
            node.viewId.contains("tab_bar") && node.boundsTop > minTabBarTop
        }
        if (explicitTabBar != null) return explicitTabBar.boundsTop

        val minIconTop = (screenHeightPx * 0.80f).toInt()
        val maxIconHeight = (screenHeightPx * 0.16f).toInt()
        val tabIcons = nodes.filter { node ->
            val h = node.boundsBottom - node.boundsTop
            node.boundsTop >= minIconTop &&
                h in 24..maxIconHeight && (
                node.viewId.contains("clips_tab") ||
                    node.viewId.contains("reels_tab") ||
                    node.contentDescription.equals("Home", ignoreCase = true) ||
                    node.contentDescription == "ホーム" ||
                    node.contentDescription == "홈" ||
                    node.contentDescription.equals("Reels", ignoreCase = true) ||
                    node.contentDescription == "リール" ||
                    node.contentDescription == "릴스" ||
                    node.contentDescription.contains("Direct", ignoreCase = true) ||
                    node.contentDescription.contains("Message", ignoreCase = true) ||
                    node.contentDescription.contains("메시지") ||
                    node.contentDescription.contains("Search", ignoreCase = true) ||
                    node.contentDescription.contains("Explore", ignoreCase = true) ||
                    node.contentDescription.contains("検索") ||
                    node.contentDescription.contains("검색") ||
                    node.contentDescription.contains("Profile", ignoreCase = true) ||
                    node.contentDescription.contains("プロフィール") ||
                    node.contentDescription.contains("프로필")
                )
        }
        return tabIcons.minOfOrNull { it.boundsTop }
    }

    internal fun isConfirmedNonHomeInstagramScreen(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int = 2400,
        screenWidthPx: Int = 1080,
    ): Boolean {
        val visibleNodes = nodes.filter { it.boundsRight > it.boundsLeft && it.boundsBottom > it.boundsTop }
        val activeNodes = if (visibleNodes.isNotEmpty()) visibleNodes else nodes
        if (activeNodes.isEmpty()) return false

        if (isInstagramStories(activeNodes)) return true

        val bottomState = detectBottomBarState(activeNodes, screenWidthPx, screenHeightPx)
        if (bottomState.nonHomeTabSelected && !bottomState.homeTabSelected) {
            return true
        }

        val definiteNonHomeIds = listOf(
            "direct_inbox",
            "direct_thread",
            "thread_fragment",
            "row_thread_item",
            "notes_tray",
            "profile_header",
            "profile_tabs_container",
            "explore_grid",
            "gallery_grid",
            "creation_activity",
            "clips_viewer",
            "clips_swipe_refresh",
            "reel_viewer_root",
            "reel_viewer_progress_bar",
        )
        if (activeNodes.any { node -> definiteNonHomeIds.any { node.viewId.contains(it) } }) {
            return true
        }

        // Recognize DM Inbox / Notes screen even when swiped without bottom bar or with obfuscated viewIds
        val hasDmInboxCues = activeNodes.any {
            it.text.equals("Your note", ignoreCase = true) ||
                it.text.equals("Leave a note", ignoreCase = true) ||
                it.text == "あなたのノート" ||
                it.text == "ノートを残す" ||
                it.text == "メモをシェア" ||
                it.text == "내 노트" ||
                it.text == "메모 남기기" ||
                it.text == "노트 남기기" ||
                it.text.contains("Ask Meta AI", ignoreCase = true) ||
                it.text.contains("Meta AI에게") ||
                (it.text.equals("Primary", ignoreCase = true) && activeNodes.any { g -> g.text.equals("General", ignoreCase = true) }) ||
                (it.text == "メイン" && activeNodes.any { g -> g.text == "一般" }) ||
                (it.text == "기본" && activeNodes.any { g -> g.text == "일반" })
        }
        return hasDmInboxCues && !bottomState.homeTabSelected
    }

    internal fun computeInstagramHomeBlackout(
        nodes: List<UiNodeSnapshot>,
        screenHeightPx: Int,
    ): InstagramHomeBlackoutBounds {
        val safeHeight = screenHeightPx.coerceAtLeast(800)

        val trayNode = nodes.firstOrNull { node ->
            (node.viewId.contains("tray_list_view") ||
                node.viewId.contains("stories_tray") ||
                node.viewId.contains("reel_tray") ||
                node.viewId.contains("story_tray")) &&
                node.boundsBottom > 0
        } ?: nodes.firstOrNull { node ->
            (node.className.contains("recyclerview") || node.className.contains("horizontalscrollview")) &&
                node.boundsTop in (safeHeight * 0.06f).toInt()..(safeHeight * 0.30f).toInt() &&
                node.boundsBottom in (safeHeight * 0.14f).toInt()..(safeHeight * 0.44f).toInt() &&
                (node.boundsBottom - node.boundsTop) in 120..(safeHeight * 0.30f).toInt()
        }

        val yourStoryBottom = nodes.firstOrNull { node ->
            node.boundsBottom in 1..(safeHeight * 0.44f).toInt() && (
                node.text == "あなたのストーリー" ||
                    node.text == "내 스토리" ||
                    node.text.equals("Your story", ignoreCase = true) ||
                    node.contentDescription.contains("あなたのストーリー") ||
                    node.contentDescription.contains("내 스토리") ||
                    node.contentDescription.contains("Your story", ignoreCase = true)
                )
        }?.let { it.boundsBottom + 6 }

        val rawTop = maxOf(
            trayNode?.boundsBottom ?: 0,
            yourStoryBottom ?: 0,
        ).let { if (it > 0) it else (safeHeight * 0.12f).toInt() }
        val minBound = if (trayNode != null || yourStoryBottom != null) {
            (safeHeight * 0.18f).toInt()
        } else {
            (safeHeight * 0.11f).toInt()
        }
        val coverTop = rawTop.coerceIn(
            minBound,
            (safeHeight * 0.44f).toInt(),
        )

        val tabBarTop = findBottomTabBarTop(nodes, safeHeight) ?: (safeHeight * 0.90f).toInt()
        val coverBottom = tabBarTop.coerceAtLeast(coverTop + 120)

        return InstagramHomeBlackoutBounds(
            coverTopPx = coverTop,
            coverBottomPx = coverBottom,
        )
    }

    internal fun isGoogleDiscover(nodes: List<UiNodeSnapshot>): Boolean {
        if (nodes.any { it.className.contains("edittext") && it.isFocused }) {
            return false
        }

        val discoverIds = listOf(
            "discover_feed",
            "feed_stream",
            "googleapp_discover",
            "interest_feed",
            "minus_one",
            "discover_container",
            "google_feed",
        )
        if (nodes.any { node -> discoverIds.any { node.viewId.contains(it) } }) {
            return true
        }

        return nodes.any { node ->
            node.isSelected && (
                node.contentDescription.contains("Discover", ignoreCase = true) ||
                    node.contentDescription.contains("ディスカバー") ||
                    node.contentDescription.contains("디스커버") ||
                    node.text.equals("Discover", ignoreCase = true) ||
                    node.text == "ディスカバー" ||
                    node.text == "디스커버"
                )
        }
    }

    internal fun detectInBrowser(
        nodes: List<UiNodeSnapshot>,
        monitoredTargets: Set<BlockTarget>,
    ): BlockTarget? {
        val urlText = nodes.firstOrNull { node ->
            node.viewId.contains("url_bar") ||
                node.viewId.contains("location_bar") ||
                node.viewId.contains("url_field")
        }?.text?.lowercase().orEmpty()

        if (urlText.isBlank()) return null

        if (BlockTarget.YOUTUBE_SHORTS in monitoredTargets &&
            (urlText.contains("youtube.com/shorts") || urlText.contains("youtu.be/shorts"))
        ) {
            return BlockTarget.YOUTUBE_SHORTS
        }
        if (BlockTarget.INSTAGRAM_REELS in monitoredTargets &&
            (urlText.contains("instagram.com/reels") || urlText.contains("instagram.com/reel/"))
        ) {
            return BlockTarget.INSTAGRAM_REELS
        }
        if (BlockTarget.INSTAGRAM_STORIES in monitoredTargets &&
            urlText.contains("instagram.com/stories")
        ) {
            return BlockTarget.INSTAGRAM_STORIES
        }
        if (BlockTarget.INSTAGRAM_PHOTOS in monitoredTargets &&
            (urlText.contains("instagram.com/p/") ||
                (urlText.contains("instagram.com") &&
                    !urlText.contains("/direct") &&
                    !urlText.contains("/reels") &&
                    !urlText.contains("/reel/") &&
                    !urlText.contains("/stories") &&
                    !urlText.contains("/accounts")))
        ) {
            return BlockTarget.INSTAGRAM_PHOTOS
        }
        if (BlockTarget.X_TIMELINE in monitoredTargets &&
            (urlText.contains("x.com") || urlText.contains("twitter.com"))
        ) {
            return BlockTarget.X_TIMELINE
        }

        return null
    }
}
