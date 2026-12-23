package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 刷题页顶栏：返回 + 页面标题 + 可选的“完成”动作。
 * 旧的“答题模式 / 背题模式”分段选项卡已按要求移除；模式只由功能选择页决定。
 */
@Composable
fun QuizTopBar(
    onBackClick: () -> Unit,
    onFinishClick: (() -> Unit)?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(
                    if (compact) QuizDimens.TopBarHeightCompact else QuizDimens.TopBarHeight
                )
                .padding(horizontal = QuizDimens.Space4),
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(QuizDimens.TouchTarget),
            ) {
                Icon(
                    imageVector = QuizIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            Text(
                text = stringResource(R.string.quiz_topbar_title),
                style = QuizTextStyles.resultTitle,
                color = colors.textPrimary,
                modifier = Modifier.align(Alignment.Center),
            )

            if (onFinishClick != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .height(QuizDimens.TouchTarget)
                        .clickable(role = Role.Button, onClick = onFinishClick)
                        .padding(horizontal = QuizDimens.Space12),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.finish_quiz),
                        style = QuizTextStyles.topBarAction,
                        color = colors.primary,
                    )
                }
            }
        }

        if (!compact) {
            HorizontalDivider(
                thickness = QuizDimens.DividerThickness,
                color = colors.divider,
            )
        }
    }
}
