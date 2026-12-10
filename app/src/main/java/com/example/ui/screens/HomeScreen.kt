package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.QuizSettings
import com.example.data.ReviewQueueKind
import com.example.ui.components.IosAnimatedCheckbox
import com.example.ui.components.IosSegmentedControl
import com.example.ui.components.TgpPanel
import com.example.ui.theme.IosEasing
import com.example.ui.theme.IosExpandVertically
import com.example.ui.theme.IosShrinkVertically
import com.example.ui.theme.LocalTgpColors
import com.example.ui.theme.iosPressable
import com.example.viewmodel.TgpUiState
import com.example.viewmodel.TgpViewModel

@Composable
fun HomeScreen(
    uiState: TgpUiState,
    viewModel: TgpViewModel,
    isExpanded: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val availableCount = remember(uiState.persisted.settings.topics, uiState.bank) {
        uiState.availableQuestionIds().size
    }
    val dueCount = remember(uiState.persisted.stats, uiState.bank) {
        uiState.queue(ReviewQueueKind.DUE).size
    }
    val seenCount = uiState.persisted.stats.size
    val totalAttempts = remember(uiState.persisted.stats) {
        uiState.persisted.stats.values.sumOf { it.attempts }
    }
    val totalHits = remember(uiState.persisted.stats) {
        uiState.persisted.stats.values.sumOf { it.hits }
    }
    val accuracyLabel = if (totalAttempts > 0) "${Math.round(100f * totalHits / totalAttempts)}%" else "—"
    val savedSession = uiState.persisted.session

    val plannedCount = remember(uiState.persisted.settings, availableCount) {
        val s = uiState.persisted.settings
        val requested = when (s.count) {
            "all" -> availableCount
            "custom" -> s.custom.coerceAtLeast(1)
            else -> s.count.toIntOrNull() ?: 10
        }
        requested.coerceAtMost(availableCount)
    }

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
                bottom = if (isExpanded) 32.dp else 164.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hero") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(0.8.dp, ext.border),
                    color = ext.heroStart,
                    shadowElevation = if (ext.isDark || ext.isGlass) 0.dp else 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(Brush.linearGradient(listOf(ext.heroStart, ext.heroEnd)))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.hero_eyebrow).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ext.accent
                            )
                            Text(
                                text = stringResource(R.string.hero_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.hero_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroStatChip(
                                value = uiState.bank.questionIds.size.toString(),
                                label = stringResource(R.string.hero_questions_label),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatChip(
                                value = seenCount.toString(),
                                label = stringResource(R.string.hero_mastered_label),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatChip(
                                value = accuracyLabel,
                                label = stringResource(R.string.hero_accuracy_label),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (savedSession != null) {
                item(key = "resume_banner") {
                    IosQuickActionBanner(
                        icon = Icons.Filled.Schedule,
                        tint = ext.accent,
                        tintBg = ext.accentBg,
                        title = stringResource(R.string.resume_title),
                        subtitle = stringResource(
                            R.string.resume_progress_format,
                            savedSession.index + 1,
                            savedSession.entries.size
                        ),
                        actionLabel = stringResource(R.string.action_continue),
                        actionTag = "continue_session_button",
                        onAction = { viewModel.continueSavedSession() }
                    )
                }
            }

            if (dueCount > 0) {
                item(key = "due_banner") {
                    IosQuickActionBanner(
                        icon = Icons.Filled.Replay,
                        tint = ext.warn,
                        tintBg = ext.warnBg,
                        title = stringResource(R.string.due_banner_title),
                        subtitle = stringResource(R.string.due_banner_subtitle_format, dueCount),
                        actionLabel = stringResource(R.string.action_repeat),
                        actionTag = "start_due_banner_button",
                        onAction = { viewModel.startQueue(ReviewQueueKind.DUE) }
                    )
                }
            }

            if (isExpanded) {
                item(key = "expanded_grid") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        TopicsPanel(
                            uiState = uiState,
                            availableCount = availableCount,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1.45f)
                        )
                        SetupPanel(
                            uiState = uiState,
                            availableCount = availableCount,
                            plannedCount = plannedCount,
                            viewModel = viewModel,
                            showStartButton = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item(key = "setup_panel") {
                    SetupPanel(
                        uiState = uiState,
                        availableCount = availableCount,
                        plannedCount = plannedCount,
                        viewModel = viewModel,
                        showStartButton = false
                    )
                }
                item(key = "topics_panel") {
                    TopicsPanel(
                        uiState = uiState,
                        availableCount = availableCount,
                        viewModel = viewModel
                    )
                }
            }
        }

        // Sleek floating pill CTA docked cleanly above the floating tab bar
        if (!isExpanded) {
            AnimatedVisibility(
                visible = availableCount > 0,
                enter = slideInVertically(
                    animationSpec = tween(260, easing = IosEasing),
                    initialOffsetY = { it / 2 }
                ) + fadeIn(tween(200)),
                exit = slideOutVertically(
                    animationSpec = tween(200, easing = IosEasing),
                    targetOffsetY = { it / 2 }
                ) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = if (ext.isDark) 8.dp else 10.dp,
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .iosPressable(
                            enabled = availableCount > 0,
                            pressedScale = 0.96f,
                            enableHaptic = true,
                            onClick = { viewModel.startFromSetup() }
                        )
                        .testTag("start_test_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (plannedCount > 0) {
                                stringResource(R.string.action_start_test_count_format, plannedCount)
                            } else {
                                stringResource(R.string.action_start_test)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.soft,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IosQuickActionBanner(
    icon: ImageVector,
    tint: Color,
    tintBg: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    actionTag: String,
    onAction: () -> Unit
) {
    val ext = LocalTgpColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ext.panel,
        border = BorderStroke(0.8.dp, ext.border),
        shadowElevation = if (ext.isDark || ext.isGlass) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .iosPressable(
                pressedScale = 0.975f,
                enableHaptic = true,
                onClick = onAction
            )
            .testTag(actionTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = tintBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tint
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupPanel(
    uiState: TgpUiState,
    availableCount: Int,
    plannedCount: Int,
    viewModel: TgpViewModel,
    showStartButton: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val settings = uiState.persisted.settings

    TgpPanel(modifier = modifier) {
        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(14.dp))

        IosSegmentedControl(
            options = listOf(
                stringResource(R.string.mode_study),
                stringResource(R.string.mode_exam)
            ),
            selectedIndex = if (settings.mode == QuizSettings.MODE_EXAM) 1 else 0,
            onSelect = { index ->
                viewModel.setMode(
                    if (index == 1) QuizSettings.MODE_EXAM else QuizSettings.MODE_STUDY
                )
            },
            testTags = listOf("mode_study_segment", "mode_exam_segment")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (settings.mode == QuizSettings.MODE_EXAM) R.string.mode_exam_help
                else R.string.mode_study_help
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.setup_count_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Sleek horizontal pill selector (replaces old-school dropdown)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("question_count_dropdown"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuizSettings.COUNT_OPTIONS.forEach { option ->
                val selected = settings.count == option
                val label = when (option) {
                    "all" -> stringResource(R.string.count_all_short)
                    "custom" -> stringResource(R.string.count_custom_short)
                    else -> option
                }
                val bgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else ext.soft,
                    animationSpec = tween(180),
                    label = "count_chip_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(180),
                    label = "count_chip_fg"
                )
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = bgColor,
                    border = if (selected) null else BorderStroke(0.8.dp, ext.border),
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .iosPressable(
                            pressedScale = 0.93f,
                            enableHaptic = true,
                            onClick = { viewModel.setCountOption(option) }
                        )
                        .testTag("count_chip_$option")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fgColor
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = settings.count == "custom",
            enter = IosExpandVertically,
            exit = IosShrinkVertically
        ) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                var customText by remember(settings.custom) { mutableStateOf(settings.custom.toString()) }
                OutlinedTextField(
                    value = customText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() }
                        customText = filtered
                        filtered.toIntOrNull()?.let { viewModel.setCustomCount(it) }
                    },
                    label = { Text(text = stringResource(R.string.setup_custom_count_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_count_input")
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(thickness = 0.7.dp, color = ext.hairline)

        SettingSwitchRow(
            label = stringResource(R.string.setup_shuffle_questions),
            checked = settings.shuffle,
            onCheckedChange = { viewModel.setShuffleQuestions(it) },
            testTag = "shuffle_questions_switch"
        )
        HorizontalDivider(thickness = 0.7.dp, color = ext.hairline)
        SettingSwitchRow(
            label = stringResource(R.string.setup_shuffle_choices),
            checked = settings.shuffleChoices,
            onCheckedChange = { viewModel.setShuffleChoices(it) },
            testTag = "shuffle_choices_switch"
        )

        if (showStartButton) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { viewModel.startFromSetup() },
                enabled = availableCount > 0,
                shape = RoundedCornerShape(100.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_test_desktop_button")
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (plannedCount > 0) {
                        stringResource(R.string.action_start_test_count_format, plannedCount)
                    } else {
                        stringResource(R.string.action_start_test)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun TopicsPanel(
    uiState: TgpUiState,
    availableCount: Int,
    viewModel: TgpViewModel,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val visibleTopics = remember(uiState.topicSearch, uiState.bank) {
        uiState.visibleTopics()
    }
    val selectedSet = uiState.persisted.settings.topics.toSet()

    TgpPanel(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.topics_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(
                        R.string.topics_selected_count_format,
                        selectedSet.size,
                        uiState.bank.topics.size
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = ext.accentBg
            ) {
                Text(
                    text = stringResource(R.string.topic_question_count_format, availableCount),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ext.accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // iOS-style pill search bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ext.soft,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (uiState.topicSearch.isEmpty()) {
                        Text(
                            text = stringResource(R.string.topics_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = uiState.topicSearch,
                        onValueChange = { viewModel.setTopicSearch(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(ext.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("topic_search_input")
                    )
                }
                if (uiState.topicSearch.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(ext.border)
                            .clickable { viewModel.setTopicSearch("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopicQuickPill(
                label = stringResource(R.string.topics_select_all),
                testTag = "select_all_topics_button",
                onClick = { viewModel.selectAllTopics(true) }
            )
            TopicQuickPill(
                label = stringResource(R.string.topics_select_none),
                testTag = "select_none_topics_button",
                onClick = { viewModel.selectAllTopics(false) }
            )
        }

        if (visibleTopics.isEmpty()) {
            Text(
                text = stringResource(R.string.topics_empty_search),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 14.dp)
            )
        } else {
            visibleTopics.forEachIndexed { idx, topic ->
                val checked = topic.index in selectedSet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .iosPressable(
                            pressedScale = 0.985f,
                            enableHaptic = true,
                            onClick = { viewModel.toggleTopic(topic.index) }
                        )
                        .padding(vertical = 12.dp, horizontal = 4.dp)
                        .testTag("topic_row_${topic.index}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IosAnimatedCheckbox(checked = checked)
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = topic.questionIds.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (idx < visibleTopics.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = ext.hairline,
                        modifier = Modifier.padding(start = 39.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicQuickPill(
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalTgpColors.current
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = ext.soft,
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(100.dp))
            .iosPressable(
                pressedScale = 0.94f,
                enableHaptic = true,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val ext = LocalTgpColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ext.good,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = ext.border,
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
