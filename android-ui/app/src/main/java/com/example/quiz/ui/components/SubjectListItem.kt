package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.SubjectUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 首页题库列表项。展示科目名称、题量与进入箭头，点击行为完全由 [onClick] 提供。
 */
@Composable
fun SubjectListItem(
    subject: SubjectUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    hidden: Boolean = false,
) {
    val colors = QuizTheme.colors
    val shape = RoundedCornerShape(QuizDimens.ListItemCorner)
    val clickModifier = if (onLongClick == null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.combinedClickable(
            role = Role.Button,
            onLongClickLabel = stringResource(R.string.cd_subject_long_press),
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.divider, shape)
            .then(clickModifier)
            .padding(
                horizontal = QuizDimens.ListItemPaddingH,
                vertical = QuizDimens.ListItemPaddingV,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(QuizDimens.SubjectIconBadge)
                .clip(RoundedCornerShape(QuizDimens.ListItemIconCorner))
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = QuizIcons.Book,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(QuizDimens.ListItemIcon),
            )
        }
        Spacer(modifier = Modifier.width(QuizDimens.Space12))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = subject.title,
                // 15sp 让最长的 16 字科目名在 393dp 手机上也保持单行，避免孤字换行。
                style = QuizTextStyles.subjectTitle,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space2))
            Text(
                text = if (hidden) {
                    stringResource(R.string.subject_question_count_hidden, subject.questionCount)
                } else {
                    stringResource(R.string.subject_question_count, subject.questionCount)
                },
                style = QuizTextStyles.listCaption,
                color = if (hidden) colors.textTertiary else colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.width(QuizDimens.Space8))
        Icon(
            imageVector = QuizIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(QuizDimens.ListArrowSize),
        )
    }
}
