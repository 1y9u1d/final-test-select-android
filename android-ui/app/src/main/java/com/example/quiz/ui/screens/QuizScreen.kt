package com.example.quiz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.quiz.ui.components.AnswerExplanationSection
import com.example.quiz.ui.components.AnswerSheetOverlay
import com.example.quiz.ui.components.AnswerStrip
import com.example.quiz.ui.components.QuestionCard
import com.example.quiz.ui.components.QuizBottomBar
import com.example.quiz.ui.components.QuizTopBar
import com.example.quiz.ui.components.RuntimeQuizExtras
import com.example.quiz.ui.model.QuizBottomBarLayout
import com.example.quiz.ui.model.QuizNeighborUi
import com.example.quiz.ui.model.QuizSessionPhase
import com.example.quiz.ui.model.QuizUiState
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect
import kotlin.math.abs

/**
 * 刷题页。
 *
 * 纯展示 Screen：不判分、不读写数据、不访问 ViewModel。
 * 竖屏（宽度 < 600dp）使用完整标签、水平底栏与完整详解；
 * 宽屏使用短标签、紧凑底栏与精简答案条；state.answerSheet 非空时，在最上层
 * 以“遮罩淡入 + 面板从底部滑入”的过渡显示答题卡，关闭后反向退出。
 */
