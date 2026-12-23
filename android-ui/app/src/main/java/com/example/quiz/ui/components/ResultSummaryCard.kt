package com.example.quiz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.PracticeResultUiState
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 练习结果卡片：正确率、三项指标与两个结果操作。
 */
@Composable
fun ResultSummaryCard(
    state: PracticeResultUiState,
    onReviewWrongClick: () -> Unit,
    onReturnToLibraryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(QuizDimens.ResultCardCorner),
        color = colors.surface,
        shadowElevation = QuizDimens.ResultCardElevation,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = QuizDimens.ResultCardPadding, vertical = QuizDimens.Space20),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.percentage, state.correctRatePercent),
                style = QuizTextStyles.score,
                color = colors.score,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space2))
            Text(
                text = stringResource(R.string.current_accuracy),
                style = QuizTextStyles.resultCaption,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            state.modeLabel?.let { modeLabel ->
                Spacer(modifier = Modifier.height(QuizDimens.Space4))
                Text(
                    text = modeLabel,
                    style = QuizTextStyles.caption,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            if (state.isExam && state.score != null) {
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                val passLabel = if (state.passed == true) {
                    stringResource(R.string.exam_passed)
                } else {
                    stringResource(R.string.exam_failed)
                }
                Text(
                    text = stringResource(
                        R.string.exam_score_line,
                        state.score,
                        state.fullScore ?: 0,
                        passLabel,
                    ),
                    style = QuizTextStyles.inlineLabel,
                    color = colors.primary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            Row(modifier = Modifier.fillMaxWidth()) {
                ResultMetricItem(
                    value = state.elapsedText,
                    label = stringResource(R.string.practice_time),
                    modifier = Modifier.weight(1f),
                )
                ResultMetricItem(
                    value = state.wrongCount.toString(),
                    label = stringResource(R.string.my_wrong_questions),
                    modifier = Modifier.weight(1f),
                )
                ResultMetricItem(
                    value = state.answeredCount.toString(),
                    label = stringResource(R.string.answered_count),
                    modifier = Modifier.weight(1f),
                )
            }

            if (state.modeLabel != null) {
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                Text(
                    text = stringResource(
                        R.string.wrong_breakdown_line,
                        state.singleJudgeWrong,
                        state.multipleWrong,
                        state.fillBlankWrong,
                    ),
                    style = QuizTextStyles.caption,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            Row(horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space16)) {
                OutlinedPillButton(
                    text = stringResource(R.string.review_wrong),
                    onClick = onReviewWrongClick,
                    modifier = Modifier.width(QuizDimens.ResultButtonWidth),
                    height = QuizDimens.ResultButtonHeight,
                )
                GradientPillButton(
                    text = stringResource(R.string.return_to_library),
                    onClick = onReturnToLibraryClick,
                    modifier = Modifier.width(QuizDimens.ResultButtonWidth),
                    height = QuizDimens.ResultButtonHeight,
                )
            }
        }
    }
}

@Composable
private fun ResultMetricItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = QuizTextStyles.metricValue,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(QuizDimens.Space4))
        Text(
            text = label,
            style = QuizTextStyles.metricLabel,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}
