package com.example

import com.example.domain.BlockTarget
import com.example.service.TargetDetector
import com.example.service.UiNodeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetDetectorTest {

    private fun node(
        viewId: String = "",
        className: String = "android.widget.FrameLayout",
        text: String = "",
        contentDescription: String = "",
        isSelected: Boolean = false,
        isFocused: Boolean = false,
        boundsLeft: Int = 0,
        boundsTop: Int = 0,
        boundsRight: Int = 1080,
        boundsBottom: Int = 0,
        depth: Int = 0,
        parentIndex: Int = -1,
    ) = UiNodeSnapshot(
        viewId = viewId.lowercase(),
        className = className.lowercase(),
        text = text,
        contentDescription = contentDescription,
        isSelected = isSelected,
        isFocused = isFocused,
        boundsLeft = boundsLeft,
        boundsTop = boundsTop,
        boundsRight = boundsRight,
        boundsBottom = boundsBottom,
        depth = depth,
        parentIndex = parentIndex,
    )

    @Test
    fun detectsYoutubeShortsWithoutBlockingNormalVideos() {
        val allTargets = BlockTarget.entries.toSet()

        val shortsNodes = listOf(
            node(viewId = "com.google.android.youtube:id/reel_player_page_container"),
        )
        assertEquals(
            BlockTarget.YOUTUBE_SHORTS,
            TargetDetector.detectBlockedTarget("com.google.android.youtube", shortsNodes, allTargets),
        )

        val normalVideoNodes = listOf(
            node(viewId = "com.google.android.youtube:id/watch_player"),
            node(text = "ホーム", isSelected = true),
        )
        assertNull(
            TargetDetector.detectBlockedTarget("com.google.android.youtube", normalVideoNodes, allTargets),
        )
    }

    @Test
    fun masksOnlyInFeedReelsAndReelsButtonOnHomeWithoutKickingUserOut() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        val homeWithInFeedReel = listOf(
            // 0: Root
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            // 1: Stories tray
            node(viewId = "com.instagram.android:id/tray_list_view", boundsTop = 240, boundsBottom = 520, depth = 1, parentIndex = 0),
            // 2: Regular photo post (should NOT be masked)
            node(viewId = "com.instagram.android:id/row_feed_photo", boundsTop = 540, boundsBottom = 1100, depth = 1, parentIndex = 0),
            // 3: In-feed Reel post container
            node(viewId = "com.instagram.android:id/row_feed_media_container", boundsTop = 1120, boundsBottom = 1980, depth = 1, parentIndex = 0),
            // 4: Reel marker inside that post
            node(viewId = "com.instagram.android:id/clips_media_component", text = "元の音源", boundsTop = 1150, boundsBottom = 1950, depth = 2, parentIndex = 3),
            // 5: Bottom tab bar
            node(viewId = "com.instagram.android:id/tab_bar", boundsTop = 2200, boundsBottom = 2360, depth = 1, parentIndex = 0),
            // 6: Bottom Reels tab button
            node(viewId = "com.instagram.android:id/clips_tab", contentDescription = "リール", boundsLeft = 648, boundsTop = 2200, boundsRight = 864, boundsBottom = 2360, depth = 2, parentIndex = 5),
        )

        val eval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = homeWithInFeedReel,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )

        // Must NOT trigger full shutout on Home feed!
        assertNull(eval.detectedTarget)
        assertTrue(eval.isInstagramHomeFeed)

        // Bottom Reels button is masked & touch-blocked
        assertNotNull(eval.reelsTabMask)
        assertTrue(eval.reelsTabMask?.blockTouches == true)
        assertEquals(648, eval.reelsTabMask?.left)
        assertEquals(2200, eval.reelsTabMask?.top)

        // Lower Home feed below Stories tray (520) down to tab_bar (2200) is fully blacked out
        assertNotNull(eval.blackoutBounds)
        assertEquals(520, eval.blackoutBounds?.coverTopPx)
        assertEquals(2200, eval.blackoutBounds?.coverBottomPx)
        assertTrue(eval.inFeedReelMasks.isEmpty())
    }

    @Test
    fun doesNotShutOutInstagramLaunchHomeWithObfuscatedIdsAndMasksAdjacentReelVideo() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        val obfuscatedHomeWithFlatReel = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            // Horizontal pager (Camera/Home/DM) + obfuscated viewIds
            node(className = "androidx.viewpager2.widget.ViewPager2", boundsTop = 0, boundsBottom = 2200, depth = 1, parentIndex = 0),
            node(text = "あなたのストーリー", boundsTop = 260, boundsBottom = 320, depth = 2, parentIndex = 1),
            // Header row for Reel post in RecyclerView (thin row)
            node(text = "元の音源", boundsTop = 580, boundsBottom = 640, depth = 2, parentIndex = 1),
            // Separate adjacent Media ViewHolder directly below header
            node(viewId = "com.instagram.android:id/a1b2c3", className = "android.widget.FrameLayout", boundsTop = 650, boundsBottom = 1950, depth = 2, parentIndex = 1),
            // Action bar
            node(contentDescription = "いいね！", boundsTop = 1960, boundsBottom = 2040, depth = 2, parentIndex = 1),
            node(contentDescription = "コメント", boundsTop = 1960, boundsBottom = 2040, depth = 2, parentIndex = 1),
            // Bottom bar with Home selected and Reels button
            node(viewId = "com.instagram.android:id/tab_bar", boundsTop = 2200, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "ホーム", isSelected = true, boundsLeft = 0, boundsTop = 2200, boundsRight = 216, boundsBottom = 2360, depth = 2, parentIndex = 8),
            node(contentDescription = "リール", isSelected = false, boundsLeft = 648, boundsTop = 2200, boundsRight = 864, boundsBottom = 2360, depth = 2, parentIndex = 8),
        )

        val eval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = obfuscatedHomeWithFlatReel,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )

        // Crucial: opening Instagram Home must NOT shut out the app!
        assertNull(eval.detectedTarget)
        assertTrue(eval.isInstagramHomeFeed)
        // Reels button masked
        assertNotNull(eval.reelsTabMask)
        // Lower Home feed blacked out safely below Stories ("あなたのストーリー" = 320 -> minBound 432)
        assertNotNull(eval.blackoutBounds)
        assertTrue((eval.blackoutBounds?.coverTopPx ?: 0) >= 326)
        assertEquals(2200, eval.blackoutBounds?.coverBottomPx)
    }

    @Test
    fun neverMasksStoriesTrayReelBadgeAndNeverLeaksFeedMasksOntoProfile() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        val homeWithStoriesReelBadgeAndReelBelow = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            // Stories tray internally named reel_tray with reel_badge on Your Story
            node(viewId = "com.instagram.android:id/reel_tray", boundsTop = 240, boundsBottom = 540, depth = 1, parentIndex = 0),
            node(viewId = "com.instagram.android:id/reel_badge", text = "あなたのストーリー", boundsTop = 260, boundsBottom = 500, depth = 2, parentIndex = 1),
            // Actual Reel post below Stories tray
            node(viewId = "com.instagram.android:id/row_feed_media_container", boundsTop = 600, boundsBottom = 1700, depth = 1, parentIndex = 0),
            node(viewId = "com.instagram.android:id/clips_media_component", text = "元の音源", boundsTop = 620, boundsBottom = 1680, depth = 2, parentIndex = 3),
            node(viewId = "com.instagram.android:id/tab_bar", boundsTop = 2200, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "ホーム", isSelected = true, boundsLeft = 0, boundsTop = 2200, boundsRight = 216, boundsBottom = 2360, depth = 2, parentIndex = 5),
            node(contentDescription = "リール", isSelected = false, boundsLeft = 648, boundsTop = 2200, boundsRight = 864, boundsBottom = 2360, depth = 2, parentIndex = 5),
        )

        val homeEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = homeWithStoriesReelBadgeAndReelBelow,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        // Stories tray (240..540) must stay visible; blackout covers ONLY below 540 down to 2200
        assertNotNull(homeEval.blackoutBounds)
        assertEquals(540, homeEval.blackoutBounds?.coverTopPx)
        assertEquals(2200, homeEval.blackoutBounds?.coverBottomPx)
        assertTrue(homeEval.inFeedReelMasks.isEmpty())

        // Switching to Profile must confirm non-Home and clear feed/Home blackout while keeping Reels tab mask
        val profileNodes = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            node(viewId = "com.instagram.android:id/profile_header", boundsTop = 180, boundsBottom = 700, depth = 1, parentIndex = 0),
            node(viewId = "com.instagram.android:id/reel_badge", boundsTop = 720, boundsBottom = 920, depth = 1, parentIndex = 0),
            node(viewId = "com.instagram.android:id/tab_bar", boundsTop = 2200, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "プロフィール", isSelected = true, boundsLeft = 864, boundsTop = 2200, boundsRight = 1080, boundsBottom = 2360, depth = 2, parentIndex = 3),
            node(contentDescription = "リール", isSelected = false, boundsLeft = 648, boundsTop = 2200, boundsRight = 864, boundsBottom = 2360, depth = 2, parentIndex = 3),
        )
        val profileEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = profileNodes,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertTrue(profileEval.isConfirmedNonHomeInstagram)
        assertNull(profileEval.blackoutBounds)
        assertTrue(profileEval.inFeedReelMasks.isEmpty())
        assertNotNull(profileEval.reelsTabMask)
    }

    @Test
    fun masksTall9By16InFeedReelCardBelowStoriesTray() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)
        val homeWithTallReel = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            node(text = "あなたのストーリー", boundsTop = 260, boundsBottom = 460, depth = 1, parentIndex = 0),
            // Tall 9:16 Reel post
            node(viewId = "com.instagram.android:id/obfuscated_card", boundsTop = 280, boundsBottom = 2200, depth = 1, parentIndex = 0),
            node(text = "元の音源", boundsTop = 2050, boundsBottom = 2110, depth = 2, parentIndex = 2),
            node(viewId = "com.instagram.android:id/tab_bar", boundsTop = 2220, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "ホーム", isSelected = true, boundsLeft = 0, boundsTop = 2220, boundsRight = 216, boundsBottom = 2360, depth = 2, parentIndex = 4),
        )

        val eval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = homeWithTallReel,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )

        assertNotNull(eval.blackoutBounds)
        assertEquals(466, eval.blackoutBounds?.coverTopPx)
        assertEquals(2220, eval.blackoutBounds?.coverBottomPx)
    }

    @Test
    fun masksInFeedReelOnExploreGridWithoutAffectingHome() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        val exploreWithSiblingReel = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            node(viewId = "com.instagram.android:id/explore_grid", boundsTop = 200, boundsBottom = 2200, depth = 1, parentIndex = 0),
            node(viewId = "com.instagram.android:id/obfuscated_video", boundsTop = 680, boundsBottom = 2030, depth = 2, parentIndex = 1),
            node(contentDescription = "Reel", boundsLeft = 940, boundsTop = 720, boundsRight = 1040, boundsBottom = 790, depth = 2, parentIndex = 1),
            node(viewId = "com.instagram.android:id/tab_bar", boundsTop = 2200, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "Search and explore", isSelected = true, boundsLeft = 648, boundsTop = 2200, boundsRight = 864, boundsBottom = 2360, depth = 2, parentIndex = 4),
        )
        val reelEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = exploreWithSiblingReel,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertNull(reelEval.detectedTarget)
        assertTrue(reelEval.isConfirmedNonHomeInstagram)
        assertEquals(1, reelEval.inFeedReelMasks.size)
        assertEquals(680, reelEval.inFeedReelMasks.first().top)
        assertEquals(2030, reelEval.inFeedReelMasks.first().bottom)
    }

    @Test
    fun computesLowerHomeBlackoutBetweenYourStoryAndObfuscatedBottomBar() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)
        val englishHome = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400, depth = 0, parentIndex = -1),
            // Top-left "+" button often contains "creation_" and ViewPager may hold collapsed 0x0 offscreen fragments
            node(viewId = "com.instagram.android:id/creation_button", boundsLeft = 20, boundsTop = 90, boundsRight = 120, boundsBottom = 170, depth = 1, parentIndex = 0),
            node(viewId = "com.instagram.android:id/profile_header", boundsLeft = 0, boundsTop = 0, boundsRight = 0, boundsBottom = 0, depth = 1, parentIndex = 0),
            node(text = "For you", boundsTop = 100, boundsBottom = 160, depth = 1, parentIndex = 0),
            node(text = "Your story", boundsTop = 580, boundsBottom = 640, depth = 1, parentIndex = 0),
            // Obfuscated bottom bar (no "tab_bar" viewId, only tab contentDescriptions)
            node(contentDescription = "Home", isSelected = true, boundsLeft = 0, boundsTop = 2190, boundsRight = 216, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "Reels", isSelected = false, boundsLeft = 216, boundsTop = 2190, boundsRight = 432, boundsBottom = 2360, depth = 1, parentIndex = 0),
            node(contentDescription = "Direct", isSelected = false, boundsLeft = 432, boundsTop = 2190, boundsRight = 648, boundsBottom = 2360, depth = 1, parentIndex = 0),
        )

        val eval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = englishHome,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )

        assertTrue(eval.isInstagramHomeFeed)
        assertNotNull(eval.blackoutBounds)
        assertEquals(646, eval.blackoutBounds?.coverTopPx)
        assertEquals(2190, eval.blackoutBounds?.coverBottomPx)
        assertNotNull(eval.reelsTabMask)
    }

    @Test
    fun detectsFullscreenReelOpenedFromSearchEvenWithSearchTabSelectedOrFollowingButton() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        // Opened a Reel from Search while bottom Search tab remains selected and creator shows "Following"
        val reelOpenedFromSearch = listOf(
            node(viewId = "com.instagram.android:id/clips_viewer_view_pager", boundsTop = 0, boundsBottom = 2400),
            node(text = "Reels", boundsTop = 80, boundsBottom = 160),
            node(text = "Following", boundsTop = 1850, boundsBottom = 1920),
            node(contentDescription = "Like", boundsTop = 1500, boundsBottom = 1600),
            node(contentDescription = "Comment", boundsTop = 1620, boundsBottom = 1720),
            node(contentDescription = "Direct", boundsTop = 1740, boundsBottom = 1840),
            node(contentDescription = "Search and explore", isSelected = true, boundsTop = 2190, boundsBottom = 2360),
        )
        val eval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = reelOpenedFromSearch,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertEquals(BlockTarget.INSTAGRAM_REELS, eval.detectedTarget)
        assertTrue(eval.isConfirmedNonHomeInstagram)

        // Mid-scroll ambiguous frame on Home (no confirmed non-Home markers) must NOT mark confirmedNonHome
        val ambiguousMidScrollHome = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400),
            node(viewId = "com.instagram.android:id/row_feed_photo", boundsTop = 300, boundsBottom = 1400),
        )
        val midScrollEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = ambiguousMidScrollHome,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertFalse(midScrollEval.isConfirmedNonHomeInstagram)
    }

    @Test
    fun switchingBottomTabToDmImmediatelyClearsHomeBlackoutEvenIfHomeViewsOrUnknownLabelsExist() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        // 1. User taps DM tab (wrapper isSelected=true on Tab 3, Home tab isSelected=false),
        // even while Home's "Your story" or tray_list_view briefly remains in ViewPager
        val dmTabActiveWithCachedHome = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400),
            node(viewId = "com.instagram.android:id/tray_list_view", boundsTop = 240, boundsBottom = 520),
            node(text = "Your story", boundsTop = 440, boundsBottom = 500),
            node(viewId = "com.instagram.android:id/tab_bar", boundsLeft = 0, boundsTop = 2190, boundsRight = 1080, boundsBottom = 2360, isSelected = false),
            node(contentDescription = "Home", isSelected = false, boundsLeft = 0, boundsTop = 2190, boundsRight = 216, boundsBottom = 2360),
            // Tab 3 DM container selected with custom/empty contentDescription
            node(className = "android.widget.FrameLayout", contentDescription = "Messages and chats", isSelected = true, boundsLeft = 432, boundsTop = 2190, boundsRight = 648, boundsBottom = 2360),
        )
        val dmEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = dmTabActiveWithCachedHome,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertFalse(dmEval.isInstagramHomeFeed)
        assertTrue(dmEval.isConfirmedNonHomeInstagram)
        assertNull(dmEval.blackoutBounds)

        // 2. Swiped to DM inbox (no bottom bar, obfuscated IDs, "Your note" + "Primary"/"General" visible)
        val dmSwipedInbox = listOf(
            node(text = "Your note", boundsTop = 340, boundsBottom = 400),
            node(text = "Primary", boundsTop = 440, boundsBottom = 500),
            node(text = "General", boundsTop = 440, boundsBottom = 500),
        )
        val swipedEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = dmSwipedInbox,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertFalse(swipedEval.isInstagramHomeFeed)
        assertTrue(swipedEval.isConfirmedNonHomeInstagram)
        assertNull(swipedEval.blackoutBounds)

        // 3. Home stays active when pill wrapper around Home icon has isSelected=true
        val homeWrapperSelected = listOf(
            node(className = "android.widget.FrameLayout", isSelected = true, boundsLeft = 40, boundsTop = 2190, boundsRight = 220, boundsBottom = 2350),
            node(contentDescription = "Home", isSelected = false, boundsLeft = 80, boundsTop = 2220, boundsRight = 180, boundsBottom = 2320),
            node(text = "For you", boundsTop = 100, boundsBottom = 160),
        )
        val homeEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = homeWrapperSelected,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertTrue(homeEval.isInstagramHomeFeed)
        assertFalse(homeEval.isConfirmedNonHomeInstagram)
        assertNotNull(homeEval.blackoutBounds)
    }

    @Test
    fun detectsFullscreenInstagramReelsFromSearchOrHomeTapAndProtectsStoriesAndDm() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)
        val onlyStories = setOf(BlockTarget.INSTAGRAM_STORIES)
        val allInstagram = setOf(
            BlockTarget.INSTAGRAM_REELS,
            BlockTarget.INSTAGRAM_STORIES,
            BlockTarget.INSTAGRAM_PHOTOS,
        )

        // 1. Fullscreen Reel opened from Search/Home tap (top Reels header + audio + actions, no Home markers)
        val fullscreenReel = listOf(
            node(className = "androidx.viewpager2.widget.ViewPager2", boundsBottom = 2400),
            node(text = "リール", boundsTop = 80, boundsBottom = 160),
            node(text = "元の音源", boundsTop = 2000, boundsBottom = 2060),
            node(contentDescription = "いいね！", boundsTop = 1500, boundsBottom = 1600),
            node(contentDescription = "コメント", boundsTop = 1620, boundsBottom = 1720),
            node(contentDescription = "シェア", boundsTop = 1740, boundsBottom = 1840),
        )
        assertEquals(
            BlockTarget.INSTAGRAM_REELS,
            TargetDetector.detectBlockedTarget("com.instagram.android", fullscreenReel, onlyReels),
        )
        assertNull(
            TargetDetector.detectBlockedTarget("com.instagram.android", fullscreenReel, onlyStories),
        )

        // 2. Stories viewer still maps to STORIES, not REELS
        val storyNodes = listOf(
            node(viewId = "com.instagram.android:id/reel_viewer_root"),
            node(viewId = "com.instagram.android:id/reel_viewer_progress_bar"),
        )
        assertEquals(
            BlockTarget.INSTAGRAM_STORIES,
            TargetDetector.detectBlockedTarget("com.instagram.android", storyNodes, onlyStories),
        )
        assertNull(
            TargetDetector.detectBlockedTarget("com.instagram.android", storyNodes, onlyReels),
        )

        // 3. Home feed computes lower blackout bounds right below Stories tray and above tab_bar
        val homeNodes = listOf(
            node(
                viewId = "com.instagram.android:id/tray_list_view",
                boundsTop = 260,
                boundsBottom = 560,
            ),
            node(
                viewId = "com.instagram.android:id/row_feed_photo",
                boundsTop = 580,
                boundsBottom = 1800,
            ),
            node(
                viewId = "com.instagram.android:id/tab_bar",
                boundsTop = 2160,
                boundsBottom = 2320,
            ),
        )
        val eval = TargetDetector.evaluateScreen(
            "com.instagram.android",
            homeNodes,
            setOf(BlockTarget.INSTAGRAM_PHOTOS),
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertTrue(eval.isInstagramHomeFeed)
        assertEquals(BlockTarget.INSTAGRAM_PHOTOS, eval.detectedTarget)
        assertNotNull(eval.blackoutBounds)
        assertEquals(560, eval.blackoutBounds?.coverTopPx)
        assertEquals(2160, eval.blackoutBounds?.coverBottomPx)

        // 4. DM remains unblocked
        val dmNodes = listOf(
            node(viewId = "com.instagram.android:id/direct_inbox_recycler_view"),
            node(viewId = "com.instagram.android:id/row_thread_item"),
        )
        assertNull(
            TargetDetector.detectBlockedTarget("com.instagram.android", dmNodes, allInstagram),
        )
    }

    @Test
    fun blocksWholeXAppAndAllowsGoogleSearchWhileBlockingDiscover() {
        val xTargets = setOf(BlockTarget.X_TIMELINE)
        val xAnyScreen = listOf(node(viewId = "com.twitter.android:id/dm_inbox"))
        assertEquals(
            BlockTarget.X_TIMELINE,
            TargetDetector.detectBlockedTarget("com.twitter.android", xAnyScreen, xTargets),
        )

        val discoverTargets = setOf(BlockTarget.GOOGLE_DISCOVER)
        val discoverNodes = listOf(
            node(viewId = "com.google.android.googlequicksearchbox:id/discover_feed"),
        )
        assertEquals(
            BlockTarget.GOOGLE_DISCOVER,
            TargetDetector.detectBlockedTarget(
                "com.google.android.googlequicksearchbox",
                discoverNodes,
                discoverTargets,
            ),
        )

        val typingSearchNodes = listOf(
            node(
                viewId = "com.google.android.googlequicksearchbox:id/search_box",
                className = "android.widget.EditText",
                isFocused = true,
            ),
            node(viewId = "com.google.android.googlequicksearchbox:id/discover_feed"),
        )
        assertNull(
            TargetDetector.detectBlockedTarget(
                "com.google.android.googlequicksearchbox",
                typingSearchNodes,
                discoverTargets,
            ),
        )
    }

    @Test
    fun detectsKoreanInstagramHomeReelsDmAndYoutubeAndGoogle() {
        val onlyReels = setOf(BlockTarget.INSTAGRAM_REELS)

        val koreanHome = listOf(
            node(viewId = "android:id/content", boundsTop = 0, boundsBottom = 2400),
            node(text = "추천", boundsTop = 100, boundsBottom = 160),
            node(text = "내 스토리", boundsTop = 440, boundsBottom = 500),
            node(contentDescription = "홈", isSelected = true, boundsLeft = 0, boundsTop = 2190, boundsRight = 216, boundsBottom = 2360),
            node(contentDescription = "릴스", isSelected = false, boundsLeft = 648, boundsTop = 2190, boundsRight = 864, boundsBottom = 2360),
        )
        val homeEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = koreanHome,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertNull(homeEval.detectedTarget)
        assertTrue(homeEval.isInstagramHomeFeed)
        assertNotNull(homeEval.blackoutBounds)
        assertNotNull(homeEval.reelsTabMask)

        val koreanDm = listOf(
            node(text = "내 노트", boundsTop = 340, boundsBottom = 400),
            node(text = "기본", boundsTop = 440, boundsBottom = 500),
            node(text = "일반", boundsTop = 440, boundsBottom = 500),
        )
        val dmEval = TargetDetector.evaluateScreen(
            packageName = "com.instagram.android",
            nodes = koreanDm,
            monitoredTargets = onlyReels,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
        )
        assertFalse(dmEval.isInstagramHomeFeed)
        assertTrue(dmEval.isConfirmedNonHomeInstagram)

        val koreanReelPlayer = listOf(
            node(text = "릴스", boundsTop = 80, boundsBottom = 150),
            node(text = "원본 오디오", boundsTop = 2000, boundsBottom = 2050),
            node(contentDescription = "좋아요", boundsTop = 1500, boundsBottom = 1600),
            node(contentDescription = "댓글", boundsTop = 1620, boundsBottom = 1720),
        )
        assertEquals(
            BlockTarget.INSTAGRAM_REELS,
            TargetDetector.detectBlockedTarget("com.instagram.android", koreanReelPlayer, onlyReels),
        )

        val koreanShortsTab = listOf(
            node(text = "쇼츠", isSelected = true),
        )
        assertEquals(
            BlockTarget.YOUTUBE_SHORTS,
            TargetDetector.detectBlockedTarget(
                "com.google.android.youtube",
                koreanShortsTab,
                setOf(BlockTarget.YOUTUBE_SHORTS),
            ),
        )

        val koreanDiscover = listOf(
            node(text = "디스커버", isSelected = true),
        )
        assertEquals(
            BlockTarget.GOOGLE_DISCOVER,
            TargetDetector.detectBlockedTarget(
                "com.google.android.googlequicksearchbox",
                koreanDiscover,
                setOf(BlockTarget.GOOGLE_DISCOVER),
            ),
        )
    }
}
