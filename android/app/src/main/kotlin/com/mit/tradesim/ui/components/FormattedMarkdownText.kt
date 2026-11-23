package com.mit.tradesim.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FormattedMarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 21.sp
) {
    val sanitizedText = remember(text) {
        cleanRawText(text)
    }

    val blocks = remember(sanitizedText) {
        parseMarkdownBlocks(sanitizedText)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block.type) {
                BlockType.HEADING -> {
                    Text(
                        text = block.annotatedContent(color),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = (fontSize.value + 1).sp,
                        lineHeight = (lineHeight.value + 2).sp
                    )
                }
                BlockType.BULLET -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            fontSize = fontSize,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = block.annotatedContent(color),
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                BlockType.PARAGRAPH -> {
                    Text(
                        text = block.annotatedContent(color),
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        color = color
                    )
                }
            }
        }
    }
}

private enum class BlockType {
    HEADING,
    BULLET,
    PARAGRAPH
}

private data class MarkdownBlock(
    val type: BlockType,
    val rawText: String
) {
    fun annotatedContent(baseColor: Color): AnnotatedString {
        return buildAnnotatedStringWithBold(rawText, baseColor)
    }
}

private fun cleanRawText(raw: String): String {
    return raw
        .replace("\u202f", " ")
        .replace("\u00a0", " ")
        .replace("\u2013", "-")
        .replace("\u2014", "-")
        .replace("\u2011", "-")
        .replace("â€“", "-")
        .replace("â€‘", "-")
        .replace("â€¯", " ")
        .replace("\r\n", "\n")
        .trim()
}

private fun parseMarkdownBlocks(text: String): List<MarkdownBlock> {
    val lines = text.lines()
    val blocks = mutableListOf<MarkdownBlock>()

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("|") || trimmed.startsWith("---") || trimmed.startsWith("===")) {
            continue
        }

        when {
            trimmed.startsWith("###") || trimmed.startsWith("##") || trimmed.startsWith("#") -> {
                val headingText = trimmed.trimStart('#').trim()
                blocks.add(MarkdownBlock(BlockType.HEADING, headingText))
            }
            trimmed.startsWith("* ") || trimmed.startsWith("- ") || trimmed.startsWith("• ") -> {
                val bulletText = trimmed.substring(2).trim()
                blocks.add(MarkdownBlock(BlockType.BULLET, bulletText))
            }
            trimmed.matches(Regex("""^\d+\.\s+.*""")) -> {
                val numText = trimmed.replaceFirst(Regex("""^\d+\.\s+"""), "")
                blocks.add(MarkdownBlock(BlockType.BULLET, numText))
            }
            else -> {
                blocks.add(MarkdownBlock(BlockType.PARAGRAPH, trimmed))
            }
        }
    }

    return blocks
}

private fun buildAnnotatedStringWithBold(input: String, baseColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        val regex = Regex("""\*\*(.*?)\*\*""")
        val matches = regex.findAll(input)

        for (match in matches) {
            val start = match.range.first
            val end = match.range.last + 1

            if (start > cursor) {
                append(input.substring(cursor, start))
            }

            val boldContent = match.groupValues[1]
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
            append(boldContent)
            pop()

            cursor = end
        }

        if (cursor < input.length) {
            append(input.substring(cursor))
        }
    }
}
