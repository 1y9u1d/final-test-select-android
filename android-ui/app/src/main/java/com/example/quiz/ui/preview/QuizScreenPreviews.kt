package com.example.quiz.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.quiz.ui.model.QuizUiState
import com.example.quiz.ui.screens.QuizScreen
import com.example.quiz.ui.theme.QuizAppTheme

/**
 * 刷题页预览集合。
 * 宽屏预览采用 800×566dp，接近截图的 1.414 横纵比例，避免内容被过度挤压。
 */
@Preview(
    name = "1. 刷题页 · 竖屏浅色 · 单选未作答",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun QuizPhoneLightSingleUnansweredPreview() {
    QuizPreview(QuizPreviewData.singleUnanswered())
}

@Preview(
    name = "2. 刷题页 · 竖屏浅色 · 答错详解",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun QuizPhoneLightSingleWrongDetailPreview() {
    QuizPreview(QuizPreviewData.singleWrongDetailed())
}

@Preview(
    name = "3. 刷题页 · 竖屏浅色 · 多选确认",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun QuizPhoneLightMultiplePreview() {
    QuizPreview(QuizPreviewData.multiUnanswered())
}

@Preview(
    name = "4. 刷题页 · 竖屏浅色 · 答题卡",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun QuizPhoneLightAnswerSheetPreview() {
    QuizPreview(QuizPreviewData.answerSheetOpen())
}

@Preview(
    name = "5. 刷题页 · 竖屏深色 · 判断",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun QuizPhoneDarkJudgePreview() {
    QuizPreview(QuizPreviewData.judgeUnanswered())
}

@Preview(
    name = "6. 刷题页 · 宽屏浅色 · 答错紧凑反馈",
    group = "2. 宽屏 / 横屏",
    widthDp = 800,
    heightDp = 566,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun QuizWideLightSingleWrongPreview() {
    QuizPreview(QuizPreviewData.wideSingleWrong())
}

@Preview(
    name = "7. 刷题页 · 宽屏浅色 · 多选确认",
    group = "2. 宽屏 / 横屏",
    widthDp = 800,
    heightDp = 566,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun QuizWideLightMultiplePreview() {
    QuizPreview(QuizPreviewData.multiUnanswered())
}

@Preview(
    name = "8. 刷题页 · 宽屏深色 · 判断",
    group = "2. 宽屏 / 横屏",
    widthDp = 800,
    heightDp = 566,
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun QuizWideDarkJudgePreview() {
    QuizPreview(QuizPreviewData.judgeUnanswered())
}

@Composable
private fun QuizPreview(state: QuizUiState) {
    QuizAppTheme {
        QuizScreen(
            state = state,
            onBackClick = {},
            onOptionClick = {},
            onConfirmClick = {},
            onAnswerSheetClick = {},
            onDismissAnswerSheet = {},
            onQuestionClick = {},
            onReportClick = {},
            onGenerateExplanationClick = {},
        )
    }
}
