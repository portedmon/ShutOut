package com.example.domain

enum class BlockTarget(
    val id: String,
    val platformName: String,
    val displayName: String,
    val subtitle: String,
    val allowedNote: String,
    val primaryPackage: String,
    val watchedPackages: Set<String>,
    val detectionNote: String,
) {
    YOUTUBE_SHORTS(
        id = "YOUTUBE_SHORTS",
        platformName = "YouTube",
        displayName = "YouTube ショート",
        subtitle = "縦型ショート動画プレーヤーとショートタブ",
        allowedNote = "通常動画・チャンネル登録・検索は利用可能",
        primaryPackage = "com.google.android.youtube",
        watchedPackages = setOf(
            "com.google.android.youtube",
            "app.revanced.android.youtube",
        ),
        detectionNote = "ショート専用プレーヤーのUIノード（reel_player等）と選択中のショートタブ、ブラウザの /shorts/ URL を検知します。",
    ),
    INSTAGRAM_REELS(
        id = "INSTAGRAM_REELS",
        platformName = "Instagram",
        displayName = "Instagram リール",
        subtitle = "リールタブ・ホームや検索から開くリール動画",
        allowedNote = "DM・設定・（許可していれば）ストーリーや写真は利用可能",
        primaryPackage = "com.instagram.android",
        watchedPackages = setOf("com.instagram.android"),
        detectionNote = "リールタブを黒塗り封鎖し、ホーム画面は上部ストーリー欄を残して下側全体を黒塗りでスクロール不可にします。検索・DM等からリール再生画面へ飛んだ場合は即座にシャットアウトします。",
    ),
    INSTAGRAM_STORIES(
        id = "INSTAGRAM_STORIES",
        platformName = "Instagram",
        displayName = "Instagram ストーリー",
        subtitle = "24時間で消える全画面ストーリー閲覧",
        allowedNote = "DM・設定・（他が制限なしなら）写真フィードは利用可能",
        primaryPackage = "com.instagram.android",
        watchedPackages = setOf("com.instagram.android"),
        detectionNote = "ストーリー閲覧画面（reel_viewer / story_progress_bar 等）をリールと区別して検知します。",
    ),
    INSTAGRAM_PHOTOS(
        id = "INSTAGRAM_PHOTOS",
        platformName = "Instagram",
        displayName = "Instagram 写真投稿",
        subtitle = "ホームフィードと発見タブの写真・通常投稿",
        allowedNote = "DM・プロフィール・（ストーリー許可時はホーム上部のストーリー欄）は利用可能",
        primaryPackage = "com.instagram.android",
        watchedPackages = setOf("com.instagram.android"),
        detectionNote = "ホーム画面は上部ストーリー欄を残して下側全体を黒塗りでスクロール不可にし、発見タブ等のフィード画面は遮断します。",
    ),
    X_TIMELINE(
        id = "X_TIMELINE",
        platformName = "X (Twitter)",
        displayName = "X (Twitter) 全体",
        subtitle = "Xアプリおよびブラウザ版 X へのアクセス全体",
        allowedNote = "制限時間内（設定時）のみ利用可能／0分時はアプリ全体を遮断",
        primaryPackage = "com.twitter.android",
        watchedPackages = setOf(
            "com.twitter.android",
            "com.twitter.android.lite",
        ),
        detectionNote = "Xアプリ（com.twitter.android 等）およびブラウザ上の x.com / twitter.com へのアクセス全体を検知対象にします。",
    ),
    GOOGLE_DISCOVER(
        id = "GOOGLE_DISCOVER",
        platformName = "Google",
        displayName = "Google Discover",
        subtitle = "Googleアプリやホーム左スワイプの記事フィード",
        allowedNote = "Google検索バー・音声検索・通常のブラウザ検索は利用可能",
        primaryPackage = "com.google.android.googlequicksearchbox",
        watchedPackages = setOf(
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.nexuslauncher",
        ),
        detectionNote = "検索入力欄にフォーカスがない状態でDiscoverフィードが表示された場合を検知してホームへ戻します。",
    );

    companion object {
        val browserPackages: Set<String> = setOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.sec.android.app.sbrowser",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.microsoft.emmx",
        )

        fun fromId(id: String): BlockTarget? = entries.firstOrNull { it.id == id }
    }
}
