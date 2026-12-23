package com.example.quiz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.components.ModeOptionItem
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.components.ResultHeroBackground
import com.example.quiz.ui.model.PracticeModeOption
import com.example.quiz.ui.model.SubjectUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect

/**
 * 功能选择页：用户选定科目后，选择刷题模式（含错题集与收藏题库）。
 * 只展示选项并通过 [onModeClick] 回调选择，不执行任何切换/清除逻辑。
 */
@Composable
fun ModeSelectionScreen(
    subject: SubjectUi,
    onBackClick: () -> Unit,
    onModeClick: (PracticeModeOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val expanded = maxWidth >= 600.dp
        val horizontalPadding = if (expanded) {
            QuizDimens.ListPanelPaddingWide
        } else {
            QuizDimens.ListPanelPadding
        }
        val panelColor = if (colors.isDark) colors.background else colors.surfaceMuted

        SystemBarsEffect(
            useDarkStatusBarIcons = false,
            useDarkNavigationBarIcons = !colors.isDark,
        )

        ResultHeroBackground(
            modifier = Modifier
                .fillMaxWidth()
                .height(QuizDimens.ModeHeroHeight),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            ModeHeader(
                subject = subject,
                onBackClick = onBackClick,
                expanded = expanded,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(
                    topStart = QuizDimens.ListPanelCorner,
                    topEnd = QuizDimens.ListPanelCorner,
                ),
                color = panelColor,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = QuizDimens.ListContentMaxWidth)
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = horizontalPadding,
                                vertical = QuizDimens.ListPanelPadding,
                            ),
                    ) {
                        modeOptions.forEachIndexed { index, option ->
                            if (option.destructive && index > 0) {
                                Spacer(modifier = Modifier.height(QuizDimens.ModeDestructiveGap))
                            }
                            ModeOptionItem(
                                title = stringResource(option.titleRes),
                                description = stringResource(option.descriptionRes),
                                icon = option.icon,
                                destructive = option.destructive,
                                onClick = { onModeClick(option.option) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeHeader(
    subject: SubjectUi,
    onBackClick: () -> Unit,
    expanded: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = QuizDimens.ListContentMaxWidth)
                .fillMaxWidth(),
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(QuizDimens.TouchTarget),
            ) {
                Icon(
                    imageVector = QuizIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (expanded) QuizDimens.Space24 else QuizDimens.Space20)
                    .padding(bottom = QuizDimens.ModeHeaderBottomPadding),
            ) {
                Text(
                    text = stringResource(R.string.mode_page_heading),
                    style = QuizTextStyles.modeHeaderCaption,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space4))
                Text(
                    text = subject.title,
                    style = QuizTextStyles.modeHeaderTitle,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space6))
                Text(
                    text = stringResource(R.string.subject_question_count, subject.questionCount),
                    style = QuizTextStyles.pageSubtitle,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }
    }
}

private data class ModeOptionContent(
    val option: PracticeModeOption,
    val titleRes: Int,
    val descriptionRes: Int,
    val icon: ImageVector,
    val destructive: Boolean = false,
)

private val modeOptions = listOf(
    ModeOptionContent(
        option = PracticeModeOption.SEQUENTIAL,
        titleRes = R.string.mode_sequential_title,
        descriptionRes = R.string.mode_sequential_desc,
        icon = QuizIcons.Order,
    ),
    ModeOptionContent(
        option = PracticeModeOption.RANDOM,
        titleRes = R.string.mode_random_title,
        descriptionRes = R.string.mode_random_desc,
        icon = QuizIcons.Shuffle,
    ),
    ModeOptionContent(
        option = PracticeModeOption.WRONG_REVIEW,
        titleRes = R.string.mode_wrong_title,
        descriptionRes = R.string.mode_wrong_desc,
        icon = QuizIcons.WrongBook,
    ),
    ModeOptionContent(
        option = PracticeModeOption.FAVORITE,
        titleRes = R.string.mode_favorite_title,
        descriptionRes = R.string.mode_favorite_desc,
        icon = QuizIcons.StarOutline,
    ),
    ModeOptionContent(
        option = PracticeModeOption.EXAM,
        titleRes = R.string.mode_exam_title,
        descriptionRes = R.string.mode_exam_desc,
        icon = QuizIcons.Exam,
    ),
    ModeOptionContent(
        option = PracticeModeOption.RECITE,
        titleRes = R.string.mode_recite_title,
        descriptionRes = R.string.mode_recite_desc,
        icon = QuizIcons.Book,
    ),
    ModeOptionContent(
        option = PracticeModeOption.CLEAR_DATA,
        titleRes = R.string.mode_clear_title,
        descriptionRes = R.string.mode_clear_desc,
        icon = QuizIcons.Delete,
        destructive = true,
    ),
    ModeOptionContent(
        option = PracticeModeOption.STATISTICS,
        titleRes = R.string.mode_statistics_title,
        descriptionRes = R.string.mode_statistics_desc,
        icon = QuizIcons.Chart,
    ),
)
