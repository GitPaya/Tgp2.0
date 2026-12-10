package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.components.AiExplanationSection
import com.example.ui.components.TgpPanel
import com.example.ui.theme.IosExpandVertically
import com.example.ui.theme.IosShrinkVertically
import com.example.ui.theme.IosSpringBouncy
import com.example.ui.theme.IosSpringSnappy
import com.example.ui.theme.LocalTgpColors
import com.example.ui.theme.iosPressable
import com.example.ui.theme.iosQuestionTransition
import com.example.viewmodel.AppScreen
import com.example.viewmodel.TgpUiState
import com.example.viewmodel.TgpViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(
    uiState: TgpUiState,
    viewModel: TgpViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.navigateTo(AppScreen.HOME)
    }

    val run = uiState.persisted.session ?: return
    val entry = run.entries.getOrNull(run.index) ?: return
    val question = uiState.bank.questionMap[entry.id] ?: return
    val ext = LocalTgpColors.current

    var previousIndex by remember { mutableIntStateOf(run.index) }
    val movingForward = run.index >= previousIndex
    LaunchedEffect(run.index) {
        previousIndex = run.index
    }

    val completedCount = run.entries.count { viewModel.isAnswered(run.mode, it) }
    val targetProgress = completedCount.toFloat() / run.entries.size.coerceAtLeast(1)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "quiz_progress_bar"
    )

    val isMarked = entry.id in uiState.persisted.marks
    val bookmarkScale by animateFloatAsState(
        targetValue = if (isMarked) 1.08f else 1f,
        animationSpec = IosSpringBouncy,
        label = "bookmark_bounce"
    )
    val mapChevron by animateFloatAsState(
        targetValue = if (uiState.mapOpen) 180f else 0f,
        animationSpec = IosSpringSnappy,
        label = "map_chevron"
    )

    val isExam = run.mode == QuizSettings.MODE_EXAM
    val isLast = run.index == run.entries.lastIndex
    val isPrimaryCheck = !isExam && !entry.checked
    val isCorrect = entry.checked && viewModel.isCorrect(entry, uiState.bank)

    val forwardLabel = when {
        isLast -> stringResource(R.string.quiz_action_finish)
        !isExam && !entry.checked -> stringResource(R.string.quiz_action_skip)
        else -> stringResource(R.string.quiz_action_next)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Distraction-free iOS Focus Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ext.navChrome)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.soft,
                    border = BorderStroke(0.8.dp, ext.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .iosPressable(
                            pressedScale = 0.90f,
                            enableHaptic = true,
                            onClick = { viewModel.navigateTo(AppScreen.HOME) }
                        )
                        .testTag("quiz_back_to_topics")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.quiz_back_to_topics),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = ext.soft,
                    border = BorderStroke(0.8.dp, ext.hairline)
                ) {
                    Text(
                        text = "${run.index + 1} / ${run.entries.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (isMarked) ext.warnBg else ext.soft,
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (isMarked) ext.warn.copy(alpha = 0.4f) else ext.border
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = bookmarkScale
                            scaleY = bookmarkScale
                        }
                        .clip(CircleShape)
                        .iosPressable(
                            pressedScale = 0.88f,
                            enableHaptic = true,
                            onClick = { viewModel.toggleBookmarkCurrent() }
                        )
                        .testTag("quiz_bookmark_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isMarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = stringResource(
                                if (isMarked) R.string.quiz_bookmark_saved else R.string.quiz_bookmark_add
                            ),
                            tint = if (isMarked) ext.warn else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = ext.accent,
                trackColor = ext.hairline,
                strokeCap = StrokeCap.Round
            )
        }

        // Scrollable Question Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "animated_question") {
                    AnimatedContent(
                        targetState = run.index,
                        transitionSpec = { iosQuestionTransition(isForward = movingForward) },
                        label = "quiz_question_slide"
                    ) { targetIdx ->
                        val activeEntry = run.entries.getOrNull(targetIdx) ?: return@AnimatedContent
                        val activeQuestion = uiState.bank.questionMap[activeEntry.id] ?: return@AnimatedContent
                        val activeCorrect = activeEntry.checked && viewModel.isCorrect(activeEntry, uiState.bank)

                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            TgpPanel(contentPadding = 20.dp) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = ext.soft
                                ) {
                                    Text(
                                        text = activeQuestion.topic,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = activeQuestion.text,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    activeEntry.order.forEachIndexed { displayPosition, choiceIndex ->
                                        val choiceText = activeQuestion.choices.getOrNull(choiceIndex).orEmpty()
                                        val selected = choiceIndex == activeEntry.pick
                                        val isChoiceCorrect = activeEntry.checked && choiceText == activeQuestion.correct
                                        val isChoiceWrong = activeEntry.checked && selected && !isChoiceCorrect

                                        QuizChoiceCard(
                                            position = displayPosition,
                                            text = choiceText,
                                            selected = selected,
                                            isChoiceCorrect = isChoiceCorrect,
                                            isChoiceWrong = isChoiceWrong,
                                            enabled = !activeEntry.checked,
                                            onClick = { viewModel.pickOption(choiceIndex) }
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = activeEntry.checked,
                                    enter = IosExpandVertically,
                                    exit = IosShrinkVertically
                                ) {
                                    Column {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (activeCorrect) ext.goodBg else ext.badBg,
                                            border = BorderStroke(
                                                0.8.dp,
                                                (if (activeCorrect) ext.good else ext.bad).copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(if (activeCorrect) ext.good else ext.bad),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (activeCorrect) Icons.Filled.Check else Icons.Filled.Close,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                if (activeCorrect) {
                                                    Text(
                                                        text = stringResource(R.string.quiz_correct_badge),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = ext.good
                                                    )
                                                } else {
                                                    Text(
                                                        text = buildAnnotatedString {
                                                            append(stringResource(R.string.quiz_wrong_prefix))
                                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                                append(activeQuestion.correct)
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = ext.bad
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))
                                        val explainKey = viewModel.explanationKey(activeQuestion.id, activeEntry.pick)
                                        AiExplanationSection(
                                            state = uiState.explanations[explainKey] ?: ExplanationUiState.Idle,
                                            onRequestExplanation = {
                                                viewModel.requestExplanation(activeQuestion, activeEntry.pick)
                                            },
                                            testTagPrefix = "quiz_${activeQuestion.id}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "question_map") {
                    TgpPanel(cornerRadius = 20.dp, contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .iosPressable(
                                    pressedScale = 0.985f,
                                    enableHaptic = true,
                                    onClick = { viewModel.toggleMapOpen() }
                                )
                                .padding(vertical = 2.dp)
                                .testTag("quiz_map_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.quiz_map_summary_format,
                                    completedCount,
                                    run.entries.size
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(mapChevron)
                            )
                        }

                        AnimatedVisibility(
                            visible = uiState.mapOpen,
                            enter = IosExpandVertically,
                            exit = IosShrinkVertically
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                run.entries.forEachIndexed { idx, mapItem ->
                                    val filled = viewModel.isAnswered(run.mode, mapItem)
                                    val isCurrent = idx == run.index
                                    val mapCheckedCorrect = mapItem.checked && viewModel.isCorrect(mapItem, uiState.bank)
                                    val mapCheckedWrong = mapItem.checked && !mapCheckedCorrect

                                    val cellBg = when {
                                        mapCheckedCorrect -> ext.goodBg
                                        mapCheckedWrong -> ext.badBg
                                        filled -> ext.accentBg
                                        else -> ext.soft
                                    }
                                    val cellFg = when {
                                        mapCheckedCorrect -> ext.good
                                        mapCheckedWrong -> ext.bad
                                        filled || isCurrent -> ext.accent
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = cellBg,
                                        border = BorderStroke(
                                            width = if (isCurrent) 1.8.dp else 0.8.dp,
                                            color = if (isCurrent) ext.accent else ext.border
                                        ),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .iosPressable(
                                                pressedScale = 0.90f,
                                                enableHaptic = true,
                                                onClick = { viewModel.goToQuestion(idx) }
                                            )
                                            .testTag("quiz_map_item_$idx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = (idx + 1).toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = cellFg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isLast) {
                    item(key = "finish_early") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(
                                onClick = { viewModel.requestFinishQuiz() },
                                modifier = Modifier.testTag("quiz_finish_early_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.quiz_action_finish_early),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Clean iOS Floating Action Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ext.navChrome)
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 0.6.dp, color = ext.hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.soft,
                    border = BorderStroke(0.8.dp, ext.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .iosPressable(
                            enabled = run.index > 0,
                            pressedScale = 0.90f,
                            enableHaptic = true,
                            onClick = { viewModel.goBack() }
                        )
                        .testTag("quiz_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.quiz_action_back),
                            tint = if (run.index > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (isExam && entry.pick != null) {
                    OutlinedButton(
                        onClick = { viewModel.clearPick() },
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(0.8.dp, ext.border),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quiz_clear_pick_button")
                    ) {
                        Text(
                            text = stringResource(R.string.quiz_action_clear),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (isPrimaryCheck) {
                    OutlinedButton(
                        onClick = { viewModel.goForward() },
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(0.8.dp, ext.border),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quiz_skip_button")
                    ) {
                        Text(
                            text = forwardLabel,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = { viewModel.checkStudyAnswer() },
                        enabled = entry.pick != null,
                        shape = RoundedCornerShape(100.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quiz_check_button")
                    ) {
                        Text(
                            text = stringResource(R.string.quiz_action_check),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Button(
                        onClick = { viewModel.goForward() },
                        shape = RoundedCornerShape(100.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quiz_forward_button")
                    ) {
                        Text(
                            text = forwardLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (!isLast) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizChoiceCard(
    position: Int,
    text: String,
    selected: Boolean,
    isChoiceCorrect: Boolean,
    isChoiceWrong: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalTgpColors.current

    val containerColor by animateColorAsState(
        targetValue = when {
            isChoiceCorrect -> ext.goodBg
            isChoiceWrong -> ext.badBg
            selected -> ext.accentBg
            else -> ext.soft
        },
        animationSpec = tween(180),
        label = "choice_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isChoiceCorrect -> ext.good
            isChoiceWrong -> ext.bad
            selected -> ext.accent
            else -> ext.hairline
        },
        animationSpec = tween(180),
        label = "choice_border"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isChoiceCorrect -> ext.good
            isChoiceWrong -> ext.bad
            selected -> ext.accent
            else -> ext.panel
        },
        animationSpec = tween(180),
        label = "choice_badge_bg"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isChoiceCorrect -> ext.good
            isChoiceWrong -> ext.bad
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(180),
        label = "choice_text"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (selected || isChoiceCorrect || isChoiceWrong) 1.5.dp else 0.8.dp,
            color = borderColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .iosPressable(
                enabled = enabled,
                pressedScale = 0.975f,
                enableHaptic = true,
                onClick = onClick
            )
            .testTag("choice_option_$position")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = when {
                        isChoiceCorrect -> "ok"
                        isChoiceWrong -> "err"
                        else -> "num"
                    },
                    transitionSpec = {
                        (scaleIn(IosSpringBouncy) + fadeIn(tween(120))) togetherWith
                            (scaleOut(tween(90)) + fadeOut(tween(90)))
                    },
                    label = "choice_badge_state"
                ) { badgeState ->
                    when (badgeState) {
                        "ok" -> Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        "err" -> Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        else -> Text(
                            text = (position + 1).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected || isChoiceCorrect) FontWeight.Medium else FontWeight.Normal,
                color = textColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