@Composable
fun QuizScreen(
    state: QuizUiState,
    onBackClick: () -> Unit,
    onOptionClick: (optionId: String) -> Unit,
    onConfirmClick: () -> Unit,
    onAnswerSheetClick: () -> Unit,
    onDismissAnswerSheet: () -> Unit,
    onQuestionClick: (questionNumber: Int) -> Unit,
    onReportClick: () -> Unit,
    onGenerateExplanationClick: () -> Unit,
    modifier: Modifier = Modifier,
    onNextClick: () -> Unit = {},
    onFillBlankChange: (String) -> Unit = {},
    onSaveAnalysisClick: () -> Unit = {},
    runtimeMode: Boolean = false,
    onSwipePrevious: () -> Unit = {},
    onSwipeNext: () -> Unit = {},
    onFinishClick: (() -> Unit)? = null,
    onCancelCorrectionClick: () -> Unit = {},
    onFavoriteClick: () -> Unit = {},
) {
    val colors = QuizTheme.colors
    val currentSwipePrevious by rememberUpdatedState(onSwipePrevious)
    val currentSwipeNext by rememberUpdatedState(onSwipeNext)
    val swipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    var horizontalDrag by remember(state.bottomBar.currentNumber) { mutableFloatStateOf(0f) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val expanded = maxWidth >= 600.dp
        val dragWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
        val horizontalPadding = if (expanded) {
            QuizDimens.ScreenPaddingWide
        } else {
            QuizDimens.ScreenPadding
        }

        SystemBarsEffect(
            useDarkStatusBarIcons = !colors.isDark,
            useDarkNavigationBarIcons = !colors.isDark,
        )

        Column(modifier = Modifier.fillMaxSize()) {
            QuizTopBar(
                onBackClick = onBackClick,
                onFinishClick = if (runtimeMode) onFinishClick else null,
                compact = expanded,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(state.bottomBar.currentNumber) {
                        var dragAccumulated = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragAccumulated = 0f
                                horizontalDrag = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                dragAccumulated += dragAmount
                                horizontalDrag = dragAccumulated
                                if (abs(dragAmount) > 0f) change.consume()
                            },
                            onDragEnd = {
                                val shouldNext = dragAccumulated <= -swipeThreshold
                                val shouldPrevious = dragAccumulated >= swipeThreshold
                                dragAccumulated = 0f
                                horizontalDrag = 0f
                                if (shouldNext) {
                                    currentSwipeNext()
                                } else if (shouldPrevious) {
                                    currentSwipePrevious()
                                }
                            },
                            onDragCancel = {
                                dragAccumulated = 0f
                                horizontalDrag = 0f
                            },
                        )
                    },
            ) {
                if (horizontalDrag > 0f) {
                    state.previousQuestion?.let { previous ->
                        QuizSwipePreviewPage(
                            preview = previous,
                            expanded = expanded,
                            horizontalPadding = horizontalPadding,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = horizontalDrag - dragWidthPx
                                },
                        )
                    }
                }
                if (horizontalDrag < 0f) {
                    state.nextQuestion?.let { next ->
                        QuizSwipePreviewPage(
                            preview = next,
                            expanded = expanded,
                            horizontalPadding = horizontalPadding,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = dragWidthPx + horizontalDrag
                                },
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .graphicsLayer {
                            translationX = horizontalDrag
                            val progress = (abs(horizontalDrag) / dragWidthPx).coerceIn(0f, 1f)
                            alpha = 1f - progress * 0.18f
                        }
                        .padding(horizontal = horizontalPadding)
                        .padding(
                            top = QuizDimens.ContentTopPadding,
                            bottom = QuizDimens.ContentBottomPadding,
                        ),
                ) {
                    QuestionCard(
                        questionKind = state.questionKind,
                        questionTitle = state.questionTitle,
                        options = state.options,
                        showConfirmButton = state.showConfirmButton,
                        onOptionClick = onOptionClick,
                        onConfirmClick = onConfirmClick,
                        compact = expanded,
                        optionsEnabled = state.optionsEnabled,
                        fillBlankText = state.fillBlankText,
                        onFillBlankChange = onFillBlankChange,
                        fillBlankEnabled = state.phase == QuizSessionPhase.QUESTION,
                    )

                    if (expanded) {
                        state.compactAnswer?.let { compactAnswer ->
                            Spacer(modifier = Modifier.height(QuizDimens.Space16))
                            AnswerStrip(
                                correctLabel = compactAnswer.correctLabel,
                                selectedLabel = compactAnswer.selectedLabel,
                            )
                        }
                    }

                    if (!expanded || runtimeMode) {
                        state.explanation?.let { explanation ->
                            Spacer(
                                modifier = Modifier.height(
                                    if (runtimeMode) QuizDimens.Space20 else QuizDimens.ExplanationTopSpacing
                                )
                            )
                            AnswerExplanationSection(
                                details = explanation,
                                onReportClick = onReportClick,
                                onGenerateExplanationClick = onGenerateExplanationClick,
                                showReportButton = !runtimeMode ||
                                    state.phase == QuizSessionPhase.FEEDBACK_CORRECT ||
                                    state.phase == QuizSessionPhase.FEEDBACK_WRONG,
                                showGenerateButton = !runtimeMode ||
                                    state.phase == QuizSessionPhase.FEEDBACK_CORRECT ||
                                    state.phase == QuizSessionPhase.FEEDBACK_WRONG ||
                                    state.phase == QuizSessionPhase.RECITE_REVEALED,
                            )
                        }
                    }

                    if (runtimeMode) {
                        RuntimeQuizExtras(
                            state = state,
                            onNextClick = onNextClick,
                            onSaveAnalysisClick = onSaveAnalysisClick,
                            onCancelCorrectionClick = onCancelCorrectionClick,
                        )
                    }
                }
            }

            QuizBottomBar(
                state = state.bottomBar,
                layout = if (expanded) {
                    QuizBottomBarLayout.COMPACT
                } else {
                    QuizBottomBarLayout.DISTRIBUTED
                },
                onAnswerSheetClick = onAnswerSheetClick,
                onFavoriteClick = onFavoriteClick,
            )
        }

        // 始终挂载回答卡宿主，让它记住上一次的 sheet 状态并在 null 时播放退出动画。
        AnswerSheetOverlay(
            bottomBar = state.bottomBar,
            sheet = state.answerSheet,
            onDismiss = onDismissAnswerSheet,
            onQuestionClick = onQuestionClick,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** 横向拖拽时的邻题页面预览：只渲染题干和选项，不参与作答。 */
@Composable
private fun QuizSwipePreviewPage(
    preview: QuizNeighborUi,
    expanded: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding)
            .padding(
                top = QuizDimens.ContentTopPadding,
                bottom = QuizDimens.ContentBottomPadding,
            ),
    ) {
        QuestionCard(
            questionKind = preview.questionKind,
            questionTitle = preview.questionTitle,
            options = preview.options,
            showConfirmButton = false,
            onOptionClick = {},
            onConfirmClick = {},
            compact = expanded,
            optionsEnabled = false,
            fillBlankText = preview.fillBlankText,
            onFillBlankChange = {},
            fillBlankEnabled = false,
        )
    }
}
