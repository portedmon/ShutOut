package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppLanguage
import com.example.domain.BlockRuleEngine
import com.example.domain.BlockStatus
import com.example.domain.BlockTarget
import com.example.ui.AppStrings
import com.example.ui.BlockRuleUiModel
import com.example.ui.MainUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalShutoutColors

private enum class PlatformFilter {
    ALL,
    YOUTUBE,
    INSTAGRAM,
    X,
    GOOGLE,
    ;

    fun label(lang: AppLanguage): String = when (this) {
        ALL -> AppStrings.filterAll(lang)
        YOUTUBE -> "YouTube"
        INSTAGRAM -> "Instagram"
        X -> "X"
        GOOGLE -> "Google"
    }
}

private val LimitPresetMinutes = listOf(
    0, 5, 10, 15, 30, 60, 90, 120, BlockRuleEngine.LIMIT_UNLIMITED
)

@Composable
fun ShieldsScreen(
    uiState: MainUiState,
    onRuleSwitchToggled: (BlockRuleUiModel) -> Unit,
    onOpenLimitEditor: (BlockTarget) -> Unit,
    onCancelCooldown: (BlockTarget) -> Unit,
    onApplyLimitChange: (BlockTarget, Int) -> Unit,
    onDismissLimitEditor: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = uiState.settings.language
    var selectedFilter by remember { mutableStateOf(PlatformFilter.ALL) }

    val filteredRules = remember(uiState.rules, selectedFilter) {
        when (selectedFilter) {
            PlatformFilter.ALL -> uiState.rules
            PlatformFilter.YOUTUBE -> uiState.rules.filter { it.target == BlockTarget.YOUTUBE_SHORTS }
            PlatformFilter.INSTAGRAM -> uiState.rules.filter {
                it.target == BlockTarget.INSTAGRAM_REELS ||
                    it.target == BlockTarget.INSTAGRAM_STORIES ||
                    it.target == BlockTarget.INSTAGRAM_PHOTOS
            }
            PlatformFilter.X -> uiState.rules.filter { it.target == BlockTarget.X_TIMELINE }
            PlatformFilter.GOOGLE -> uiState.rules.filter { it.target == BlockTarget.GOOGLE_DISCOVER }
        }
    }

    val reelsRule = uiState.rules.firstOrNull { it.target == BlockTarget.INSTAGRAM_REELS }
    val photosRule = uiState.rules.firstOrNull { it.target == BlockTarget.INSTAGRAM_PHOTOS }
    val isPartialBlackoutActive = uiState.settings.useInstagramPartialBlackout &&
        (reelsRule?.isRestricted == true || photosRule?.isRestricted == true)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero_banner") {
            SanctuaryHeroCard(uiState = uiState, lang = lang)
        }

        if (!uiState.isAccessibilityEnabled) {
            item(key = "accessibility_setup_banner") {
                AccessibilitySetupCard(lang = lang, onOpenSettings = onOpenAccessibilitySettings)
            }
        }

        if (isPartialBlackoutActive) {
            item(key = "partial_blackout_hint") {
                PartialBlackoutInfoCard(lang = lang)
            }
        }

        item(key = "platform_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(PlatformFilter.entries, key = { it.name }) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label(lang)) },
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        items(filteredRules, key = { it.target.id }) { rule ->
            TargetRuleCard(
                rule = rule,
                cooldownHours = uiState.settings.cooldownHours,
                lang = lang,
                onSwitchToggle = { onRuleSwitchToggled(rule) },
                onOpenLimitEditor = { onOpenLimitEditor(rule.target) },
                onCancelCooldown = { onCancelCooldown(rule.target) },
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    val editingTarget = uiState.editingLimitTarget
    val editingRule = uiState.rules.firstOrNull { it.target == editingTarget }
    if (editingRule != null) {
        LimitEditorDialog(
            rule = editingRule,
            cooldownHours = uiState.settings.cooldownHours,
            lang = lang,
            onApply = { selectedLimit -> onApplyLimitChange(editingRule.target, selectedLimit) },
            onDismiss = onDismissLimitEditor,
        )
    }
}

@Composable
private fun SanctuaryHeroCard(
    uiState: MainUiState,
    lang: AppLanguage,
) {
    val shutoutColors = LocalShutoutColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_focus_sanctuary_1796676967586),
                contentDescription = AppStrings.heroBannerContentDesc(lang),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC070B14),
                                Color(0xE60F172A),
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = shutoutColors.protectedAccent,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = "ShutOut Guard",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFF8FAFC),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (uiState.isAccessibilityEnabled) {
                            Color(0xFF134E4A)
                        } else {
                            Color(0xFF451A03)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.isAccessibilityEnabled) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = null,
                                tint = if (uiState.isAccessibilityEnabled) {
                                    Color(0xFF2DD4BF)
                                } else {
                                    Color(0xFFFBBF24)
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (uiState.isAccessibilityEnabled) {
                                    AppStrings.statusMonitoring(lang)
                                } else {
                                    AppStrings.statusIncomplete(lang)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF8FAFC),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = AppStrings.shieldsActiveCount(
                            active = uiState.activeShieldCount,
                            total = uiState.rules.size,
                            lang = lang,
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFF8FAFC),
                    )
                    Text(
                        text = AppStrings.heroRuleSummary(uiState.settings.cooldownHours, lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMetricPill(label = AppStrings.metricCooldown(lang), value = "${uiState.cooldownCount}")
                    HeroMetricPill(label = AppStrings.metricTotalBlocks(lang), value = "${uiState.totalBlocks}")
                    HeroMetricPill(label = AppStrings.metricRelapses(lang), value = "${uiState.totalRelapses}")
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0x4D1E293B),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF94A3B8),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = Color(0xFFF8FAFC),
            )
        }
    }
}

