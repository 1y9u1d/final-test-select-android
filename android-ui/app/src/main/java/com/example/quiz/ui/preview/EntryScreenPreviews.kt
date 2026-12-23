package com.example.quiz.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.quiz.ui.screens.HomeScreen
import com.example.quiz.ui.screens.ModeSelectionScreen
import com.example.quiz.ui.theme.QuizAppTheme

/**
 * 新增首页 / 功能选择页的 Preview。两页没有参考截图，
 * 视觉规范沿用已有主题令牌、蓝青渐变头图与圆角卡片体系。
 */
@Preview(
    name = "入口 · 首页 · 手机浅色",
    group = "0. 入口页面",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun HomePhoneLightPreview() {
    HomePreview()
}

@Preview(
    name = "入口 · 首页 · 手机深色",
    group = "0. 入口页面",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun HomePhoneDarkPreview() {
    HomePreview()
}

@Preview(
    name = "入口 · 首页 · 宽屏浅色",
    group = "0. 入口页面",
    widthDp = 800,
    heightDp = 566,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun HomeWideLightPreview() {
    HomePreview()
}

@Preview(
    name = "入口 · 功能选择 · 手机浅色",
    group = "0. 入口页面",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun ModeSelectionPhoneLightPreview() {
    ModeSelectionPreview()
}

@Preview(
    name = "入口 · 功能选择 · 手机深色",
    group = "0. 入口页面",
    widthDp = 393,
    heightDp = 852,
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun ModeSelectionPhoneDarkPreview() {
    ModeSelectionPreview()
}

@Preview(
    name = "入口 · 功能选择 · 宽屏浅色",
    group = "0. 入口页面",
    widthDp = 800,
    heightDp = 566,
    showBackground = true,
    showSystemUi = true,
)
@Composable
fun ModeSelectionWideLightPreview() {
    ModeSelectionPreview()
}

@Composable
private fun HomePreview() {
    QuizAppTheme {
        HomeScreen(
            subjects = EntryPreviewData.subjects,
            bankVersion = "v3.5_build261222_24",
            onSubjectClick = {},
        )
    }
}

@Composable
private fun ModeSelectionPreview() {
    QuizAppTheme {
        ModeSelectionScreen(
            subject = EntryPreviewData.defaultSubject,
            onBackClick = {},
            onModeClick = {},
        )
    }
}
