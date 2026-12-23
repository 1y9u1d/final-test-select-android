package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.AnswerSheetItemUi
import com.example.quiz.ui.model.AnswerSheetStatus
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 答题卡题号格：普通 / 当前 / 正确 / 错误，并可在圆圈下方显示“新题”标签。
 */
@Composable
fun AnswerSheetCell(
    item: AnswerSheetItemUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val circleShape = CircleShape
    val circleModifier = when (item.status) {
        AnswerSheetStatus.UNANSWERED -> Modifier.border(
            QuizDimens.DividerThickness, colors.outline, circleShape
        )
        AnswerSheetStatus.CURRENT -> Modifier.border(1.5.dp, colors.primary, circleShape)
        AnswerSheetStatus.CORRECT -> Modifier.background(colors.correctContainer, circleShape)
        AnswerSheetStatus.WRONG -> Modifier.background(colors.wrongContainer, circleShape)
        AnswerSheetStatus.REVEALED -> Modifier.background(colors.primarySoft, circleShape)
    }
    val numberColor = when (item.status) {
        AnswerSheetStatus.UNANSWERED -> colors.textTertiary
        AnswerSheetStatus.CURRENT -> colors.textPrimary
        AnswerSheetStatus.CORRECT -> colors.onCorrectContainer
        AnswerSheetStatus.WRONG -> colors.onWrongContainer
        AnswerSheetStatus.REVEALED -> colors.chipText
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(QuizDimens.SheetCellHeight)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(QuizDimens.SheetCircleSize)
                .then(circleModifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = item.number.toString(),
                style = QuizTextStyles.sheetNumber,
                color = numberColor,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (item.isNew) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = QuizDimens.NewTagTopOffset)
                    .height(QuizDimens.NewTagHeight)
                    .clip(RoundedCornerShape(50))
                    .background(colors.newTagBackground)
                    .padding(horizontal = QuizDimens.NewTagPaddingH),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.new_question),
                    style = QuizTextStyles.newTag,
                    color = colors.onNewTag,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
