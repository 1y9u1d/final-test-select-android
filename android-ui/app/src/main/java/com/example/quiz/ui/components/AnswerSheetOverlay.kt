package com.example.quiz.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.AnswerSheetUiState
import com.example.quiz.ui.model.QuizBottomBarLayout
import com.example.quiz.ui.model.QuizBottomBarUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTheme

/**
 * 答题卡模态弹层：全屏遮罩 + 底部面板，面板内是共用底栏 + 6 列题号网格。
 *
 * 当 [sheet] 从 null 变为非空时：遮罩淡入、面板从屏幕底部滑入（320ms）；
 * 变为 null 时反向滑出并淡出（240ms / 180ms）。退出期间保留 [lastSheet]
 * 直到动画结束，避免弹层突然消失。
 *
 * [sheet] 初始就非空（Preview、直接跳转的答题卡页）时直接显示终态，不播放入场动画。
 * 面板不使用拖拽把手；点击遮罩触发关闭回调，点击题号回传 onQuestionClick。
 */
@Composable
fun AnswerSheetOverlay(
    bottomBar: QuizBottomBarUi,
    sheet: AnswerSheetUiState?,
    onDismiss: () -> Unit,
    onQuestionClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val sheetShape = RoundedCornerShape(
        topStart = QuizDimens.SheetCorner,
        topEnd = QuizDimens.SheetCorner,
    )
    val closeDescription = stringResource(R.string.cd_close_answer_sheet)
    val sheetVisible = sheet != null

    // 关闭时保留最后一份内容；sheet 变为 null 后仍用它在下方滑出。
    var lastSheet by remember { mutableStateOf(sheet) }
    if (sheet != null) {
        lastSheet = sheet
    }

    val transition = updateTransition(
        targetState = sheetVisible,
        label = "AnswerSheetTransition",
    )
    val scrimAlpha by transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(durationMillis = 220)
            } else {
                tween(durationMillis = 180)
            }
        },
        label = "AnswerSheetScrimAlpha",
    ) { visible -> if (visible) 1f else 0f }
    val sheetSlideOffset by transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(durationMillis = 320, easing = FastOutSlowInEasing)
            } else {
                tween(durationMillis = 240, easing = FastOutSlowInEasing)
            }
        },
        label = "AnswerSheetSlideOffset",
    ) { visible -> if (visible) 0f else 1f }

    val content = lastSheet
    val isVisibleOrExiting = transition.currentState || transition.targetState
    if (content == null || !isVisibleOrExiting) {
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = scrimAlpha }
                .background(colors.scrim)
                .clickable(
                    enabled = sheetVisible,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .semantics { contentDescription = closeDescription },
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(QuizDimens.SheetHeightFraction)
                .graphicsLayer { translationY = size.height * sheetSlideOffset }
                .shadow(elevation = 24.dp, shape = sheetShape, clip = false)
                .clip(sheetShape)
                .background(colors.surface)
                .pointerInput(Unit) {
                    // 消费面板空白处的点击，避免穿透到遮罩触发关闭。
                    detectTapGestures { }
                }
                .navigationBarsPadding(),
        ) {
            QuizBottomBar(
                state = bottomBar,
                layout = QuizBottomBarLayout.SHEET,
                onAnswerSheetClick = null,
                showTopDivider = false,
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(QuizDimens.SheetGridColumns),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = QuizDimens.SheetGridPadding,
                    end = QuizDimens.SheetGridPadding,
                    top = QuizDimens.SheetGridTopPadding,
                    bottom = QuizDimens.Space16,
                ),
                horizontalArrangement = Arrangement.spacedBy(QuizDimens.SheetColumnGap),
                verticalArrangement = Arrangement.spacedBy(QuizDimens.SheetRowGap),
            ) {
                items(items = content.items, key = { it.number }) { item ->
                    AnswerSheetCell(
                        item = item,
                        onClick = { onQuestionClick(item.number) },
                    )
                }
            }
        }
    }
}
