package com.example.quiz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.components.ResultHeroBackground
import com.example.quiz.ui.components.ResultSummaryCard
import com.example.quiz.ui.model.PracticeResultUiState
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect

/**
 * 练习结果页：渐变头图 + 白色统计卡片 + 累计答题。
 * 纯展示 Screen，不进行正确率/错误率计算，不写入数据。
 */
@Composable
fun PracticeResultScreen(
    state: PracticeResultUiState,
    onBackClick: () -> Unit,
    onSyncClick: () -> Unit,
    onReviewWrongClick: () -> Unit,
    onReturnToLibraryClick: () -> Unit,
    modifier: Modifier = Modifier,
    showSyncButton: Boolean = true,
) {
    val colors = QuizTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val expanded = maxWidth >= 600.dp
        val horizontalPadding = if (expanded) {
            QuizDimens.ScreenPaddingWide
        } else {
            QuizDimens.ScreenPadding
        }
        val heroHeight = if (expanded) {
            QuizDimens.ResultHeroHeightWide
        } else {
            QuizDimens.ResultHeroHeight
        }

        SystemBarsEffect(
            useDarkStatusBarIcons = false,
            useDarkNavigationBarIcons = !colors.isDark,
        )

        ResultHeroBackground(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            ResultTopBar(
                onBackClick = onBackClick,
                onSyncClick = onSyncClick,
                compact = expanded,
                showSyncButton = showSyncButton,
            )

            Spacer(modifier = Modifier.height(QuizDimens.Space8))
            ResultSummaryCard(
                state = state,
                onReviewWrongClick = onReviewWrongClick,
                onReturnToLibraryClick = onReturnToLibraryClick,
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            CumulativeSummaryRow(
                state = state,
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space24))
        }
    }
}

@Composable
private fun ResultTopBar(
    onBackClick: () -> Unit,
    onSyncClick: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
    showSyncButton: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(
                    if (compact) QuizDimens.TopBarHeightCompact else QuizDimens.TopBarHeight
                )
                .padding(horizontal = QuizDimens.Space4),
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(QuizDimens.TouchTarget),
            ) {
                Icon(
                    imageVector = QuizIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }

            Text(
                text = stringResource(R.string.practice_result_title),
                style = QuizTextStyles.resultTitle,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )

            if (showSyncButton) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .height(QuizDimens.TouchTarget)
                        .clickable(role = Role.Button, onClick = onSyncClick)
                        .padding(horizontal = QuizDimens.Space12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = QuizIcons.Sync,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(QuizDimens.Space4))
                    Text(
                        text = stringResource(R.string.sync_data),
                        style = QuizTextStyles.topBarAction,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun CumulativeSummaryRow(
    state: PracticeResultUiState,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val practicedLabel = stringResource(R.string.practiced_label)
    val errorRateLabel = stringResource(R.string.error_rate_label)
    val fraction = stringResource(
        R.string.progress_fraction, state.practicedCount, state.totalBankCount
    )
    val errorRate = stringResource(R.string.percentage, state.errorRatePercent)
    val summary = buildAnnotatedString {
        append(practicedLabel)
        append(" ")
        withStyle(SpanStyle(color = colors.primary)) { append(fraction) }
        append("，")
        append(errorRateLabel)
        append(" ")
        withStyle(SpanStyle(color = colors.primary)) { append(errorRate) }
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.cumulative_practice),
            style = QuizTextStyles.resultTitle,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(QuizDimens.Space12))
        Text(
            text = summary,
            style = QuizTextStyles.resultBody,
            color = colors.textSecondary,
        )
    }
}
