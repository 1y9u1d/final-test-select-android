package com.example.quiz.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.model.DetailedExplanationUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 竖屏已作答后的试题详解。
 * 仅包含答案行/报错、常见错误选项、官方解读与“生成解析”按钮；
 * 不再展示考点、错误率、难度、相关法规参考。
 */
@Composable
fun AnswerExplanationSection(
    details: DetailedExplanationUi,
    onReportClick: () -> Unit,
    onGenerateExplanationClick: () -> Unit,
    modifier: Modifier = Modifier,
    showReportButton: Boolean = true,
    showGenerateButton: Boolean = true,
) {
    val colors = QuizTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = QuizDimens.DividerThickness,
                color = colors.divider,
            )
            Text(
                text = stringResource(R.string.question_explanation),
                style = QuizTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = QuizDimens.Space12),
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = QuizDimens.DividerThickness,
                color = colors.divider,
            )
        }

        Spacer(modifier = Modifier.height(QuizDimens.Space16))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.answer_with_value, details.correctAnswerLabel),
                style = QuizTextStyles.sectionLabel,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (showReportButton) {
                ReportPill(onClick = onReportClick)
            }
        }

        details.commonWrongAnswerLabel?.let { wrongLabel ->
            Spacer(modifier = Modifier.height(QuizDimens.Space10))
            Text(
                text = stringResource(R.string.common_wrong_answer, wrongLabel),
                style = QuizTextStyles.body,
                color = colors.textPrimary,
            )
        }

        if (details.officialInterpretation.isNotBlank()) {
            Spacer(modifier = Modifier.height(QuizDimens.Space12))
            LabeledParagraph(
                label = stringResource(R.string.official_interpretation),
                content = details.officialInterpretation,
            )
        }

        if (showGenerateButton) {
            Spacer(modifier = Modifier.height(QuizDimens.Space16))
            SoftPillButton(
                text = stringResource(R.string.generate_explanation),
                onClick = onGenerateExplanationClick,
                fillWidth = true,
            )
        }
    }
}

@Composable
private fun LabeledParagraph(
    label: String,
    content: String,
) {
    val colors = QuizTheme.colors
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(label) }
            append(content)
        },
        style = QuizTextStyles.body,
        color = colors.textPrimary,
    )
}

@Composable
private fun ReportPill(onClick: () -> Unit) {
    val colors = QuizTheme.colors
    Box(
        modifier = Modifier
            .height(QuizDimens.ReportPillHeight)
            .clip(RoundedCornerShape(50))
            .background(colors.reportBackground)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = QuizDimens.Space10),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = QuizIcons.Warning,
                contentDescription = null,
                tint = colors.reportContent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(QuizDimens.Space4))
            Text(
                text = stringResource(R.string.report),
                style = QuizTextStyles.caption,
                color = colors.reportContent,
            )
        }
    }
}
