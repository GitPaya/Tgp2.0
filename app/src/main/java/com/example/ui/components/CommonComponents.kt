package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiExplanation
import com.example.data.ExplanationUiState
import com.example.data.MaterialExcerpt
import com.example.ui.theme.IosExpandVertically
import com.example.ui.theme.IosShrinkVertically
import com.example.ui.theme.IosSpringBouncy
import com.example.ui.theme.IosSpringSnappy
import com.example.ui.theme.LocalTgpColors
import com.example.ui.theme.iosPressable
import com.example.viewmodel.PendingConfirmDialog

@Composable
fun TgpPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalTgpColors.current.panel,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalTgpColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(0.8.dp, ext.border),
        shadowElevation = if (ext.isDark || ext.isGlass) 0.dp else 1.5.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * True iOS UISegmentedControl with a spring-gliding elevated pill indicator.
 */
@Composable
fun IosSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTags: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ext.soft)
            .border(0.8.dp, ext.hairline, RoundedCornerShape(14.dp))
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = 460f
            ),
            label = "segment_indicator_offset"
        )

        Surface(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight(),
            shape = RoundedCornerShape(11.dp),
            color = ext.panel,
            shadowElevation = if (ext.isDark) 0.dp else 2.dp,
            border = BorderStroke(0.6.dp, ext.border)
        ) {}

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val selected = index == safeIndex
                val textColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(180),
                    label = "segment_label_color"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .iosPressable(
                            pressedScale = 0.96f,
                            enableHaptic = true,
                            onClick = { onSelect(index) }
                        )
                        .let { base ->
                            val tag = testTags.getOrNull(index)
                            if (tag != null) base.testTag(tag) else base
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Crisp circular iOS-style check circle with spring bounce.
 */
@Composable
fun IosAnimatedCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val fill by animateColorAsState(
        targetValue = if (checked) ext.accent else Color.Transparent,
        animationSpec = tween(160),
        label = "ios_checkbox_fill"
    )
    val border by animateColorAsState(
        targetValue = if (checked) ext.accent else ext.border,
        animationSpec = tween(160),
        label = "ios_checkbox_border"
    )
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.94f,
        animationSpec = IosSpringBouncy,
        label = "ios_checkbox_scale"
    )

    Box(
        modifier = modifier
            .size(23.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(fill)
            .border(1.5.dp, border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = scaleIn(animationSpec = IosSpringBouncy) + fadeIn(tween(120)),
            exit = scaleOut(animationSpec = tween(100)) + fadeOut(tween(100))
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Smooth animated circular progress ring for ResultScreen and ProgressScreen.
 */
@Composable
fun IosScoreRing(
    progress: Float,
    centerTitle: String,
    centerSubtitle: String? = null,
    accentColor: Color = LocalTgpColors.current.accent,
    size: Dp = 112.dp,
    strokeWidth: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(progress) {
        played = true
    }
    val animatedSweep by animateFloatAsState(
        targetValue = if (played) progress.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 120f
        ),
        label = "score_ring_sweep"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = ext.soft,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedSweep > 0.001f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            accentColor.copy(alpha = 0.82f),
                            accentColor,
                            accentColor
                        )
                    ),
                    startAngle = -90f,
                    sweepAngle = animatedSweep * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (centerSubtitle != null) {
                Text(
                    text = centerSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiExplanationSection(
    state: ExplanationUiState,
    onRequestExplanation: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val isExpanded = state is ExplanationUiState.Success && state.expanded
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = IosSpringSnappy,
        label = "ai_chevron_rotation"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = if (isExpanded) ext.accentBg else ext.soft,
            border = BorderStroke(
                width = 0.8.dp,
                color = if (isExpanded) ext.accent.copy(alpha = 0.35f) else ext.border
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(100.dp))
                .iosPressable(
                    enabled = state !is ExplanationUiState.Loading,
                    pressedScale = 0.96f,
                    enableHaptic = true,
                    onClick = onRequestExplanation
                )
                .testTag("${testTagPrefix}_ai_explain_button")
        ) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = ext.accent,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = stringResource(R.string.ai_explain_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (state is ExplanationUiState.Success) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state is ExplanationUiState.Loading ||
                state is ExplanationUiState.Error ||
                isExpanded,
            enter = IosExpandVertically,
            exit = IosShrinkVertically
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(18.dp),
                color = ext.soft,
                border = BorderStroke(0.8.dp, ext.border)
            ) {
                AnimatedContent(
                    targetState = state,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "ai_card_content"
                ) { current ->
                    when (current) {
                        ExplanationUiState.Idle -> Unit
                        ExplanationUiState.Loading -> AiThinkingIndicator()
                        is ExplanationUiState.Error -> {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = current.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.bad
                                )
                                TextButton(
                                    onClick = onRequestExplanation,
                                    modifier = Modifier.testTag("${testTagPrefix}_ai_retry_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_repeat),
                                        color = ext.accent
                                    )
                                }
                            }
                        }

                        is ExplanationUiState.Success -> {
                            AiExplanationBody(answer = current.data)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiThinkingIndicator() {
    val ext = LocalTgpColors.current
    val pulse = rememberInfiniteTransition(label = "ai_pulse")
    val orbScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_orb_scale"
    )
    val orbAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_orb_alpha"
    )

    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .graphicsLayer {
                    scaleX = orbScale
                    scaleY = orbScale
                    alpha = orbAlpha
                }
                .clip(CircleShape)
                .background(ext.accent)
        )
        Text(
            text = stringResource(R.string.ai_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiExplanationBody(answer: AiExplanation) {
    val ext = LocalTgpColors.current
    var showExcerpts by rememberSaveable(answer.explanation) { mutableStateOf(false) }
    val excerptsChevron by animateFloatAsState(
        targetValue = if (showExcerpts) 180f else 0f,
        animationSpec = IosSpringSnappy,
        label = "excerpts_chevron"
    )

    val allRefs = LinkedHashMap<String, MaterialExcerpt>()
    answer.explanationSources.forEach { allRefs[it.id] = it }
    answer.exampleSource?.let { allRefs[it.id] = it }

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = ext.accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = stringResource(R.string.ai_heading_explanation),
                style = MaterialTheme.typography.labelLarge,
                color = ext.accent
            )
        }
        Text(
            text = answer.explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (answer.explanationSources.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                answer.explanationSources.forEach { src ->
                    SourceCitationPill(label = "${src.title} · ${src.label}")
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(ext.hairline)
        )

        Text(
            text = stringResource(
                if (answer.exampleSource != null) R.string.ai_heading_example_source
                else R.string.ai_heading_example_custom
            ),
            style = MaterialTheme.typography.labelLarge,
            color = ext.accent
        )
        Text(
            text = answer.example,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        answer.exampleSource?.let { source ->
            SourceCitationPill(label = "${source.title} · ${source.label}")
        }

        if (allRefs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showExcerpts = !showExcerpts }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = ext.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.ai_excerpts_summary),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.accent,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = ext.accent,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(excerptsChevron)
                )
            }

            AnimatedVisibility(
                visible = showExcerpts,
                enter = IosExpandVertically,
                exit = IosShrinkVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    allRefs.values.forEach { source ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.panel,
                            border = BorderStroke(0.8.dp, ext.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${source.title} · ${source.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.accent
                                )
                                Text(
                                    text = source.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Text(
                text = stringResource(R.string.ai_no_sources),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SourceCitationPill(label: String) {
    val ext = LocalTgpColors.current
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = ext.panel,
        border = BorderStroke(0.6.dp, ext.border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ConfirmActionDialog(
    dialog: PendingConfirmDialog,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalTgpColors.current
    val title: String
    val message: String
    val confirmLabel: String
    when (dialog) {
        is PendingConfirmDialog.ReplaceSession -> {
            title = stringResource(R.string.dialog_new_test_title)
            message = stringResource(R.string.dialog_new_test_message)
            confirmLabel = stringResource(R.string.dialog_new_test_confirm)
        }

        is PendingConfirmDialog.FinishWithUnanswered -> {
            title = stringResource(R.string.dialog_finish_title)
            message = stringResource(R.string.dialog_finish_message_format, dialog.unansweredCount)
            confirmLabel = stringResource(R.string.dialog_finish_confirm)
        }

        is PendingConfirmDialog.ImportProgress -> {
            title = stringResource(R.string.dialog_import_title)
            message = stringResource(R.string.dialog_import_message)
            confirmLabel = stringResource(R.string.dialog_import_confirm)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = ext.panel,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("confirm_dialog_cancel")
            ) {
                Text(
                    text = stringResource(R.string.dialog_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(100.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("confirm_dialog_ok")
            ) {
                Text(text = confirmLabel)
            }
        }
    )
}
