package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.QuizBottomBarLayout
import com.example.quiz.ui.model.QuizBottomBarUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 刷题页底部/答题卡顶部共用的统计操作栏。
 *
 * DISTRIBUTED：竖屏；COMPACT：宽屏；SHEET：答题卡弹层顶部。
 * 左侧为收藏按钮（v3.5 恢复），中间 ✔/× 统计组与右侧进度组共用
 * [onAnswerSheetClick]，传 null 时只展示（答题卡顶部即如此）。
 * SHEET 不处理导航栏 inset，也不显示收藏按钮。
 */
@Composable
fun QuizBottomBar(
    state: QuizBottomBarUi,
    layout: QuizBottomBarLayout,
    onAnswerSheetClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showTopDivider: Boolean = layout == QuizBottomBarLayout.DISTRIBUTED,
    onFavoriteClick: (() -> Unit)? = null,
) {
    val colors = QuizTheme.colors
    when (layout) {
        QuizBottomBarLayout.DISTRIBUTED -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .navigationBarsPadding(),
            ) {
                if (showTopDivider) {
                    HorizontalDivider(
                        thickness = QuizDimens.DividerThickness,
                        color = colors.divider,
                    )
                }
                DistributedBarContent(
                    state = state,
                    onAnswerSheetClick = onAnswerSheetClick,
                    onFavoriteClick = onFavoriteClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(QuizDimens.BottomBarHeight)
                        .padding(horizontal = QuizDimens.ScreenPadding),
                )
            }
        }

        QuizBottomBarLayout.COMPACT -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .navigationBarsPadding(),
            ) {
                if (showTopDivider) {
                    HorizontalDivider(
                        thickness = QuizDimens.DividerThickness,
                        color = colors.divider,
                    )
                }
                CompactBarContent(
                    state = state,
                    onAnswerSheetClick = onAnswerSheetClick,
                    onFavoriteClick = onFavoriteClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(QuizDimens.CompactBottomBarHeight)
                        .padding(horizontal = QuizDimens.ScreenPadding),
                )
            }
        }

        QuizBottomBarLayout.SHEET -> {
            DistributedBarContent(
                state = state,
                onAnswerSheetClick = null,
                modifier = modifier
                    .fillMaxWidth()
                    .height(QuizDimens.BottomBarHeight)
                    .padding(horizontal = QuizDimens.ScreenPadding),
            )
        }
    }
}

