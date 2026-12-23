package com.example.quiz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.presentation.StatisticsUiState
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect
import java.util.Locale

/**
 * 学习统计页：数据来自纯 Java StatisticsService.compute 与 misc.call_count，
 * 不在 UI 层重新计算任何统计规则。
 */
@Composable
fun StatisticsScreen(
    state: StatisticsUiState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    SystemBarsEffect(
        useDarkStatusBarIcons = !colors.isDark,
        useDarkNavigationBarIcons = !colors.isDark,
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(QuizDimens.TopBarHeight)
                .padding(horizontal = QuizDimens.Space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(QuizDimens.TouchTarget),
            ) {
                Icon(
                    imageVector = QuizIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = stringResource(R.string.statistics_title),
                style = QuizTextStyles.resultTitle,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(thickness = QuizDimens.DividerThickness, color = colors.divider)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = QuizDimens.ScreenPadding)
                .padding(top = QuizDimens.Space20, bottom = QuizDimens.Space24),
        ) {
            Text(
                text = state.subjectTitle,
                style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space4))
            Text(
                text = stringResource(R.string.statistics_subtitle),
                style = QuizTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space16))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceMuted,
            ) {
                Column(modifier = Modifier.padding(QuizDimens.Space16)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.statistics_completion),
                            style = QuizTextStyles.sectionLabel,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = String.format(Locale.ROOT, "%.1f%%", state.completionPercent),
                            style = QuizTextStyles.resultTitle,
                            color = colors.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(QuizDimens.Space12))
                    LinearProgressIndicator(
                        progress = { (state.completionPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = colors.primary,
                        trackColor = colors.divider,
                    )
                }
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space16))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceMuted,
            ) {
                Column(modifier = Modifier.padding(horizontal = QuizDimens.Space16)) {
                    StatRow(
                        label = stringResource(R.string.statistics_total_questions),
                        value = stringResource(R.string.statistics_question_unit, state.totalQuestions),
                    )
                    HorizontalDivider(color = colors.divider)
                    StatRow(
                        label = stringResource(R.string.statistics_done),
                        value = stringResource(R.string.statistics_question_unit, state.doneCount),
                    )
                    HorizontalDivider(color = colors.divider)
                    StatRow(
                        label = stringResource(R.string.statistics_wrong),
                        value = stringResource(R.string.statistics_question_unit, state.wrongCount),
                    )
                    HorizontalDivider(color = colors.divider)
                    StatRow(
                        label = stringResource(R.string.statistics_remaining),
                        value = stringResource(R.string.statistics_question_unit, state.remainingCount),
                    )
                    HorizontalDivider(color = colors.divider)
                    StatRow(
                        label = stringResource(R.string.statistics_ai_calls),
                        value = stringResource(R.string.statistics_times_unit, state.callCount),
                    )
                }
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space16))
            Text(
                text = stringResource(R.string.statistics_hint),
                style = QuizTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    val colors = QuizTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = QuizDimens.Space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = QuizTextStyles.body,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = QuizTextStyles.inlineLabel,
            color = colors.textPrimary,
        )
    }
}
