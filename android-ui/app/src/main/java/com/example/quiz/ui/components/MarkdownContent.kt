package com.example.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme

/**
 * 无网络依赖的轻量 Markdown 渲染：标题、段落、无序/有序列表、代码块，
 * 以及行内的 **粗体**、*斜体*、`行内代码`。足够展示 AI 解析，不执行 HTML。
 */
@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val colors = QuizTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    text = inlineMarkdown(block.text),
                    style = when (block.level) {
                        1 -> QuizTextStyles.resultTitle.copy(
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        2 -> QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.Bold)
                        else -> QuizTextStyles.sectionLabel
                    },
                    color = colors.textPrimary,
                )
                is MarkdownBlock.Paragraph -> Text(
                    text = inlineMarkdown(block.text),
                    style = QuizTextStyles.body,
                    color = colors.textPrimary,
                )
                is MarkdownBlock.ListItem -> Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = block.marker,
                        style = QuizTextStyles.body,
                        color = colors.primary,
                        modifier = Modifier.width(24.dp),
                    )
                    Text(
                        text = inlineMarkdown(block.text),
                        style = QuizTextStyles.body,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
                is MarkdownBlock.Code -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceMuted, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = block.text,
                        style = QuizTextStyles.resultBody.copy(fontFamily = FontFamily.Monospace),
                        color = colors.textPrimary,
                    )
                }
            }
            if (index != blocks.lastIndex) {
                Spacer(modifier = Modifier.height(if (block is MarkdownBlock.Heading) 8.dp else 6.dp))
            }
        }
    }
}

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class ListItem(val marker: String, val text: String) : MarkdownBlock
    data class Code(val text: String) : MarkdownBlock
}

private val headingPattern = Regex("^(#{1,6})\\s+(.*)$")
private val bulletPattern = Regex("^\\s*[-*+]\\s+(.*)$")
private val orderedPattern = Regex("^\\s*(\\d+)[.)]\\s+(.*)$")
private val inlinePattern = Regex(
    "\\*\\*([^*]+)\\*\\*|__([^_]+)__|`([^`]+)`|\\*([^*\\n]+)\\*|_([^_\\n]+)_"
)

private fun parseMarkdownBlocks(markdown: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraph = StringBuilder()
    val code = StringBuilder()
    var inCode = false

    fun flushParagraph() {
        val text = paragraph.toString().trim()
        if (text.isNotEmpty()) blocks.add(MarkdownBlock.Paragraph(text))
        paragraph.clear()
    }

    for (rawLine in markdown.replace("\r\n", "\n").split('\n')) {
        val line = rawLine.trimEnd()
        if (inCode) {
            if (line.trim().startsWith("```")) {
                blocks.add(MarkdownBlock.Code(code.toString().trimEnd('\n')))
                code.clear()
                inCode = false
            } else {
                code.append(line).append('\n')
            }
            continue
        }
        if (line.trim().startsWith("```")) {
            flushParagraph()
            inCode = true
            continue
        }
        if (line.isBlank()) {
            flushParagraph()
            continue
        }
        val headingMatch = headingPattern.matchEntire(line)
        if (headingMatch != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim()))
            continue
        }
        val bulletMatch = bulletPattern.matchEntire(line)
        if (bulletMatch != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.ListItem("•", bulletMatch.groupValues[1]))
            continue
        }
        val orderedMatch = orderedPattern.matchEntire(line)
        if (orderedMatch != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.ListItem(orderedMatch.groupValues[1] + ".", orderedMatch.groupValues[2]))
            continue
        }
        paragraph.append(line).append('\n')
    }
    if (inCode && code.isNotEmpty()) blocks.add(MarkdownBlock.Code(code.toString().trimEnd('\n')))
    flushParagraph()
    return blocks
}

private fun inlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (match in inlinePattern.findAll(text)) {
        append(text.substring(last, match.range.first))
        val bold = match.groups[1]?.value ?: match.groups[2]?.value
        val inlineCode = match.groups[3]?.value
        val italic = match.groups[4]?.value ?: match.groups[5]?.value
        when {
            bold != null -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
            inlineCode != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(inlineCode) }
            italic != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
        }
        last = match.range.last + 1
    }
    append(text.substring(last))
}
