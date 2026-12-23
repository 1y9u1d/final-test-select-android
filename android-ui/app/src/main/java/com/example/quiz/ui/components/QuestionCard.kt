package com.example.quiz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.QuestionKind
import com.example.quiz.ui.model.QuizOptionUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 题目内容区：题型标签 + 题干 + 选项列表 + 可选“确认答案”按钮。
 *
 * 它只作为内容容器存在，不额外添加截图里没有的卡片底色或阴影。
 */
@Composable
fun QuestionCard(
    questionKind: QuestionKind,
    questionTitle: String,
    options: List<QuizOptionUi>,
    showConfirmButton: Boolean,
    onOptionClick: (optionId: String) -> Unit,
    onConfirmClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    optionsEnabled: Boolean = true,
    fillBlankText: String = "",
    onFillBlankChange: (String) -> Unit = {},
    fillBlankEnabled: Boolean = true,
) {
    val colors = QuizTheme.colors
    val optionRole = if (questionKind == QuestionKind.MULTIPLE) {
        Role.Checkbox
    } else {
        Role.RadioButton
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            QuestionTypeBadge(
                kind = questionKind,
                compact = compact,
                modifier = Modifier.padding(top = 1.dp),
            )
            Spacer(modifier = Modifier.width(QuizDimens.Space8))
            Text(
                text = questionTitle,
                style = QuizTextStyles.questionTitle,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(QuizDimens.QuestionOptionsSpacing))

        if (questionKind == QuestionKind.FILL_BLANK) {
            OutlinedTextField(
                value = fillBlankText,
                onValueChange = onFillBlankChange,
                enabled = fillBlankEnabled,
                singleLine = true,
                placeholder = { Text(text = stringResource(R.string.fill_blank_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(QuizDimens.OptionListSpacing)) {
                options.forEach { option ->
                    OptionRow(
                        option = option,
                        onClick = { onOptionClick(option.id) },
                        role = optionRole,
                        enabled = optionsEnabled,
                        compact = compact,
                    )
                }
            }
        }

        if (showConfirmButton) {
            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            GradientPillButton(
                text = stringResource(R.string.confirm_answer),
                onClick = onConfirmClick,
                fillWidth = true,
            )
        }
    }
}
