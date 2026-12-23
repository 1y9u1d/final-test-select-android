package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.example.quiz.R
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 宽屏紧凑已答反馈：“答案 A 您选择 B”。
 */
@Composable
fun AnswerStrip(
    correctLabel: String,
    selectedLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val shape = RoundedCornerShape(QuizDimens.ActionStripCorner)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(QuizDimens.ActionStripHeight)
            .clip(shape)
            .background(colors.surfaceMuted)
            .padding(horizontal = QuizDimens.ActionStripPaddingH),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.answer_prefix),
            style = QuizTextStyles.answerStrip,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.width(QuizDimens.Space4))
        Text(
            text = correctLabel,
            style = QuizTextStyles.answerStrip,
            color = colors.primary,
        )
        Spacer(modifier = Modifier.width(QuizDimens.Space16))
        Text(
            text = stringResource(R.string.you_selected),
            style = QuizTextStyles.answerStrip,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.width(QuizDimens.Space4))
        Text(
            text = selectedLabel,
            style = QuizTextStyles.answerStrip,
            color = colors.wrongCompact,
        )
    }
}
