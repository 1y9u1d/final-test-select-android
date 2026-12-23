package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import com.example.quiz.R
import com.example.quiz.ui.model.QuestionKind
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 题干左侧的渐变题型标签。竖屏显示“单选题/多选题/判断题”，宽屏显示短标签。
 */
@Composable
fun QuestionTypeBadge(
    kind: QuestionKind,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = QuizTheme.colors
    val label = stringResource(
        when (kind) {
            QuestionKind.SINGLE -> if (compact) R.string.question_type_single_short else R.string.question_type_single
            QuestionKind.MULTIPLE -> if (compact) R.string.question_type_multiple_short else R.string.question_type_multiple
            QuestionKind.JUDGE -> if (compact) R.string.question_type_judge_short else R.string.question_type_judge
            QuestionKind.FILL_BLANK -> if (compact) R.string.question_type_fill_blank_short else R.string.question_type_fill_blank
        }
    )
    Box(
        modifier = modifier
            .height(QuizDimens.TypeBadgeHeight)
            .clip(RoundedCornerShape(QuizDimens.TypeBadgeCorner))
            .background(Brush.horizontalGradient(colors.brandGradient))
            .padding(horizontal = QuizDimens.TypeBadgePaddingH),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = QuizTextStyles.typeBadge,
            color = colors.onTypeBadge,
            maxLines = 1,
            softWrap = false,
        )
    }
}
