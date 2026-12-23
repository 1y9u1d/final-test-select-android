package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 功能选择页的模式卡片。[destructive] 仅用于“清除数据”的红色危险样式。
 */
@Composable
fun ModeOptionItem(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val colors = QuizTheme.colors
    val shape = RoundedCornerShape(QuizDimens.ListItemCorner)
    val badgeBackground = if (destructive) colors.wrongContainer else colors.primarySoft
    val iconTint = if (destructive) colors.wrong else colors.primary
    val titleColor = if (destructive) colors.wrong else colors.textPrimary
    val descriptionColor = if (destructive) colors.onWrongContainer else colors.textSecondary
    val arrowTint = if (destructive) colors.wrong.copy(alpha = 0.72f) else colors.textTertiary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.divider, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(
                horizontal = QuizDimens.ListItemPaddingH,
                vertical = QuizDimens.ListItemPaddingV,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(QuizDimens.ModeIconBadge)
                .clip(RoundedCornerShape(QuizDimens.ListItemIconCorner))
                .background(badgeBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(QuizDimens.ListItemIcon),
            )
        }
        Spacer(modifier = Modifier.width(QuizDimens.Space12))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = QuizTextStyles.listTitle,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space2))
            Text(
                text = description,
                style = QuizTextStyles.listCaption,
                color = descriptionColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(QuizDimens.Space8))
        Icon(
            imageVector = QuizIcons.ChevronRight,
            contentDescription = null,
            tint = arrowTint,
            modifier = Modifier.size(QuizDimens.ListArrowSize),
        )
    }
}
