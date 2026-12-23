package com.example.quiz.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.quiz.ui.components.AnswerSheetCell
import com.example.quiz.ui.components.AnswerStrip
import com.example.quiz.ui.components.EmptyState
import com.example.quiz.ui.components.GradientPillButton
import com.example.quiz.ui.components.ModeSegmentedControl
import com.example.quiz.ui.components.OptionRow
import com.example.quiz.ui.components.OutlinedPillButton
import com.example.quiz.ui.components.QuestionTypeBadge
import com.example.quiz.ui.components.SoftPillButton
import com.example.quiz.ui.model.AnswerSheetItemUi
import com.example.quiz.ui.model.AnswerSheetStatus
import com.example.quiz.ui.model.OptionVisualState
import com.example.quiz.ui.model.QuestionKind
import com.example.quiz.ui.model.QuizMode
import com.example.quiz.ui.model.QuizOptionUi
import com.example.quiz.ui.theme.QuizAppTheme
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTheme

/**
 * 可复用组件的状态总览：题型标签、分段控件、选项四态、答案条、答题卡题号五态、按钮。
 */
@Preview(
    name = "12. 组件状态 · 浅色",
    group = "3. 组件状态",
    widthDp = 393,
    heightDp = 900,
    showBackground = true,
)
@Composable
fun ComponentStatesLightPreview() {
    ComponentStatesPreview()
}

@Preview(
    name = "13. 组件状态 · 深色",
    group = "3. 组件状态",
    widthDp = 393,
    heightDp = 900,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun ComponentStatesDarkPreview() {
    ComponentStatesPreview()
}

@Preview(
    name = "14. 空状态 · 浅色",
    group = "3. 组件状态",
    widthDp = 393,
    heightDp = 420,
    showBackground = true,
)
@Composable
fun EmptyStateLightPreview() {
    EmptyStatePreview()
}

@Preview(
    name = "15. 空状态 · 深色",
    group = "3. 组件状态",
    widthDp = 393,
    heightDp = 420,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun EmptyStateDarkPreview() {
    EmptyStatePreview()
}

@Composable
private fun ComponentStatesPreview() {
    QuizAppTheme {
        val colors = QuizTheme.colors
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(QuizDimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(QuizDimens.Space16),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space8),
                ) {
                    QuestionTypeBadge(kind = QuestionKind.SINGLE)
                    QuestionTypeBadge(kind = QuestionKind.MULTIPLE)
                    QuestionTypeBadge(kind = QuestionKind.JUDGE)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space8),
                ) {
                    QuestionTypeBadge(kind = QuestionKind.SINGLE, compact = true)
                    QuestionTypeBadge(kind = QuestionKind.MULTIPLE, compact = true)
                    QuestionTypeBadge(kind = QuestionKind.JUDGE, compact = true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModeSegmentedControl(
                        selectedMode = QuizMode.ANSWER,
                        onModeSelected = {},
                        compact = false,
                    )
                    ModeSegmentedControl(
                        selectedMode = QuizMode.ANSWER,
                        onModeSelected = {},
                        compact = true,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(QuizDimens.Space8)) {
                    OptionRow(
                        option = QuizOptionUi("A", "未选择 · 普通态"),
                        onClick = {},
                    )
                    OptionRow(
                        option = QuizOptionUi("B", "多选已选态（推断）", OptionVisualState.SELECTED),
                        onClick = {},
                        role = androidx.compose.ui.semantics.Role.Checkbox,
                    )
                    OptionRow(
                        option = QuizOptionUi("C", "正确项", OptionVisualState.CORRECT),
                        onClick = {},
                    )
                    OptionRow(
                        option = QuizOptionUi("D", "错选项", OptionVisualState.WRONG),
                        onClick = {},
                    )
                }

                AnswerStrip(correctLabel = "A", selectedLabel = "B")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space8),
                ) {
                    AnswerSheetCell(
                        item = AnswerSheetItemUi(1, AnswerSheetStatus.UNANSWERED),
                        onClick = {},
                        modifier = Modifier.width(52.dp),
                    )
                    AnswerSheetCell(
                        item = AnswerSheetItemUi(2, AnswerSheetStatus.UNANSWERED, isNew = true),
                        onClick = {},
                        modifier = Modifier.width(52.dp),
                    )
                    AnswerSheetCell(
                        item = AnswerSheetItemUi(3, AnswerSheetStatus.CURRENT),
                        onClick = {},
                        modifier = Modifier.width(52.dp),
                    )
                    AnswerSheetCell(
                        item = AnswerSheetItemUi(4, AnswerSheetStatus.CORRECT),
                        onClick = {},
                        modifier = Modifier.width(52.dp),
                    )
                    AnswerSheetCell(
                        item = AnswerSheetItemUi(5, AnswerSheetStatus.WRONG),
                        onClick = {},
                        modifier = Modifier.width(52.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedPillButton(text = "回顾错题", onClick = {})
                    GradientPillButton(text = "确认答案", onClick = {})
                    SoftPillButton(text = "生成解析", onClick = {})
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
            }
        }
    }
}

@Composable
private fun EmptyStatePreview() {
    QuizAppTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = QuizTheme.colors.background,
        ) {
            EmptyState(
                title = "暂无错题",
                description = "当前科目还没有错题记录",
                modifier = Modifier.fillMaxWidth(),
                actionLabel = "返回",
                onActionClick = {},
            )
        }
    }
}
