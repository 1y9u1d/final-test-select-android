package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.quiz.ui.model.OptionVisualState
import com.example.quiz.ui.model.QuizOptionUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 单个选项按钮。
 *
 * 状态全部由 [QuizOptionUi.visualState] 驱动：
 * 普通/已选为可交互态；正确/错误为结果反馈态，不再触发点击。
 */
@Composable
fun OptionRow(
    option: QuizOptionUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val colors = QuizTheme.colors
    val errorColor = if (compact) colors.wrongCompact else colors.wrong
    val interactive = enabled && (
        option.visualState == OptionVisualState.NORMAL ||
            option.visualState == OptionVisualState.SELECTED
        )
    val textColor = when (option.visualState) {
        OptionVisualState.NORMAL -> colors.textPrimary
        OptionVisualState.SELECTED -> colors.primary
        OptionVisualState.CORRECT -> colors.correct
        OptionVisualState.WRONG -> errorColor
    }
    // 多选题（Checkbox 语义）使用正方形框，其它题型保持截图中的圆形选项框。
    val shape = if (role == Role.Checkbox) RoundedCornerShape(4.dp) else CircleShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = QuizDimens.OptionRowMinHeight)
            .then(
                if (interactive) {
                    Modifier.clickable(role = role, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val circleModifier = when (option.visualState) {
            OptionVisualState.NORMAL -> Modifier.border(
                QuizDimens.OptionCircleStroke, colors.outline, shape
            )
            OptionVisualState.SELECTED -> Modifier.border(
                QuizDimens.OptionCircleStroke, colors.primary, shape
            )
            OptionVisualState.CORRECT -> Modifier.background(colors.correct, shape)
            OptionVisualState.WRONG -> Modifier.background(errorColor, shape)
        }
        Box(
            modifier = Modifier
                .size(QuizDimens.OptionCircleSize)
                .then(circleModifier),
            contentAlignment = Alignment.Center,
        ) {
            when (option.visualState) {
                OptionVisualState.CORRECT -> Icon(
                    imageVector = QuizIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(QuizDimens.OptionIconSize),
                )
                OptionVisualState.WRONG -> Icon(
                    imageVector = QuizIcons.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(QuizDimens.OptionIconSize),
                )
                else -> Text(
                    text = option.id,
                    style = QuizTextStyles.optionLetter,
                    color = if (option.visualState == OptionVisualState.SELECTED) {
                        colors.primary
                    } else {
                        colors.textSecondary
                    },
                    maxLines = 1,
                )
            }
        }
        Spacer(modifier = Modifier.width(QuizDimens.OptionGap))
        Text(
            text = option.text,
            style = QuizTextStyles.option,
            color = textColor,
        )
    }
}
