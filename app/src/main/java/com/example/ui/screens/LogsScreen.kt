package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BlockEventEntity
import com.example.domain.AppLanguage
import com.example.domain.BlockEventType
import com.example.domain.BlockTarget
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalShutoutColors

private enum class LogFilter {
    ALL,
    BLOCKS,
    RELAPSES,
    CHANGES,
    ;

    fun label(lang: AppLanguage): String = when (this) {
        ALL -> AppStrings.filterAll(lang)
        BLOCKS -> AppStrings.logFilterBlocks(lang)
        RELAPSES -> AppStrings.logFilterRelapses(lang)
        CHANGES -> AppStrings.logFilterChanges(lang)
    }
}

@Composable
fun LogsScreen(
    uiState: MainUiState,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = uiState.settings.language
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filteredEvents = remember(uiState.events, selectedFilter) {
        when (selectedFilter) {
            LogFilter.ALL -> uiState.events
            LogFilter.BLOCKS -> uiState.events.filter {
                it.eventType == BlockEventType.BLOCKED.name
            }
            LogFilter.RELAPSES -> uiState.events.filter {
                it.eventType == BlockEventType.RELAPSE_RESET.name
            }
            LogFilter.CHANGES -> uiState.events.filter {
                it.eventType == BlockEventType.ENABLED.name ||
                    it.eventType == BlockEventType.LIMIT_TIGHTENED.name ||
                    it.eventType == BlockEventType.LOOSEN_REQUESTED.name ||
                    it.eventType == BlockEventType.COOLDOWN_CANCELLED.name ||
                    it.eventType == BlockEventType.COOLDOWN_COMPLETED.name
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "logs_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppStrings.logsHeaderTitle(lang),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = AppStrings.logsHeaderSubtitle(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (uiState.events.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_logs_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = AppStrings.clearLogsContentDesc(lang),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item(key = "logs_summary_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryStatCard(
                    title = AppStrings.summaryTotalBlocks(lang),
                    value = "${uiState.totalBlocks}",
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    title = AppStrings.summaryRelapses(lang),
                    value = "${uiState.totalRelapses}",
                    isWarning = uiState.totalRelapses > 0,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    title = AppStrings.summaryCooldownRules(lang),
                    value = "${uiState.cooldownCount}",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "logs_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(LogFilter.entries, key = { it.name }) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label(lang)) },
                    )
                }
            }
        }

        if (filteredEvents.isEmpty()) {
            item(key = "empty_logs") {
                EmptyLogsCard(lang = lang)
            }
        } else {
            items(filteredEvents, key = { it.id }) { event ->
                EventLogCard(event = event, lang = lang)
            }
        }

        item(key = "logs_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(AppStrings.clearLogsConfirmTitle(lang)) },
            text = { Text(AppStrings.clearLogsConfirmBody(lang)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearLogs()
                    }
                ) {
                    Text(AppStrings.clearLogsConfirmButton(lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(AppStrings.cancelButton(lang))
                }
            },
        )
    }
}

@Composable
private fun SummaryStatCard(
    title: String,
    value: String,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shutoutColors = LocalShutoutColors.current
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = if (isWarning) shutoutColors.relapseAccent else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EventLogCard(
    event: BlockEventEntity,
    lang: AppLanguage,
) {
    val shutoutColors = LocalShutoutColors.current
    val type = runCatching { BlockEventType.valueOf(event.eventType) }
        .getOrDefault(BlockEventType.BLOCKED)
    val targetName = BlockTarget.fromId(event.targetId)?.let {
        AppStrings.targetDisplayName(it, lang)
    } ?: event.targetId
    val badgeLabel = AppStrings.eventBadgeLabel(type, lang)

    val (icon, bg, tint) = when (type) {
        BlockEventType.BLOCKED -> Triple(
            Icons.Rounded.Block,
            shutoutColors.protectedContainer,
            shutoutColors.protectedAccent,
        )
        BlockEventType.RELAPSE_RESET -> Triple(
            Icons.Rounded.RestartAlt,
            shutoutColors.relapseContainer,
            shutoutColors.relapseAccent,
        )
        BlockEventType.LOOSEN_REQUESTED -> Triple(
            Icons.Rounded.HourglassTop,
            shutoutColors.cooldownContainer,
            shutoutColors.cooldownAccent,
        )
        BlockEventType.COOLDOWN_COMPLETED -> Triple(
            Icons.Rounded.CheckCircle,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BlockEventType.ENABLED,
        BlockEventType.LIMIT_TIGHTENED,
        BlockEventType.COOLDOWN_CANCELLED,
        -> Triple(
            Icons.Rounded.Lock,
            shutoutColors.protectedContainer,
            shutoutColors.protectedAccent,
        )
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = badgeLabel,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
                        Text(
                            text = targetName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = bg,
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = formatTimestamp(event.timestampMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = event.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyLogsCard(lang: AppLanguage) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = AppStrings.emptyLogsTitle(lang),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = AppStrings.emptyLogsBody(lang),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
