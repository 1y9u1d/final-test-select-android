package com.example.quiz.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LocalQuizColors = staticCompositionLocalOf { LightQuizColors }

/**
 * 令牌访问入口：颜色统一从 QuizTheme.colors 取，不在组件里散落魔法色值。
 */
object QuizTheme {
    val colors: QuizColors
        @Composable
        @ReadOnlyComposable
        get() = LocalQuizColors.current
}

/**
 * 应用主题。关闭 Material 动态取色，避免破坏截图中的蓝色与红色语义色。
 * 浅色/深色跟随系统；Preview 通过 uiMode 切换。
 */
@Composable
fun QuizAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkQuizColors else LightQuizColors
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primarySoft,
            onPrimaryContainer = colors.chipText,
            secondary = colors.textSecondary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.chipBackground,
            onSecondaryContainer = colors.chipText,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            outlineVariant = colors.divider,
            error = colors.wrong,
            onError = colors.onPrimary,
            errorContainer = colors.wrongContainer,
            onErrorContainer = colors.onWrongContainer,
            scrim = colors.scrim,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primarySoft,
            onPrimaryContainer = colors.chipText,
            secondary = colors.textSecondary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.chipBackground,
            onSecondaryContainer = colors.chipText,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            outlineVariant = colors.divider,
            error = colors.wrong,
            onError = colors.onPrimary,
            errorContainer = colors.wrongContainer,
            onErrorContainer = colors.onWrongContainer,
            scrim = colors.scrim,
        )
    }

    CompositionLocalProvider(LocalQuizColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}

/**
 * 根据当前页面设置状态栏/导航栏图标明暗。Preview 的编辑模式不会（也无法）执行，
 * 在真实 Activity 中通过 WindowInsetsControllerCompat 生效。
 *
 * @param useDarkStatusBarIcons true 表示浅色背景上使用深色状态栏图标
 * @param useDarkNavigationBarIcons true 表示浅色底色上使用深色导航栏图标
 */
@Composable
fun SystemBarsEffect(
    useDarkStatusBarIcons: Boolean,
    useDarkNavigationBarIcons: Boolean,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = useDarkStatusBarIcons
                isAppearanceLightNavigationBars = useDarkNavigationBarIcons
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
