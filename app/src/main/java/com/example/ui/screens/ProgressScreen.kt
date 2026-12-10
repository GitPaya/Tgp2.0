package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuizSettings
import com.example.data.ReviewQueueKind
import com.example.ui.components.IosScoreRing
import com.example.ui.components.TgpPanel
import com.example.ui.theme.LocalTgpColors
import com.example.viewmodel.TgpUiState
import com.example.viewmodel.TgpViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProgressScreen(
    uiState: TgpUiState,
    viewModel: TgpViewModel,
    isExpanded: Boolean,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(uiState.persisted.stats, uiState.bank) { uiState.topicProgressRows() }
    val attempts = rows.sumOf { it.attempts }
    val hits = rows.sumOf { it.hits }
    val seen = uiState.persisted.stats.size
    val totalQuestions = uiState.bank.questionIds.size
    val dueCount = remember(uiState.persisted.stats, uiState.bank) { uiState.queue(ReviewQueueKind.DUE).size }
    val accuracyLabel = if (attempts > 0) "${Math.round(100f * hits / attempts)}%" else "—"

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = if (isExpanded) 32.dp else 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "progress_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.progress_title),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = stringResource(R.string.progress_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isExpanded) {
                item(key = "progress_expanded_grid") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        TopicsStatsPanel(
                            seen = seen,
                            totalQuestions = totalQuestions,
                            accuracyLabel = accuracyLabel,
                            dueCount = dueCount,
                            rows = rows,
                            modifier = Modifier.weight(1.45f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HistoryPanel(uiState = uiState, viewModel = viewModel)
                            TransferPanel(onExportClick = onExportClick, onImportClick = onImportClick)
                        }
                    }
                }
            } else {
                item(key = "progress_topics") {
                    TopicsStatsPanel(
                        seen = seen,
                        totalQuestions = totalQuestions,
                        accuracyLabel = accuracyLabel,
                        dueCount = dueCount,
                        rows = rows
                    )
                }
                item(key = "progress_history") {
                    HistoryPanel(uiState = uiState, viewModel = viewModel)
                }
                item(key = "progress_transfer") {
                    TransferPanel(onExportClick = onExportClick, onImportClick = onImportClick)
                }
            }
        }
    }
}

@Composable
private fun TopicsStatsPanel(
    seen: Int,
    totalQuestions: Int,
    accuracyLabel: String,
    dueCount: Int,
    rows: List<com.example.viewmodel.TopicProgressRow>,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val masteryRatio = seen.toFloat() / totalQuestions.coerceAtLeast(1)
    val masteryPercent = Math.round(masteryRatio * 100f)

    TgpPanel(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IosScoreRing(
                progress = masteryRatio,
                centerTitle = "$masteryPercent%",
                centerSubtitle = stringResource(R.string.progress_overall_mastery),
                accentColor = ext.accent,
                size = 96.dp,
                strokeWidth = 8.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        value = "$seen/$totalQuestions",
                        label = stringResource(R.string.progress_tile_seen),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        value = accuracyLabel,
                        label = stringResource(R.string.progress_tile_accuracy),
                        modifier = Modifier.weight(1f)
                    )
                }
                MetricTile(
                    value = dueCount.toString(),
                    label = stringResource(R.string.progress_tile_due),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.progress_by_topics),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(10.dp))

        rows.forEachIndexed { idx, row ->
            val progress by animateFloatAsState(
                targetValue = row.seen.toFloat() / row.total.coerceAtLeast(1),
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
                label = "topic_progress_${row.topic.index}"
            )
            val accuracy = row.accuracyPercent
            val badgeBg = when {
                accuracy == null -> ext.soft
                accuracy >= 80 -> ext.goodBg
                accuracy >= 50 -> ext.warnBg
                else -> ext.badBg
            }
            val badgeFg = when {
                accuracy == null -> MaterialTheme.colorScheme.onSurfaceVariant
                accuracy >= 80 -> ext.good
                accuracy >= 50 -> ext.warn
                else -> ext.bad
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = row.topic.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = row.accuracyPercent?.let {
                                stringResource(R.string.progress_accuracy_format, it)
                            } ?: stringResource(R.string.progress_no_answers),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.progress_covered_format, row.seen, row.total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(100.dp)),
                    color = ext.accent,
                    trackColor = ext.soft,
                    strokeCap = StrokeCap.Round
                )
            }
            if (idx < rows.lastIndex) {
                HorizontalDivider(thickness = 0.6.dp, color = ext.hairline)
            }
        }
    }
}

@Composable
private fun MetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ext.soft
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HistoryPanel(
    uiState: TgpUiState,
    viewModel: TgpViewModel
) {
    val ext = LocalTgpColors.current
    val dateFormat = remember {
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("ru-RU"))
    }

    TgpPanel {
        Text(
            text = stringResource(R.string.progress_history_title),
            style = MaterialTheme.typography.headlineSmall
        )
        if (uiState.persisted.result != null) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { viewModel.openLastResult() },
                shape = RoundedCornerShape(100.dp),
                border = BorderStroke(0.8.dp, ext.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("progress_open_last_result")
            ) {
                Text(
                    text = stringResource(R.string.progress_last_result),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        val recent = uiState.persisted.history.take(10)
        if (recent.isEmpty()) {
            Text(
                text = stringResource(R.string.progress_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            recent.forEachIndexed { idx, row ->
                val pct = Math.round(100f * row.right / row.total.coerceAtLeast(1))
                val pillBg = when {
                    pct >= 80 -> ext.goodBg
                    pct >= 50 -> ext.warnBg
                    else -> ext.badBg
                }
                val pillFg = when {
                    pct >= 80 -> ext.good
                    pct >= 50 -> ext.warn
                    else -> ext.bad
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (row.mode == QuizSettings.MODE_EXAM) R.string.mode_exam else R.string.mode_study
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.progress_history_meta_format,
                                dateFormat.format(Date(row.date)),
                                row.answered
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = pillBg
                    ) {
                        Text(
                            text = "${row.right} / ${row.total}",
                            style = MaterialTheme.typography.labelLarge,
                            color = pillFg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                if (idx < recent.lastIndex) {
                    HorizontalDivider(thickness = 0.6.dp, color = ext.hairline)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferPanel(
    onExportClick: () -> Unit,
    onImportClick: () -> Unit
) {
    val ext = LocalTgpColors.current
    TgpPanel {
        Text(
            text = stringResource(R.string.progress_transfer_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.progress_transfer_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onExportClick,
                shape = RoundedCornerShape(100.dp),
                border = BorderStroke(0.8.dp, ext.border),
                modifier = Modifier
                    .height(46.dp)
                    .testTag("progress_export_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.progress_export),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            OutlinedButton(
                onClick = onImportClick,
                shape = RoundedCornerShape(100.dp),
                border = BorderStroke(0.8.dp, ext.border),
                modifier = Modifier
                    .height(46.dp)
                    .testTag("progress_import_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Upload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.progress_import),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
