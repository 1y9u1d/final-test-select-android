package com.example.quiz.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.quiz.ui.screens.PracticeResultScreen
import com.example.quiz.ui.theme.QuizAppTheme

@Preview(
    name = "9. 结果页 · 宽屏浅色",
    group = "2. 宽屏 / 横屏",
    widthDp = 800,
    heightDp = 566,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun PracticeResultWideLightPreview() {
    ResultPreview()
}

@Preview(
    name = "10. 结果页 · 竖屏浅色",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun PracticeResultPhoneLightPreview() {
    ResultPreview()
}

@Preview(
    name = "11. 结果页 · 竖屏深色",
    group = "1. 手机竖屏",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun PracticeResultPhoneDarkPreview() {
    ResultPreview()
}

@Composable
private fun ResultPreview() {
    QuizAppTheme {
        PracticeResultScreen(
            state = QuizPreviewData.result(),
            onBackClick = {},
            onSyncClick = {},
            onReviewWrongClick = {},
            onReturnToLibraryClick = {},
        )
    }
}
