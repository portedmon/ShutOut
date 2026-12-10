package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.BlockStatus
import com.example.domain.BlockTarget
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import com.example.ui.TestInterceptionPreview
import com.example.ui.theme.LocalShutoutColors

private val CooldownHourOptions = listOf(24, 48, 72, 168)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onOpenAccessibilitySettings: () -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateCooldownHours: (Int) -> Unit,
    onUpdateOverlayEnabled: (Boolean) -> Unit,
    onUpdateGoHomeOnBlock: (Boolean) -> Unit,
    onUpdateInstagramPartialBlackout: (Boolean) -> Unit,
    onRunInterceptionTest: (BlockTarget) -> Unit,
    onDismissTestPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shutoutColors = LocalShutoutColors.current
    val lang = uiState.settings.language
    val testableRules = uiState.rules.filter { it.isRestricted }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = AppStrings.settingsHeaderTitle(lang),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = AppStrings.settingsHeaderSubtitle(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 0. Display Language Selector
        item(key = "language_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = AppStrings.languageCardTitle(lang),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = AppStrings.languageCardDescription(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { option ->
                            FilterChip(
                                selected = lang == option,
                                onClick = { onUpdateLanguage(option) },
                                label = { Text(option.nativeLabel) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("language_option_${option.code}"),
                            )
                        }
                    }
                }
            }
        }

        // 1. Accessibility Service Setup
        item(key = "accessibility_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (uiState.isAccessibilityEnabled) {
                        shutoutColors.protectedAccent.copy(alpha = 0.5f)
                    } else {
                        shutoutColors.cooldownAccent.copy(alpha = 0.7f)
                    },
                ),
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
                            tint = if (uiState.isAccessibilityEnabled) {
                                shutoutColors.protectedAccent
                            } else {
                                shutoutColors.cooldownAccent
                            },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.accessibilityCardTitle(lang),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (uiState.isAccessibilityEnabled) {
                                    AppStrings.accessibilityEnabledSubtitle(lang)
                                } else {
                                    AppStrings.accessibilityDisabledSubtitle(lang)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (uiState.isAccessibilityEnabled) {
                                    shutoutColors.protectedAccent
                                } else {
                                    shutoutColors.cooldownAccent
                                },
                            )
                        }
                    }

                    Text(
                        text = AppStrings.accessibilityStepsGuide(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_open_accessibility_button"),
                    ) {
                        Text(
                            if (uiState.isAccessibilityEnabled) {
                                AppStrings.checkAccessibilitySettings(lang)
                            } else {
                                AppStrings.openAccessibilitySettings(lang)
                            }
                        )
                    }
                }
            }
        }

        // 2. Minimum Cooldown Duration
        item(key = "cooldown_duration_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = AppStrings.cooldownCardTitle(lang),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = AppStrings.cooldownCardBody(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CooldownHourOptions.forEach { hours ->
                            FilterChip(
                                selected = uiState.settings.cooldownHours == hours,
                                onClick = { onUpdateCooldownHours(hours) },
                                label = { Text(AppStrings.cooldownOptionLabel(hours, lang)) },
                                modifier = Modifier.testTag("cooldown_option_$hours"),
                            )
                        }
                    }
                }
            }
        }

        // 3. Interception Behavior
        item(key = "behavior_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = AppStrings.behaviorCardTitle(lang),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.partialBlackoutToggleTitle(lang),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = AppStrings.partialBlackoutToggleBody(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.settings.useInstagramPartialBlackout,
                            onCheckedChange = onUpdateInstagramPartialBlackout,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_instagram_blackout"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.overlayToggleTitle(lang),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = AppStrings.overlayToggleBody(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.settings.showInterceptionOverlay,
                            onCheckedChange = onUpdateOverlayEnabled,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.goHomeToggleTitle(lang),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = AppStrings.goHomeToggleBody(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.settings.goHomeOnBlock,
                            onCheckedChange = onUpdateGoHomeOnBlock,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }
        }

        // 4. Interactive Verification / Behavior Test
        item(key = "behavior_test_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = AppStrings.testCardTitle(lang),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = AppStrings.testCardBody(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (testableRules.isEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                text = AppStrings.testEmptyHint(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            testableRules.forEach { rule ->
                                val suffix = AppStrings.testTriggerSuffix(
                                    isCooldown = rule.status == BlockStatus.COOLDOWN,
                                    lang = lang,
                                )
                                OutlinedButton(
                                    onClick = { onRunInterceptionTest(rule.target) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("test_trigger_${rule.target.id}"),
                                ) {
                                    Text("${AppStrings.targetDisplayName(rule.target, lang)}$suffix")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Technical Architecture & Caveats
        item(key = "technical_notes_card") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = AppStrings.technicalNotesTitle(lang),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    BlockTarget.entries.forEach { target ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "• ${AppStrings.targetDisplayName(target, lang)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = AppStrings.targetDetectionNote(target, lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = AppStrings.technicalNotesFooter(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "settings_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    val preview = uiState.testPreview
    if (preview != null) {
        TestPreviewDialog(
            preview = preview,
            lang = lang,
            onDismiss = onDismissTestPreview,
        )
    }
}

@Composable
private fun TestPreviewDialog(
    preview: TestInterceptionPreview,
    lang: AppLanguage,
    onDismiss: () -> Unit,
) {
    val shutoutColors = LocalShutoutColors.current
    val accent = when {
        preview.wasRelapseReset -> shutoutColors.relapseAccent
        preview.shouldBlock -> shutoutColors.protectedAccent
        else -> shutoutColors.cooldownAccent
    }
    val targetName = AppStrings.targetDisplayName(preview.target, lang)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (preview.wasRelapseReset) Icons.Rounded.WarningAmber else Icons.Rounded.Shield,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(
                text = AppStrings.testDialogTitle(
                    wasRelapseReset = preview.wasRelapseReset,
                    shouldBlock = preview.shouldBlock,
                    lang = lang,
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = AppStrings.testDialogBody(
                        targetName = targetName,
                        shouldBlock = preview.shouldBlock,
                        lang = lang,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (preview.shouldBlock) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (preview.wasRelapseReset) shutoutColors.relapseContainer else shutoutColors.protectedContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = AppStrings.testDialogDetailNote(
                                    wasRelapseReset = preview.wasRelapseReset,
                                    lang = lang,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(AppStrings.confirmButton(lang))
            }
        },
    )
}
