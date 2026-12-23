package com.example.quiz.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.quiz.ui.theme.QuizTheme

/**
 * 结果页顶部蓝青渐变背景。截图中的低多边形/光斑纹理用同色系渐变和半透明光斑近似，
 * 不引入额外插画或位图资源。
 */
@Composable
fun ResultHeroBackground(modifier: Modifier = Modifier) {
    val colors = QuizTheme.colors
    Box(
        modifier = modifier.background(Brush.horizontalGradient(colors.heroGradient)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            drawCircle(
                color = colors.heroGlow.copy(alpha = 0.18f),
                radius = width * 0.28f,
                center = Offset(width * 0.88f, height * 0.10f),
            )
            drawCircle(
                color = colors.heroGlow.copy(alpha = 0.10f),
                radius = width * 0.40f,
                center = Offset(width * 0.72f, -height * 0.22f),
            )
            val diagonalHighlight = Path().apply {
                moveTo(width * 0.05f, 0f)
                lineTo(width * 0.28f, 0f)
                lineTo(width * 0.05f, height)
                lineTo(0f, height * 0.95f)
                close()
            }
            drawPath(
                path = diagonalHighlight,
                color = Color.White.copy(alpha = 0.035f),
            )
        }
    }
}
