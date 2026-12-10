package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExplanationUiState
import com.example.data.QuizSettings
import com.example.data.ResultFilter
import com.example.ui.components.AiExplanationSection
import com.example.ui.components.IosScoreRing
import com.example.ui.components.IosSegmentedControl
import com.example.ui.components.TgpPanel
import com.example.ui.theme.LocalTgpColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.TgpUiState
import com.example.viewmodel.TgpViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(
    uiState: TgpUiState,
    viewModel: TgpViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }

    val run = uiState.persisted.result ?: return
    val ext = LocalTgpColors.current

    val answered = run.entries.filter { viewModel.isAnswered(run.mode, it) }
    val rightCount = answered.count { viewModel.isCorrect(it, uiState.bank) }
    val wrongCount = answered.size - rightCount
    val skippedCount = run.entries.size - answered.size
    val missedEntries = run.entries.filter {
        !viewModel.isAnswered(run.mode, it) || !viewModel.isCorrect(it, uiState.bank)
    }
    val totalCount = run.entries.size.coerceAtLeast(1)
    val ratio = rightCount.toFloat() / totalCount
    val percent = Math.round(100f * ratio)
    val visibleEntries = if (uiState.resultFilter == ResultFilter.ALL) run.entries else missedEntries

    val scoreAccent = when {
        percent >= 80 -> ext.good
        percent >= 50 -> ext.warn
        else -> ext.bad
    }
    val verdictRes = when {
        percent >= 80 -> R.string.result_verdict_great
        percent >= 50 -> R.string.result_verdict_good
        else -> R.string.result_verdict_practice
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "result_summary") {
                TgpPanel(contentPadding = 20.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        IosScoreRing(
                            progress = ratio,
                            centerTitle = "$percent%",
                            centerSubtitle = "$rightCount / ${run.entries.size}",
                            accentColor = scoreAccent,
                            size = 108.dp,
                            strokeWidth = 9.dp
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = ext.soft
                            ) {
                                Text(
                                    text = stringResource(
                                        if (run.mode == QuizSettings.MODE_EXAM) R.string.mode_exam else R.string.mode_study
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = stringResource(verdictRes),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.result_title),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResultMetricPill(
                            value = rightCount.toString(),
                            label = stringResource(R.string.result_metric_correct),
                            tint = ext.good,
                            bg = ext.goodBg,
                            modifier = Modifier.weight(1f)
                        )
                        ResultMetricPill(
                            value = wrongCount.toString(),
                            label = stringResource(R.string.result_metric_wrong),
                            tint = ext.bad,
                            bg = ext.badBg,
                            modifier = Modifier.weight(1f)
                        )
                        ResultMetricPill(
                            value = skippedCount.toString(),
                            label = stringResource(R.string.result_metric_skipped),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            bg = ext.soft,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (missedEntries.isNotEmpty()) {
                            Button(
                                onClick = { viewModel.retryMissedFromResult() },
                                shape = RoundedCornerShape(100.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("result_retry_missed_button")
                            ) {
                                Text(text = stringResource(R.string.result_retry_missed))
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.retryAllFromResult() },
                            shape = RoundedCornerShape(100.dp),
                            border = BorderStroke(0.8.dp, ext.border),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("result_retry_all_button")
                        ) {
                            Text(
                                text = stringResource(R.string.result_retry_all),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = { viewModel.navigateTo(AppScreen.HOME) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("result_home_button")
                        ) {
                            Text(
                                text = stringResource(R.string.quiz_back_to_topics),
                                color = ext.accent
                            )
                        }
                    }
                }
            }

            item(key = "result_review") {
                TgpPanel {
                    Text(
                        text = stringResource(R.string.result_review_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    IosSegmentedControl(
                        options = listOf(
                            stringResource(R.string.result_filter_missed),
                            stringResource(R.string.result_filter_all)
                        ),
                        selectedIndex = if (uiState.resultFilter == ResultFilter.ALL) 1 else 0,
                        onSelect = { idx ->
                            viewModel.setResultFilter(
                                if (idx == 1) ResultFilter.ALL else ResultFilter.MISSED
                            )
                        },
                        testTags = listOf("result_filter_missed", "result_filter_all")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (visibleEntries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.result_no_missed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    } else {
                        visibleEntries.forEachIndexed { idx, item ->
                            val question = uiState.bank.questionMap[item.id] ?: return@forEachIndexed
                            val submitted = viewModel.isAnswered(run.mode, item)
                            val correct = submitted && viewModel.isCorrect(item, uiState.bank)
                            val selectedForAi = if (submitted) item.pick else null
                            val explainKey = viewModel.explanationKey(question.id, selectedForAi)

                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.7.dp,
                                    color = ext.hairline,
                                    modifier = Modifier.padding(vertical = 14.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (correct) ext.good else ext.bad),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (correct) Icons.Filled.Check else Icons.Filled.Close,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = question.topic,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = question.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (correct) {
                                    Text(
                                        text = question.correct,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.good
                                    )
                                } else {
                                    Text(
                                        text = if (submitted) {
                                            stringResource(
                                                R.string.result_your_answer_format,
                                                question.choices.getOrNull(item.pick ?: -1).orEmpty()
                                            )
                                        } else {
                                            stringResource(R.string.result_skipped)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.bad
                                    )
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                                append(stringResource(R.string.quiz_wrong_prefix))
                                            }
                                            append(question.correct)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                AiExplanationSection(
                                    state = uiState.explanations[explainKey] ?: ExplanationUiState.Idle,
                                    onRequestExplanation = {
                                        viewModel.requestExplanation(question, selectedForAi)
                                    },
                                    testTagPrefix = "result_${question.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetricPill(
    value: String,
    label: String,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = tint
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.85f)
            )
        }
    }
}
