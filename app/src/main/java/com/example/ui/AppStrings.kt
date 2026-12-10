package com.example.ui

import com.example.domain.AppLanguage
import com.example.domain.BlockEventType
import com.example.domain.BlockRuleEngine
import com.example.domain.BlockTarget

object AppStrings {

    fun navShields(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "シールド"
        AppLanguage.KOREAN -> "실드"
    }

    fun navLogs(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "記録"
        AppLanguage.KOREAN -> "기록"
    }

    fun navSettings(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "設定・テスト"
        AppLanguage.KOREAN -> "설정・테스트"
    }

    fun filterAll(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "すべて"
        AppLanguage.KOREAN -> "전체"
    }

    fun heroBannerContentDesc(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "フォーカス保護サンクチュアリバナー"
        AppLanguage.KOREAN -> "집중 보호 배너"
    }

    fun statusMonitoring(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "監視中"
        AppLanguage.KOREAN -> "감시 중"
    }

    fun statusIncomplete(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "設定未完了"
        AppLanguage.KOREAN -> "설정 미완료"
    }

    fun shieldsActiveCount(active: Int, total: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "$active / $total シールド稼働中"
        AppLanguage.KOREAN -> "$active / $total 실드 작동 중"
    }

    fun heroRuleSummary(cooldownHours: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "時間短縮は即時反映。延長や解除には最低${cooldownHours}時間かかり、猶予中に破るとリセットされます。"
        AppLanguage.KOREAN -> "시간 단축은 즉시 적용되며, 연장·해제에는 최소 ${cooldownHours}시간이 걸리고 유예 중 위반 시 초기화됩니다."
    }

    fun metricCooldown(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "猶予中"
        AppLanguage.KOREAN -> "유예 중"
    }

    fun metricTotalBlocks(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "累計遮断"
        AppLanguage.KOREAN -> "누적 차단"
    }

    fun metricRelapses(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "リセット"
        AppLanguage.KOREAN -> "초기화"
    }

    fun partialBlackoutHint(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "Instagramは上部のストーリー欄だけ残して下側のホームフィードを黒で覆い、スクロールをロックします。"
        AppLanguage.KOREAN -> "Instagram은 상단 스토리 영역만 남기고 하단 홈 피드를 검은색으로 가려 스크롤을 잠급니다."
    }