@Composable
private fun DistributedBarContent(
    state: QuizBottomBarUi,
    onAnswerSheetClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onFavoriteClick: (() -> Unit)? = null,
) {
    Box(modifier = modifier) {
        if (onFavoriteClick != null) {
            FavoriteItem(
                isFavorite = state.isFavorite,
                onClick = onFavoriteClick,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        CountsGroup(
            correctCount = state.correctCount,
            wrongCount = state.wrongCount,
            onClick = onAnswerSheetClick,
            modifier = Modifier.align(Alignment.Center),
        )
        ProgressItem(
            currentNumber = state.currentNumber,
            totalQuestions = state.totalQuestions,
            onClick = onAnswerSheetClick,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun FavoriteItem(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val tint = if (isFavorite) colors.primary else colors.textSecondary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = QuizDimens.Space4, vertical = QuizDimens.Space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (isFavorite) QuizIcons.StarFilled else QuizIcons.StarOutline,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(QuizDimens.Space4))
        Text(
            text = stringResource(
                if (isFavorite) R.string.favorite_selected else R.string.favorite
            ),
            style = QuizTextStyles.bottomLabel,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun CountsGroup(
    correctCount: Int,
    wrongCount: Int,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val countsDescription = stringResource(R.string.cd_answer_stats, correctCount, wrongCount)
    Row(
        modifier = modifier
            .answerSheetClickable(description = countsDescription, onClick = onClick)
            .padding(horizontal = QuizDimens.Space4, vertical = QuizDimens.Space8),
        horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space20),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CountItem(
            icon = QuizIcons.Check,
            count = correctCount,
            tint = colors.correct,
        )
        CountItem(
            icon = QuizIcons.Close,
            count = wrongCount,
            tint = colors.wrong,
        )
    }
}

@Composable
private fun CountItem(
    icon: ImageVector,
    count: Int,
    tint: Color,
) {
    val colors = QuizTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusBadge(icon = icon, tint = tint)
        Spacer(modifier = Modifier.width(QuizDimens.Space4))
        Text(
            text = count.toString(),
            style = QuizTextStyles.bottomLabel,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatusBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(QuizDimens.CountBadgeSize)
            .background(tint, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
private fun ProgressItem(
    currentNumber: Int,
    totalQuestions: Int,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val progressText = stringResource(R.string.progress_fraction, currentNumber, totalQuestions)
    val progressDescription = stringResource(R.string.cd_progress, currentNumber, totalQuestions)
    Row(
        modifier = modifier
            .answerSheetClickable(description = progressDescription, onClick = onClick)
            .padding(horizontal = QuizDimens.Space4, vertical = QuizDimens.Space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = QuizIcons.Grid,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(QuizDimens.Space4))
        Text(
            text = progressText,
            style = QuizTextStyles.topBarAction,
            color = colors.textSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CompactBarContent(
    state: QuizBottomBarUi,
    onAnswerSheetClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onFavoriteClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onFavoriteClick != null) {
            FavoriteItem(isFavorite = state.isFavorite, onClick = onFavoriteClick)
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactCountsGroup(
                correctCount = state.correctCount,
                wrongCount = state.wrongCount,
                onClick = onAnswerSheetClick,
            )
            CompactProgressItem(
                currentNumber = state.currentNumber,
                totalQuestions = state.totalQuestions,
                onClick = onAnswerSheetClick,
            )
        }
    }
}

@Composable
private fun CompactCountsGroup(
    correctCount: Int,
    wrongCount: Int,
    onClick: (() -> Unit)?,
) {
    val colors = QuizTheme.colors
    val countsDescription = stringResource(R.string.cd_answer_stats, correctCount, wrongCount)
    Row(
        modifier = Modifier
            .answerSheetClickable(description = countsDescription, onClick = onClick)
            .padding(horizontal = QuizDimens.Space4),
        horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space24),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompactCountColumn(
            icon = QuizIcons.Check,
            count = correctCount,
            tint = colors.correct,
        )
        CompactCountColumn(
            icon = QuizIcons.Close,
            count = wrongCount,
            tint = colors.wrong,
        )
    }
}

@Composable
private fun CompactCountColumn(
    icon: ImageVector,
    count: Int,
    tint: Color,
) {
    val colors = QuizTheme.colors
    Column(
        modifier = Modifier.padding(vertical = QuizDimens.Space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StatusBadge(icon = icon, tint = tint)
        Spacer(modifier = Modifier.height(QuizDimens.Space2))
        Text(
            text = count.toString(),
            style = QuizTextStyles.bottomLabel,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactProgressItem(
    currentNumber: Int,
    totalQuestions: Int,
    onClick: (() -> Unit)?,
) {
    val colors = QuizTheme.colors
    val progressText = stringResource(
        R.string.progress_fraction, currentNumber, totalQuestions
    )
    val progressDescription = stringResource(
        R.string.cd_progress, currentNumber, totalQuestions
    )
    Column(
        modifier = Modifier
            .answerSheetClickable(description = progressDescription, onClick = onClick)
            .padding(horizontal = QuizDimens.Space4, vertical = QuizDimens.Space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = QuizIcons.Grid,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.height(QuizDimens.Space2))
        Text(
            text = progressText,
            style = QuizTextStyles.bottomLabel,
            color = colors.textSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 给统计/进度组统一加“打开答题卡”的点击语义。
 * onClick 为 null 时只保留读数语义，用于答题卡顶部。
 */
@Composable
private fun Modifier.answerSheetClickable(
    description: String,
    onClick: (() -> Unit)?,
): Modifier {
    val openAnswerSheetLabel = stringResource(R.string.cd_open_answer_sheet)
    val semanticModifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = description
    }
    return if (onClick != null) {
        this
            .clip(RoundedCornerShape(50))
            .clickable(
                onClickLabel = openAnswerSheetLabel,
                role = Role.Button,
                onClick = onClick,
            )
            .then(semanticModifier)
    } else {
        this.then(semanticModifier)
    }
}
