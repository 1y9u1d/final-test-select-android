package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 主操作渐变胶囊按钮：确认答案、返回题库。
 */
@Composable
fun GradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    height: Dp = QuizDimens.ButtonHeight,
) {
    val colors = QuizTheme.colors
    val shape = RoundedCornerShape(QuizDimens.ButtonCorner)
    val gradient = if (enabled) {
        Brush.horizontalGradient(colors.actionGradient)
    } else {
        Brush.horizontalGradient(colors.actionGradient.map { it.copy(alpha = 0.45f) })
    }
    Box(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.widthIn(min = 104.dp))
            .height(height)
            .clip(shape)
            .background(gradient)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = QuizTextStyles.button,
            color = colors.onPrimary.copy(alpha = if (enabled) 1f else 0.85f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 描边胶囊按钮：回顾错题。
 */
@Composable
fun OutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = QuizDimens.ResultButtonHeight,
) {
    val colors = QuizTheme.colors
    val shape = RoundedCornerShape(QuizDimens.ButtonCorner)
    Box(
        modifier = modifier
            .widthIn(min = 104.dp)
            .height(height)
            .clip(shape)
            .background(colors.surface)
            .border(
                width = QuizDimens.ModeSegmentStroke,
                color = colors.textSecondary.copy(alpha = 0.45f),
                shape = shape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = QuizTextStyles.button,
            color = colors.textPrimary.copy(alpha = if (enabled) 1f else 0.6f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 浅蓝底胶囊按钮：次要操作（如“生成解析”）。
 */
@Composable
fun SoftPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    height: Dp = QuizDimens.ButtonHeight,
) {
    val colors = QuizTheme.colors
    val shape = RoundedCornerShape(QuizDimens.ButtonCorner)
    Box(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.widthIn(min = 104.dp))
            .height(height)
            .clip(shape)
            .background(colors.primarySoft.copy(alpha = if (enabled) 1f else 0.55f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = QuizTextStyles.button,
            color = colors.primary.copy(alpha = if (enabled) 1f else 0.7f),
            maxLines = 1,
            softWrap = false,
        )
    }
}