@Composable
private fun PartialBlackoutInfoCard(lang: AppLanguage) {
    val shutoutColors = LocalShutoutColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = shutoutColors.protectedContainer,
        border = BorderStroke(1.dp, shutoutColors.protectedAccent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.VisibilityOff,
                contentDescription = null,
                tint = shutoutColors.protectedAccent,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = AppStrings.partialBlackoutHint(lang),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AccessibilitySetupCard(
    lang: AppLanguage,
    onOpenSettings: () -> Unit,
) {
    val shutoutColors = LocalShutoutColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = shutoutColors.cooldownContainer),
        border = BorderStroke(1.dp, shutoutColors.cooldownAccent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccessibilityNew,
                    contentDescription = null,
                    tint = shutoutColors.cooldownAccent,
                )
                Text(
                    text = AppStrings.accessibilitySetupTitle(lang),
                    style = MaterialTheme.typography.titleMedium,
                    color = shutoutColors.onCooldownContainer,
                )
            }
            Text(
                text = AppStrings.accessibilitySetupBody(lang),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_accessibility_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(AppStrings.openAccessibilitySettings(lang))
            }
        }
    }
}

@Composable
private fun TargetRuleCard(
    rule: BlockRuleUiModel,
    cooldownHours: Int,
    lang: AppLanguage,
    onSwitchToggle: () -> Unit,
    onOpenLimitEditor: () -> Unit,
    onCancelCooldown: () -> Unit,
) {
    val shutoutColors = LocalShutoutColors.current
    val isChecked = rule.isRestricted
    val targetDisplayName = AppStrings.targetDisplayName(rule.target, lang)

    val borderColor = when (rule.status) {
        BlockStatus.OFF -> MaterialTheme.colorScheme.outlineVariant
        BlockStatus.ACTIVE -> shutoutColors.protectedAccent.copy(alpha = 0.55f)
        BlockStatus.COOLDOWN -> shutoutColors.cooldownAccent.copy(alpha = 0.75f)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("target_card_${rule.target.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val iconBg = when (rule.status) {
                        BlockStatus.OFF -> MaterialTheme.colorScheme.surfaceContainerHigh
                        BlockStatus.ACTIVE -> shutoutColors.protectedContainer
                        BlockStatus.COOLDOWN -> shutoutColors.cooldownContainer
                    }
                    val iconTint = when (rule.status) {
                        BlockStatus.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
                        BlockStatus.ACTIVE -> shutoutColors.protectedAccent
                        BlockStatus.COOLDOWN -> shutoutColors.cooldownAccent
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = iconForTarget(rule.target),
                            contentDescription = targetDisplayName,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = targetDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            LimitBadge(rule = rule, lang = lang)
                        }
                        Text(
                            text = AppStrings.targetSubtitle(rule.target, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Switch(
                    checked = isChecked,
                    onCheckedChange = { onSwitchToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = if (rule.status == BlockStatus.COOLDOWN) {
                            shutoutColors.cooldownAccent
                        } else {
                            shutoutColors.protectedAccent
                        },
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("target_toggle_${rule.target.id}"),
                )
            }

            // Daily time allowance bar when dailyLimitMinutes > 0
            if (rule.dailyLimitMinutes > 0) {
                val usedSeconds = (rule.usedTodayMillis / 1000L).toInt()
                val usedMin = usedSeconds / 60
                val usedSec = usedSeconds % 60
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = AppStrings.todayUsageLabel(lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = String.format("%02d:%02d / %d:00", usedMin, usedSec, rule.dailyLimitMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rule.usageProgress >= 1f) {
                                shutoutColors.relapseAccent
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    LinearProgressIndicator(
                        progress = { rule.usageProgress },
                        color = if (rule.usageProgress >= 1f) {
                            shutoutColors.relapseAccent
                        } else {
                            shutoutColors.protectedAccent
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                    )
                }
            }

            // Allowed scope + Configure time limit button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = AppStrings.targetAllowedNote(rule.target, lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onOpenLimitEditor,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_limit_${rule.target.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(AppStrings.editTimeAndUnlock(lang))
                }
            }

            // Active Cooldown Banner
            AnimatedVisibility(
                visible = rule.status == BlockStatus.COOLDOWN,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val pendingLabel = rule.pendingLimitMinutes?.let {
                    BlockRuleEngine.formatLimitLabel(it, lang)
                } ?: AppStrings.noLimitFallback(lang)
                val currentLimitLabel = BlockRuleEngine.formatLimitLabel(rule.dailyLimitMinutes, lang)

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = shutoutColors.cooldownContainer,
                    border = BorderStroke(1.dp, shutoutColors.cooldownAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HourglassTop,
                                    contentDescription = null,
                                    tint = shutoutColors.cooldownAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = AppStrings.pendingTransitionTo(pendingLabel, lang),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = shutoutColors.onCooldownContainer,
                                )
                            }
                            Text(
                                text = formatCountdown(rule.remainingMillis),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = shutoutColors.cooldownAccent,
                                modifier = Modifier.testTag("cooldown_timer_${rule.target.id}"),
                            )
                        }

                        LinearProgressIndicator(
                            progress = { rule.cooldownProgress },
                            color = shutoutColors.cooldownAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                        )

                        Text(
                            text = AppStrings.cooldownWarningBody(cooldownHours, currentLimitLabel, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            OutlinedButton(
                                onClick = onCancelCooldown,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("cancel_cooldown_${rule.target.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(AppStrings.keepCurrentLimit(lang))
                            }
                        }
                    }
                }
            }

            // Stats footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (rule.blockedCount > 0) {
                        Text(
                            text = AppStrings.blockedCountLabel(rule.blockedCount, lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (rule.relapseCount > 0) {
                        Text(
                            text = AppStrings.relapseCountLabel(rule.relapseCount, lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = shutoutColors.relapseAccent,
                        )
                    }
                }

                Text(
                    text = AppStrings.appInstalledLabel(rule.isAppInstalled, lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rule.isAppInstalled) {
                        shutoutColors.protectedAccent
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun LimitBadge(
    rule: BlockRuleUiModel,
    lang: AppLanguage,
) {
    val shutoutColors = LocalShutoutColors.current
    val isCooldown = rule.status == BlockStatus.COOLDOWN
    val label = AppStrings.limitBadgeLabel(rule.dailyLimitMinutes, isCooldown, lang)
    val (bg, fg) = when {
        isCooldown -> shutoutColors.cooldownContainer to shutoutColors.onCooldownContainer
        rule.dailyLimitMinutes >= 0 -> shutoutColors.protectedContainer to shutoutColors.onProtectedContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitEditorDialog(
    rule: BlockRuleUiModel,
    cooldownHours: Int,
    lang: AppLanguage,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val shutoutColors = LocalShutoutColors.current
    var selectedLimit by remember(rule.target.id, rule.dailyLimitMinutes) {
        mutableIntStateOf(rule.dailyLimitMinutes)
    }

    val isSameAsCurrent = selectedLimit == rule.dailyLimitMinutes
    val isStricter = BlockRuleEngine.isStricter(selectedLimit, rule.dailyLimitMinutes)
    val isLooser = BlockRuleEngine.isLooser(selectedLimit, rule.dailyLimitMinutes)
    val targetDisplayName = AppStrings.targetDisplayName(rule.target, lang)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.LockClock,
                contentDescription = null,
                tint = if (isLooser) shutoutColors.cooldownAccent else shutoutColors.protectedAccent,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(text = AppStrings.limitEditorTitle(targetDisplayName, lang))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = AppStrings.currentLimitPrefix(
                        BlockRuleEngine.formatLimitLabel(rule.dailyLimitMinutes, lang),
                        lang,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = AppStrings.steppedLimitExplanation(cooldownHours, lang),
                    style = MaterialTheme.typography.bodyMedium,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LimitPresetMinutes.forEach { preset ->
                        FilterChip(
                            selected = selectedLimit == preset,
                            onClick = { selectedLimit = preset },
                            label = { Text(BlockRuleEngine.formatLimitLabel(preset, lang)) },
                            modifier = Modifier.testTag("limit_preset_$preset"),
                        )
                    }
                }

                when {
                    isStricter -> {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = shutoutColors.protectedContainer,
                        ) {
                            Text(
                                text = AppStrings.stricterChangeNotice(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = shutoutColors.onProtectedContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    isLooser -> {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = shutoutColors.relapseContainer,
                        ) {
                            Text(
                                text = AppStrings.looserChangeNotice(cooldownHours, lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = shutoutColors.onRelapseContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedLimit) },
                enabled = !isSameAsCurrent || rule.status == BlockStatus.COOLDOWN,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLooser) shutoutColors.cooldownAccent else shutoutColors.protectedAccent,
                    contentColor = Color(0xFF0F172A),
                ),
                modifier = Modifier.testTag("apply_limit_button"),
            ) {
                Text(
                    when {
                        isSameAsCurrent && rule.status == BlockStatus.COOLDOWN -> AppStrings.keepCurrentLimit(lang)
                        isLooser -> AppStrings.scheduleChangeButton(cooldownHours, lang)
                        else -> AppStrings.applyNowButton(lang)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_limit_button"),
            ) {
                Text(AppStrings.closeButton(lang))
            }
        },
    )
}
