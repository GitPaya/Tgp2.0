package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ReviewQueueKind
import com.example.ui.components.TgpPanel
import com.example.ui.theme.IosExpandVertically
import com.example.ui.theme.IosShrinkVertically
import com.example.ui.theme.IosSpringSnappy
import com.example.ui.theme.LocalTgpColors
import com.example.ui.theme.iosPressable
import com.example.viewmodel.TgpUiState
import com.example.viewmodel.TgpViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReviewScreen(
    uiState: TgpUiState,
    viewModel: TgpViewModel,
    isExpanded: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    val dueIds = remember(uiState.persisted.stats, uiState.bank) { uiState.queue(ReviewQueueKind.DUE) }
    val mistakeIds = remember(uiState.persisted.stats, uiState.bank) { uiState.queue(ReviewQueueKind.MISTAKES) }
    val savedIds = remember(uiState.persisted.marks) { uiState.queue(ReviewQueueKind.SAVED) }
    val nextDue = remember(uiState.persisted.stats) { uiState.nextDueTimestamp() }

    val formattedDate = remember(nextDue) {
        nextDue?.let {
            DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("ru-RU")).format(Date(it))
        }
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
                bottom = if (isExpanded) 32.dp else 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "review_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.review_title),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = ext.soft
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = ext.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (formattedDate != null) {
                                    stringResource(R.string.review_next_due_format, formattedDate)
                                } else {
                                    stringResource(R.string.review_default_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (isExpanded) {
                item(key = "review_cards_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        ReviewQueueCard(
                            icon = Icons.Filled.Replay,
                            tint = ext.accent,
                            tintBg = ext.accentBg,
                            title = stringResource(R.string.review_card_due_title),
                            count = dueIds.size,
                            description = stringResource(R.string.review_card_due_desc),
                            buttonTag = "review_start_due",
                            onStart = { viewModel.startQueue(ReviewQueueKind.DUE) },
                            modifier = Modifier.weight(1f)
                        )
                        ReviewQueueCard(
                            icon = Icons.Filled.ErrorOutline,
                            tint = ext.bad,
                            tintBg = ext.badBg,
                            title = stringResource(R.string.review_card_mistakes_title),
                            count = mistakeIds.size,
                            description = stringResource(R.string.review_card_mistakes_desc),
                            buttonTag = "review_start_mistakes",
                            onStart = { viewModel.startQueue(ReviewQueueKind.MISTAKES) },
                            modifier = Modifier.weight(1f)
                        )
                        SavedBookmarksCard(
                            savedIds = savedIds,
                            uiState = uiState,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item(key = "review_due") {
                    ReviewQueueCard(
                        icon = Icons.Filled.Replay,
                        tint = ext.accent,
                        tintBg = ext.accentBg,
                        title = stringResource(R.string.review_card_due_title),
                        count = dueIds.size,
                        description = stringResource(R.string.review_card_due_desc),
                        buttonTag = "review_start_due",
                        onStart = { viewModel.startQueue(ReviewQueueKind.DUE) }
                    )
                }
                item(key = "review_mistakes") {
                    ReviewQueueCard(
                        icon = Icons.Filled.ErrorOutline,
                        tint = ext.bad,
                        tintBg = ext.badBg,
                        title = stringResource(R.string.review_card_mistakes_title),
                        count = mistakeIds.size,
                        description = stringResource(R.string.review_card_mistakes_desc),
                        buttonTag = "review_start_mistakes",
                        onStart = { viewModel.startQueue(ReviewQueueKind.MISTAKES) }
                    )
                }
                item(key = "review_saved") {
                    SavedBookmarksCard(
                        savedIds = savedIds,
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewQueueCard(
    icon: ImageVector,
    tint: Color,
    tintBg: Color,
    title: String,
    count: Int,
    description: String,
    buttonTag: String,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    TgpPanel(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.displaySmall,
                color = if (count > 0) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onStart,
            enabled = count > 0,
            shape = RoundedCornerShape(100.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag(buttonTag)
        ) {
            Text(
                text = stringResource(R.string.action_repeat),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SavedBookmarksCard(
    savedIds: List<String>,
    uiState: TgpUiState,
    viewModel: TgpViewModel,
    modifier: Modifier = Modifier
) {
    val ext = LocalTgpColors.current
    var showList by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (showList) 180f else 0f,
        animationSpec = IosSpringSnappy,
        label = "bookmarks_chevron"
    )

    TgpPanel(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(ext.warnBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Bookmark,
                    contentDescription = null,
                    tint = ext.warn,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = savedIds.size.toString(),
                style = MaterialTheme.typography.displaySmall,
                color = if (savedIds.isNotEmpty()) ext.warn else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.review_card_saved_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.review_card_saved_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { viewModel.startQueue(ReviewQueueKind.SAVED) },
            enabled = savedIds.isNotEmpty(),
            shape = RoundedCornerShape(100.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("review_start_saved")
        ) {
            Text(
                text = stringResource(R.string.action_repeat),
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (savedIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .iosPressable(
                        pressedScale = 0.985f,
                        enableHaptic = true,
                        onClick = { showList = !showList }
                    )
                    .padding(vertical = 8.dp)
                    .testTag("review_toggle_bookmarks"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.review_show_bookmarks),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = showList,
                enter = IosExpandVertically,
                exit = IosShrinkVertically
            ) {
                Column {
                    savedIds.forEach { id ->
                        val q = uiState.bank.questionMap[id] ?: return@forEach
                        HorizontalDivider(
                            thickness = 0.7.dp,
                            color = ext.hairline,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                        Text(
                            text = q.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { viewModel.toggleBookmark(id) },
                            modifier = Modifier.testTag("remove_bookmark_$id")
                        ) {
                            Text(
                                text = stringResource(R.string.review_remove_bookmark),
                                color = ext.bad
                            )
                        }
                    }
                }
            }
        }
    }
}
