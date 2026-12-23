package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.QuizMode
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * “答题模式 / 背题模式”分段控件。
 *
 * 视觉本体高 32dp，外层透明点击层提供 48dp 高的触控区域；
 * 竖屏使用完整标签，宽屏（compact）使用“答题 / 背题”短标签。
 */
@Composable
fun ModeSegmentedControl(
    selectedMode: QuizMode,
    onModeSelected: (QuizMode) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val colors = QuizTheme.colors
    val answerLabel = stringResource(
        if (compact) R.string.mode_answer_short else R.string.mode_answer_full
    )
    val reciteLabel = stringResource(
        if (compact) R.string.mode_recite_short else R.string.mode_recite_full
    )
    val segmentWidth = if (compact) {
        QuizDimens.ModeSegmentWidthCompact
    } else {
        QuizDimens.ModeSegmentWidthFull
    }
    val shape = RoundedCornerShape(QuizDimens.ModeSegmentCorner)
    val modes = listOf(QuizMode.ANSWER, QuizMode.RECITE)
    val labels = listOf(answerLabel, reciteLabel)

    Box(
        modifier = modifier
            .width(segmentWidth * 2)
            .height(QuizDimens.TouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        // 视觉层
        Row(
            modifier = Modifier
                .width(segmentWidth * 2)
                .height(QuizDimens.ModeSegmentHeight)
                .clip(shape)
                .border(
                    width = QuizDimens.ModeSegmentStroke,
                    color = colors.segmentOutline,
                    shape = shape,
                ),
        ) {
            modes.forEachIndexed { index, mode ->
                val selected = mode == selectedMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (selected) colors.segmentSelectedBackground else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labels[index],
                        style = QuizTextStyles.segment,
                        color = if (selected) colors.segmentSelectedContent else colors.segmentContent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // 触控层：铺满 48dp 高度，让 32dp 的视觉控件拥有足够点击区域。
        Row(
            modifier = Modifier
                .width(segmentWidth * 2)
                .height(QuizDimens.TouchTarget),
        ) {
            modes.forEachIndexed { index, mode ->
                val isSelected = mode == selectedMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = labels[index]
                            selected = isSelected
                        }
                        .then(
                            if (interactive) {
                                Modifier.clickable(role = Role.Tab) { onModeSelected(mode) }
                            } else {
                                Modifier
                            }
                        ),
                )
            }
        }
    }
}