    fun accessibilitySetupTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ユーザー補助サービスを有効にしてください"
        AppLanguage.KOREAN -> "접근성 서비스를 활성화해 주세요"
    }

    fun accessibilitySetupBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "対象画面（リール・ショート・X全体・Discover等）の検知と、インスタホーム下部の黒覆いを動作させるため、ユーザー補助機能（ShutOut コンテンツ遮断ガード）の許可が必要です。"
        AppLanguage.KOREAN -> "대상 화면(릴스·쇼츠·X 전체·Discover 등) 감지와 Instagram 홈 하단 가림 기능을 작동시키려면 접근성 권한(ShutOut 콘텐츠 차단 가드)이 필요합니다."
    }

    fun openAccessibilitySettings(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ユーザー補助設定を開く"
        AppLanguage.KOREAN -> "접근성 설정 열기"
    }

    fun checkAccessibilitySettings(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ユーザー補助設定を確認する"
        AppLanguage.KOREAN -> "접근성 설정 확인하기"
    }

    fun todayUsageLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "本日の利用時間"
        AppLanguage.KOREAN -> "오늘 사용 시간"
    }

    fun editTimeAndUnlock(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "時間・解除設定"
        AppLanguage.KOREAN -> "시간・해제 설정"
    }

    fun noLimitFallback(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "制限なし"
        AppLanguage.KOREAN -> "제한 없음"
    }

    fun pendingTransitionTo(label: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "「$label」へ移行待ち"
        AppLanguage.KOREAN -> "「$label」 전환 대기 중"
    }

    fun cooldownWarningBody(cooldownHours: Int, currentLimitLabel: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "この${cooldownHours}時間の間に制限を超えて開こうとすると、猶予はリセットされ「${currentLimitLabel}」のままになります。"
        AppLanguage.KOREAN -> "이 ${cooldownHours}시간 동안 제한을 넘어 열려고 하면 유예가 초기화되어 「${currentLimitLabel}」 상태로 되돌아갑니다."
    }

    fun keepCurrentLimit(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "現在の制限を維持"
        AppLanguage.KOREAN -> "현재 제한 유지"
    }

    fun blockedCountLabel(count: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "遮断: ${count}回"
        AppLanguage.KOREAN -> "차단: ${count}회"
    }

    fun relapseCountLabel(count: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "リセット: ${count}回"
        AppLanguage.KOREAN -> "초기화: ${count}회"
    }

    fun appInstalledLabel(installed: Boolean, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> if (installed) "アプリ導入済" else "Web/導入待ち"
        AppLanguage.KOREAN -> if (installed) "앱 설치됨" else "웹/설치 대기"
    }

    fun limitBadgeLabel(dailyLimitMinutes: Int, isCooldown: Boolean, lang: AppLanguage): String = when {
        isCooldown -> when (lang) {
            AppLanguage.JAPANESE -> "${BlockRuleEngine.formatLimitLabel(dailyLimitMinutes, lang)} (猶予中)"
            AppLanguage.KOREAN -> "${BlockRuleEngine.formatLimitLabel(dailyLimitMinutes, lang)} (유예 중)"
        }
        dailyLimitMinutes == 0 -> when (lang) {
            AppLanguage.JAPANESE -> "0分 完全遮断"
            AppLanguage.KOREAN -> "0분 완전 차단"
        }
        dailyLimitMinutes > 0 -> when (lang) {
            AppLanguage.JAPANESE -> "1日 ${dailyLimitMinutes}分"
            AppLanguage.KOREAN -> "하루 ${dailyLimitMinutes}분"
        }
        else -> "OFF"
    }

    fun limitEditorTitle(targetName: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "$targetName の時間制限"
        AppLanguage.KOREAN -> "$targetName 시간 제한"
    }

    fun currentLimitPrefix(limitLabel: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "現在: $limitLabel"
        AppLanguage.KOREAN -> "현재: $limitLabel"
    }

    fun steppedLimitExplanation(cooldownHours: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "段階的な設定：時間を縮める変更はいつでも即時適用されます。時間を伸ばす・制限を撤廃(OFF)するには最低${cooldownHours}時間の猶予が必要です。"
        AppLanguage.KOREAN -> "단계별 설정: 시간을 줄이는 변경은 언제든 즉시 적용됩니다. 시간을 늘리거나 제한을 해제(OFF)하려면 최소 ${cooldownHours}시간의 유예가 필요합니다."
    }

    fun stricterChangeNotice(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "制限を厳しくする（時間を縮める）変更のため、確認後すぐに適用されます。"
        AppLanguage.KOREAN -> "제한을 강화하는(시간을 줄이는) 변경이므로 확인 즉시 적용됩니다."
    }

    fun looserChangeNotice(cooldownHours: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "時間を伸ばす／制限を撤廃するため、${cooldownHours}時間の猶予後に適用されます。この間にブロック対象を見ようとすると猶予は即座にリセットされます。"
        AppLanguage.KOREAN -> "시간을 늘리거나 제한을 해제하므로 ${cooldownHours}시간 유예 후 적용됩니다. 이 기간 중 차단 대상을 보려고 하면 유예가 즉시 초기화됩니다."
    }

    fun scheduleChangeButton(cooldownHours: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "${cooldownHours}時間後に変更を予約"
        AppLanguage.KOREAN -> "${cooldownHours}시간 후 변경 예약"
    }

    fun applyNowButton(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "今すぐ適用"
        AppLanguage.KOREAN -> "지금 적용"
    }

    fun closeButton(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "閉じる"
        AppLanguage.KOREAN -> "닫기"
    }

    // Logs screen
    fun logsHeaderTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "保護アクティビティ記録"
        AppLanguage.KOREAN -> "보호 활동 기록"
    }

    fun logsHeaderSubtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "遮断・時間設定・緩和予約・リセットの履歴"
        AppLanguage.KOREAN -> "차단・시간 설정・완화 예약・초기화 이력"
    }

    fun clearLogsContentDesc(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "履歴を消去"
        AppLanguage.KOREAN -> "기록 삭제"
    }

    fun summaryTotalBlocks(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "累計ブロック"
        AppLanguage.KOREAN -> "누적 차단"
    }

    fun summaryRelapses(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "猶予リセット"
        AppLanguage.KOREAN -> "유예 초기화"
    }

    fun summaryCooldownRules(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "猶予中ルール"
        AppLanguage.KOREAN -> "유예 중 규칙"
    }

    fun logFilterBlocks(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ブロック"
        AppLanguage.KOREAN -> "차단"
    }

    fun logFilterRelapses(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "猶予リセット"
        AppLanguage.KOREAN -> "유예 초기화"
    }

    fun logFilterChanges(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "設定変更"
        AppLanguage.KOREAN -> "설정 변경"
    }

    fun clearLogsConfirmTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ログ履歴を消去しますか？"
        AppLanguage.KOREAN -> "로그 기록을 삭제할까요?"
    }

    fun clearLogsConfirmBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "記録されているタイムライン履歴を消去します。現在のブロック設定や猶予タイマーには影響しません。"
        AppLanguage.KOREAN -> "저장된 활동 타임라인 기록을 삭제합니다. 현재 차단 설정이나 유예 타이머에는 영향을 주지 않습니다."
    }

    fun clearLogsConfirmButton(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "消去する"
        AppLanguage.KOREAN -> "삭제하기"
    }

    fun cancelButton(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "キャンセル"
        AppLanguage.KOREAN -> "취소"
    }

    fun eventBadgeLabel(type: BlockEventType, lang: AppLanguage): String = when (type) {
        BlockEventType.BLOCKED -> when (lang) {
            AppLanguage.JAPANESE -> "遮断"
            AppLanguage.KOREAN -> "차단"
        }
        BlockEventType.RELAPSE_RESET -> when (lang) {
            AppLanguage.JAPANESE -> "リセット"
            AppLanguage.KOREAN -> "초기화"
        }
        BlockEventType.LOOSEN_REQUESTED -> when (lang) {
            AppLanguage.JAPANESE -> "緩和予約"
            AppLanguage.KOREAN -> "완화 예약"
        }
        BlockEventType.COOLDOWN_COMPLETED -> when (lang) {
            AppLanguage.JAPANESE -> "猶予完了"
            AppLanguage.KOREAN -> "유예 완료"
        }
        BlockEventType.ENABLED,
        BlockEventType.LIMIT_TIGHTENED,
        BlockEventType.COOLDOWN_CANCELLED,
        -> when (lang) {
            AppLanguage.JAPANESE -> "制限設定"
            AppLanguage.KOREAN -> "제한 설정"
        }
    }

    fun emptyLogsTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "まだ記録がありません"
        AppLanguage.KOREAN -> "아직 기록이 없습니다"
    }

    fun emptyLogsBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "シールドをONにすると、ブロック履歴や解除猶予のカウント・リセット記録がここに表示されます。"
        AppLanguage.KOREAN -> "실드를 켜면 차단 이력과 해제 유예 카운트·초기화 기록이 여기에 표시됩니다."
    }

    // Settings screen
    fun settingsHeaderTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "設定・動作テスト"
        AppLanguage.KOREAN -> "설정・동작 테스트"
    }

    fun settingsHeaderSubtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "表示言語・猶予期間・遮断挙動・ユーザー補助設定"
        AppLanguage.KOREAN -> "표시 언어・유예 기간・차단 동작・접근성 설정"
    }

    fun languageCardTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "表示言語 / 표시 언어"
        AppLanguage.KOREAN -> "표시 언어 / 表示言語"
    }

    fun languageCardDescription(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "アプリ画面・ログ・遮断オーバーレイの表示言語を切り替えます。"
        AppLanguage.KOREAN -> "앱 화면・로그・차단 오버레이의 표시 언어를 전환합니다."
    }

    fun accessibilityCardTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ユーザー補助サービス"
        AppLanguage.KOREAN -> "접근성 서비스"
    }

    fun accessibilityEnabledSubtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "有効：各アプリの対象画面を監視中"
        AppLanguage.KOREAN -> "활성화됨: 각 앱의 대상 화면 감시 중"
    }

    fun accessibilityDisabledSubtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "無効：下のボタンから有効化してください"
        AppLanguage.KOREAN -> "비활성화됨: 아래 버튼에서 활성화해 주세요"
    }

    fun accessibilityStepsGuide(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "手順：1.「ユーザー補助設定を開く」→ 2.「ダウンロードしたアプリ / インストール済みサービス」→ 3.「ShutOut コンテンツ遮断ガード」をON"
        AppLanguage.KOREAN -> "순서: 1.「접근성 설정 열기」→ 2.「다운로드한 앱 / 설치된 서비스」→ 3.「ShutOut 콘텐츠 차단 가드」켜기"
    }

    fun cooldownCardTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "延長・解除までの最低猶予期間"
        AppLanguage.KOREAN -> "연장・해제까지 최소 유예 기간"
    }

    fun cooldownCardBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ルールに基づき最低24時間（1日）未満には短縮できません。次回、制限時間を伸ばすか撤廃する予約から適用されます。"
        AppLanguage.KOREAN -> "규칙에 따라 최소 24시간(1일) 미만으로는 줄일 수 없습니다. 다음 제한 연장 또는 해제 예약부터 적용됩니다."
    }

    fun cooldownOptionLabel(hours: Int, lang: AppLanguage): String = when (hours) {
        24 -> when (lang) {
            AppLanguage.JAPANESE -> "24時間（1日・最短）"
            AppLanguage.KOREAN -> "24시간 (1일・최단)"
        }
        48 -> when (lang) {
            AppLanguage.JAPANESE -> "48時間（2日）"
            AppLanguage.KOREAN -> "48시간 (2일)"
        }
        72 -> when (lang) {
            AppLanguage.JAPANESE -> "72時間（3日）"
            AppLanguage.KOREAN -> "72시간 (3일)"
        }
        168 -> when (lang) {
            AppLanguage.JAPANESE -> "168時間（7日）"
            AppLanguage.KOREAN -> "168시간 (7일)"
        }
        else -> "${hours}h"
    }

    fun behaviorCardTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ブロック時の動作"
        AppLanguage.KOREAN -> "차단 시 동작"
    }

    fun partialBlackoutToggleTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ホーム下側を黒で覆ってスクロール固定"
        AppLanguage.KOREAN -> "홈 하단 전체를 검은색으로 가리고 스크롤 잠금"
    }

    fun partialBlackoutToggleBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "Instagramのリールまたは写真投稿が制限中のとき、上部のストーリー欄だけ残してホーム下側全体を黒で覆い、スクロールできないようにします"
        AppLanguage.KOREAN -> "Instagram 릴스 또는 사진 게시물이 제한 중일 때 상단 스토리 영역만 남기고 홈 하단 전체를 검은색으로 가려 스크롤할 수 없게 합니다"
    }

    fun overlayToggleTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "シールド画面を重ねて通知"
        AppLanguage.KOREAN -> "차단 시 실드 화면 오버레이 알림"
    }

    fun overlayToggleBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "遮断時に理由（猶予リセット等）をオーバーレイ表示します"
        AppLanguage.KOREAN -> "차단 시 사유(유예 초기화 등)를 오버레이로 표시합니다"
    }

    fun goHomeToggleTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "戻る代わりにホーム画面へ移動"
        AppLanguage.KOREAN -> "뒤로 가기 대신 기기 홈 화면으로 이동"
    }

    fun goHomeToggleBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "アプリ内の前画面へ戻す代わりに、端末のホームへ直帰します"
        AppLanguage.KOREAN -> "앱 내 이전 화면으로 돌아가는 대신 기기 홈 화면으로 바로 이동합니다"
    }

    fun testCardTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ルール動作テスト（実処理検証）"
        AppLanguage.KOREAN -> "규칙 동작 테스트 (실제 로직 검증)"
    }

    fun testCardBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ONまたは猶予中のターゲットに対して「閲覧を検知した」イベントを発生させ、シールド表示や「猶予中リセット→ON復帰」が正しく動くかを今すぐ試せます。"
        AppLanguage.KOREAN -> "켜져 있거나 유예 중인 대상에 대해 '시청 감지' 이벤트를 발생시켜 차단 동작과 '유예 초기화→제한 복귀'가 정상 작동하는지 바로 테스트할 수 있습니다."
    }

    fun testEmptyHint(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "テストするには「シールド」タブで少なくとも1つ以上の項目をONにしてください。"
        AppLanguage.KOREAN -> "테스트하려면 '실드' 탭에서 하나 이상의 항목을 켜 주세요."
    }

    fun testTriggerSuffix(isCooldown: Boolean, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> if (isCooldown) "（猶予リセット試験）" else "（遮断試験）"
        AppLanguage.KOREAN -> if (isCooldown) " (유예 초기화 테스트)" else " (차단 테스트)"
    }

    fun technicalNotesTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "仕組みと技術的なポイント"
        AppLanguage.KOREAN -> "동작 원리 및 기술 안내"
    }

    fun technicalNotesFooter(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "※ YouTube・Instagram・X・Googleアプリはアップデートにより内部View IDが変更されることがあります。またAndroid 13以降でAPKをサイドロードした場合、ユーザー補助を有効にする前に「アプリ情報 ＞ 右上メニュー ＞ 制限付き設定を許可」が必要になる場合があります。"
        AppLanguage.KOREAN -> "※ YouTube・Instagram・X・Google 앱은 업데이트에 따라 내부 View ID가 변경될 수 있습니다. 또한 Android 13 이상에서 APK를 직접 설치한 경우 접근성을 켜기 전에 '앱 정보 > 우측 상단 메뉴 > 제한된 설정 허용'이 필요할 수 있습니다."
    }

    fun testDialogTitle(wasRelapseReset: Boolean, shouldBlock: Boolean, lang: AppLanguage): String = when {
        wasRelapseReset -> when (lang) {
            AppLanguage.JAPANESE -> "猶予リセット・制限維持を検知"
            AppLanguage.KOREAN -> "유예 초기화・제한 유지 감지"
        }
        shouldBlock -> when (lang) {
            AppLanguage.JAPANESE -> "シャットアウト作動確認"
            AppLanguage.KOREAN -> "차단 작동 확인"
        }
        else -> when (lang) {
            AppLanguage.JAPANESE -> "利用時間上限内の確認"
            AppLanguage.KOREAN -> "사용 시간 한도 내 확인"
        }
    }

    fun testDialogBody(
        targetName: String,
        shouldBlock: Boolean,
        lang: AppLanguage,
    ): String = if (shouldBlock) {
        when (lang) {
            AppLanguage.JAPANESE -> "${targetName} へのアクセスを遮断し、記録に保存しました。"
            AppLanguage.KOREAN -> "${targetName} 접근을 차단하고 기록에 저장했습니다."
        }
    } else {
        when (lang) {
            AppLanguage.JAPANESE -> "${targetName} は本日の利用上限時間内のため、現在は許可されます（上限に到達した後は遮断され、猶予中の場合はリセットされます）。"
            AppLanguage.KOREAN -> "${targetName}은(는) 오늘 허용 시간 내이므로 현재는 허용됩니다(한도에 도달한 이후에는 차단되며 유예 중이면 초기화됩니다)."
        }
    }

    fun testDialogDetailNote(wasRelapseReset: Boolean, lang: AppLanguage): String = if (wasRelapseReset) {
        when (lang) {
            AppLanguage.JAPANESE -> "緩和・解除の猶予カウントダウンは破棄され、元の制限に戻りました。"
            AppLanguage.KOREAN -> "완화・해제 유예 카운트다운이 취소되고 기존 제한 상태로 복귀했습니다."
        }
    } else {
        when (lang) {
            AppLanguage.JAPANESE -> "保護中のルールが作動し、記録タブにもイベントが追加されました。"
            AppLanguage.KOREAN -> "보호 규칙이 작동했으며 기록 탭에도 이벤트가 추가되었습니다."
        }
    }

    fun confirmButton(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "確認した"
        AppLanguage.KOREAN -> "확인"
    }

    // Accessibility service overlays
    fun curtainBadge(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "SHUTOUT ホームフィード遮断中"
        AppLanguage.KOREAN -> "SHUTOUT 홈 피드 차단 중"
    }

    fun curtainMessage(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "上部のストーリーと下部メニュー（DM・検索等）のみ利用できます。\nホーム下側のフィードとスクロールは制限中です。"
        AppLanguage.KOREAN -> "상단 스토리와 하단 메뉴(DM・검색 등)만 이용할 수 있습니다.\n홈 하단 피드 표시와 스크롤은 제한 중입니다."
    }

    fun inFeedReelMaskLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "リール表示を遮断中"
        AppLanguage.KOREAN -> "릴스 표시 차단 중"
    }

    fun shieldOverlayBadge(wasRelapseReset: Boolean, lang: AppLanguage): String = if (wasRelapseReset) {
        when (lang) {
            AppLanguage.JAPANESE -> "猶予リセット・制限維持"
            AppLanguage.KOREAN -> "유예 초기화・제한 유지"
        }
    } else {
        when (lang) {
            AppLanguage.JAPANESE -> "SHUTOUT シールド作動"
            AppLanguage.KOREAN -> "SHUTOUT 실드 작동"
        }
    }

    fun shieldOverlayTitle(targetName: String, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "$targetName をシャットアウトしました"
        AppLanguage.KOREAN -> "$targetName 을(를) 차단했습니다"
    }

    fun shieldOverlayBody(
        wasRelapseReset: Boolean,
        limitMinutes: Int,
        lang: AppLanguage,
    ): String = when {
        wasRelapseReset -> when (lang) {
            AppLanguage.JAPANESE -> "緩和・解除の猶予期間中にブロック対象を見ようとしたため、予約がリセットされ「${BlockRuleEngine.formatLimitLabel(limitMinutes, lang)}」のままに戻りました。"
            AppLanguage.KOREAN -> "완화・해제 유예 기간 중 차단 대상을 보려고 하여 예약이 초기화되고 「${BlockRuleEngine.formatLimitLabel(limitMinutes, lang)}」 상태로 되돌아갔습니다."
        }
        limitMinutes > 0 -> when (lang) {
            AppLanguage.JAPANESE -> "本日の利用上限（${limitMinutes}分）に達したため遮断しました。明日0時に利用時間はリセットされます。"
            AppLanguage.KOREAN -> "오늘 사용 한도(${limitMinutes}분)에 도달하여 차단했습니다. 내일 0시에 사용 시간이 초기화됩니다."
        }
        else -> when (lang) {
            AppLanguage.JAPANESE -> "このコンテンツはブロック対象として保護されています。集中を守るため画面を戻しました。"
            AppLanguage.KOREAN -> "이 콘텐츠는 차단 대상으로 보호되고 있습니다. 집중을 지키기 위해 이전 화면으로 되돌렸습니다."
        }
    }

    fun goHomeButton(lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> "ホームへ戻る"
        AppLanguage.KOREAN -> "홈으로 이동"
    }

    fun targetDisplayName(target: BlockTarget, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> target.displayName
        AppLanguage.KOREAN -> when (target) {
            BlockTarget.YOUTUBE_SHORTS -> "YouTube 쇼츠"
            BlockTarget.INSTAGRAM_REELS -> "Instagram 릴스"
            BlockTarget.INSTAGRAM_STORIES -> "Instagram 스토리"
            BlockTarget.INSTAGRAM_PHOTOS -> "Instagram 사진 게시물"
            BlockTarget.X_TIMELINE -> "X (Twitter) 전체"
            BlockTarget.GOOGLE_DISCOVER -> "Google Discover"
        }
    }

    fun targetSubtitle(target: BlockTarget, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> target.subtitle
        AppLanguage.KOREAN -> when (target) {
            BlockTarget.YOUTUBE_SHORTS -> "세로형 쇼츠 플레이어 및 쇼츠 탭"
            BlockTarget.INSTAGRAM_REELS -> "릴스 탭・홈이나 검색에서 여는 릴스 영상"
            BlockTarget.INSTAGRAM_STORIES -> "24시간 후 사라지는 전체화면 스토리"
            BlockTarget.INSTAGRAM_PHOTOS -> "홈 피드 및 탐색 탭의 사진・일반 게시물"
            BlockTarget.X_TIMELINE -> "X 앱 및 브라우저 X 전체 접근"
            BlockTarget.GOOGLE_DISCOVER -> "Google 앱 및 홈 좌측 스와이프 기사 피드"
        }
    }

    fun targetAllowedNote(target: BlockTarget, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> target.allowedNote
        AppLanguage.KOREAN -> when (target) {
            BlockTarget.YOUTUBE_SHORTS -> "일반 영상・구독・검색은 이용 가능"
            BlockTarget.INSTAGRAM_REELS -> "DM・설정・(허용 시) 스토리 및 사진 이용 가능"
            BlockTarget.INSTAGRAM_STORIES -> "DM・설정・(다른 제한이 없으면) 사진 피드 이용 가능"
            BlockTarget.INSTAGRAM_PHOTOS -> "DM・프로필・(스토리 허용 시 홈 상단 스토리) 이용 가능"
            BlockTarget.X_TIMELINE -> "제한 시간(설정 시) 내에만 이용 가능 / 0분 시 앱 전체 차단"
            BlockTarget.GOOGLE_DISCOVER -> "Google 검색창・음성 검색・일반 웹 검색 이용 가능"
        }
    }

    fun targetDetectionNote(target: BlockTarget, lang: AppLanguage): String = when (lang) {
        AppLanguage.JAPANESE -> target.detectionNote
        AppLanguage.KOREAN -> when (target) {
            BlockTarget.YOUTUBE_SHORTS -> "쇼츠 전용 플레이어의 UI 노드(reel_player 등), 선택된 쇼츠 탭, 브라우저의 /shorts/ URL을 감지합니다."
            BlockTarget.INSTAGRAM_REELS -> "릴스 탭 버튼을 검은색으로 막고, 홈 화면은 상단 스토리만 남긴 채 하단 전체를 검은색으로 가려 스크롤을 잠급니다. 검색・DM 등에서 릴스를 열면 즉시 차단합니다."
            BlockTarget.INSTAGRAM_STORIES -> "스토리 뷰어 화면(reel_viewer / story_progress_bar 등)을 릴스와 구분해 감지합니다."
            BlockTarget.INSTAGRAM_PHOTOS -> "홈 화면은 상단 스토리 영역만 남기고 하단 전체를 검은색으로 가려 스크롤을 막으며, 탐색 탭 등의 피드 화면은 차단합니다."
            BlockTarget.X_TIMELINE -> "X 앱(com.twitter.android 등) 및 브라우저의 x.com / twitter.com 전체 접근을 감지 대상으로 합니다."
            BlockTarget.GOOGLE_DISCOVER -> "검색 입력창에 포커스가 없는 상태에서 Discover 피드가 표시되면 감지하여 홈으로 되돌립니다."
        }
    }
}
