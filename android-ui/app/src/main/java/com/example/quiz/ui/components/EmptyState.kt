package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 通用空状态组件（截图中未出现，按主色体系统一补全）。
 * 只负责呈现；是否显示操作按钮由调用方传入文案与回调决定。
 */
@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = QuizIcons.EmptyInbox,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colors = QuizTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = QuizDimens.Space24, vertical = QuizDimens.Space32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(QuizDimens.EmptyIconBadge)
                .background(colors.primarySoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(QuizDimens.EmptyIcon),
            )
        }
        Spacer(modifier = Modifier.height(QuizDimens.Space16))
        Text(
            text = title,
            style = QuizTextStyles.resultTitle,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(QuizDimens.Space8))
        Text(
            text = description,
            style = QuizTextStyles.body,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            SoftPillButton(
                text = actionLabel,
                onClick = onActionClick,
            )
        }
    }
}
