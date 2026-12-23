package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.QuizSessionPhase
import com.example.quiz.ui.model.QuizUiState
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 运行时反馈区的附加块：
 * - 答对/背题/答错后的“下一题”；
 * - AI 解析生成中、错误、Markdown 内容与保存/继续；
 * - 不包含业务计算，所有阶段与内容来自 ViewModel 映射的 QuizUiState。
 */
@Composable
fun RuntimeQuizExtras(
    state: QuizUiState,
    onNextClick: () -> Unit,
    onSaveAnalysisClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCancelCorrectionClick: () -> Unit = {},
) {
    val colors = QuizTheme.colors
    val nextLabel = stringResource(
        if (state.allQuestionsDone) R.string.finish_practice else R.string.next_question
    )
    Column(modifier = modifier.fillMaxWidth()) {
        if (state.isCorrectionMode) {
            Spacer(modifier = Modifier.height(QuizDimens.Space16))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.primarySoft, RoundedCornerShape(8.dp))
                    .padding(start = QuizDimens.Space12, end = QuizDimens.Space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.correction_mode_hint),
                    style = QuizTextStyles.caption,
                    color = colors.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onCancelCorrectionClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cancel_correction),
                        style = QuizTextStyles.caption,
                        color = colors.primary,
                    )
                }
            }
        }
        when (state.phase) {
            QuizSessionPhase.FEEDBACK_CORRECT -> {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                StatusBanner(
                    text = stringResource(R.string.answer_correct_feedback),
                    color = colors.correct,
                    background = colors.correctContainer.copy(alpha = if (colors.isDark) 0.65f else 1f),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                GradientPillButton(
                    text = nextLabel,
                    onClick = onNextClick,
                    fillWidth = true,
                )
            }

            QuizSessionPhase.FEEDBACK_WRONG,
            QuizSessionPhase.RECITE_REVEALED -> {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                OutlinedPillButton(
                    text = nextLabel,
                    onClick = onNextClick,
                    modifier = Modifier.fillMaxWidth(),
                    height = QuizDimens.ButtonHeight,
                )
            }

            QuizSessionPhase.AI_LOADING,
            QuizSessionPhase.AI_AWAITING_KEY -> {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                LoadingRow(text = stringResource(R.string.analysis_generating))
            }

            QuizSessionPhase.AI_ERROR -> {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                Text(
                    text = state.errorMessage ?: stringResource(R.string.analysis_failed),
                    style = QuizTextStyles.body,
                    color = colors.wrong,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                GradientPillButton(
                    text = if (state.allQuestionsDone) nextLabel else stringResource(R.string.continue_action),
                    onClick = onNextClick,
                    fillWidth = true,
                )
            }

            QuizSessionPhase.AI_CONTENT -> {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceMuted, RoundedCornerShape(12.dp))
                        .padding(QuizDimens.Space16),
                ) {
                    Text(
                        text = stringResource(R.string.ai_analysis_title),
                        style = QuizTextStyles.sectionLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary,
                    )
                    Spacer(modifier = Modifier.height(QuizDimens.Space10))
                    MarkdownContent(markdown = state.aiContent.orEmpty())
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                if (state.aiSaved) {
                    Text(
                        text = stringResource(R.string.analysis_saved),
                        style = QuizTextStyles.caption,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(QuizDimens.Space8))
                }
                if (state.aiActionsAvailable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space12),
                    ) {
                        OutlinedPillButton(
                            text = stringResource(R.string.save_analysis),
                            onClick = onSaveAnalysisClick,
                            modifier = Modifier.weight(1f),
                            height = QuizDimens.ButtonHeight,
                        )
                        GradientPillButton(
                            text = stringResource(R.string.continue_action),
                            onClick = onNextClick,
                            modifier = Modifier.weight(1f),
                            height = QuizDimens.ButtonHeight,
                        )
                    }
                } else {
                    GradientPillButton(
                        text = nextLabel,
                        onClick = onNextClick,
                        fillWidth = true,
                    )
                }
            }

            QuizSessionPhase.WAITING_NEXT -> {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                LoadingRow(text = stringResource(R.string.analysis_continuing))
            }

            QuizSessionPhase.QUESTION,
            QuizSessionPhase.SUBMITTING -> Unit
        }
    }
}

@Composable
private fun StatusBanner(
    text: String,
    color: Color,
    background: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(8.dp))
            .padding(horizontal = QuizDimens.Space12, vertical = QuizDimens.Space10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = QuizTextStyles.inlineLabel,
            color = color,
        )
    }
}

@Composable
private fun LoadingRow(text: String) {
    val colors = QuizTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = QuizDimens.Space6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = colors.primary,
        )
        Spacer(modifier = Modifier.size(QuizDimens.Space10))
        Text(
            text = text,
            style = QuizTextStyles.body,
            color = colors.textSecondary,
        )
    }
}
