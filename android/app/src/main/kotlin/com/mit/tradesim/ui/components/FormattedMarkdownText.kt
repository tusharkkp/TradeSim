package com.mit.tradesim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
                BlockType.TABLE -> {
                    block.tableData?.let { tableData ->
                        MarkdownTable(
                            tableData = tableData,
                            baseColor = color
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownTable(
    tableData: TableBlockData,
    baseColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Row
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val colCount = tableData.headers.size.coerceAtLeast(1)
                    tableData.headers.forEachIndexed { index, header ->
                        val weight = getColumnWeight(index, colCount)
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(weight)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                thickness = 1.dp
            )

            // Data Rows
            tableData.rows.forEachIndexed { rowIndex, row ->
                val isEven = rowIndex % 2 == 0
                val rowBg = if (isEven) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val colCount = tableData.headers.size.coerceAtLeast(1)
                    row.forEachIndexed { colIndex, cellText ->
                        val weight = getColumnWeight(colIndex, colCount)
                        Text(
                            text = buildAnnotatedStringWithBold(cellText, baseColor),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = baseColor,
                            modifier = Modifier.weight(weight)
                        )
                    }
                    if (row.size < colCount) {
                        for (i in row.size until colCount) {
                            Spacer(modifier = Modifier.weight(getColumnWeight(i, colCount)))
                        }
                    }
                }

                if (rowIndex < tableData.rows.size - 1) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                        thickness = 0.5.dp
                    )
                }
            }
        }
    }
}

private fun getColumnWeight(index: Int, totalCols: Int): Float {
    return if (totalCols == 3) {
        when (index) {
            0 -> 1.0f  // Factor
            1 -> 0.9f  // Status
            else -> 1.4f // Strategic Takeaway
        }
    } else {
        1.0f
    }
}

private enum class BlockType {
    HEADING,
    BULLET,
    PARAGRAPH,
    TABLE
}

private data class TableBlockData(
    val headers: List<String>,
    val rows: List<List<String>>
)

private data class MarkdownBlock(
    val type: BlockType,
    val rawText: String,
    val tableData: TableBlockData? = null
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
    var i = 0

    while (i < lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.isEmpty() || trimmed.startsWith("---") || trimmed.startsWith("===")) {
            i++
            continue
        }

        // Check if line is the beginning of a markdown table (starts and contains pipes)
        if (trimmed.startsWith("|") && trimmed.count { it == '|' } >= 2) {
            val tableLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith("|") && lines[i].trim().count { it == '|' } >= 2) {
                tableLines.add(lines[i].trim())
                i++
            }
            val parsedTable = parseTable(tableLines)
            if (parsedTable != null) {
                blocks.add(MarkdownBlock(BlockType.TABLE, "", parsedTable))
            }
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
        i++
    }

    return blocks
}

private fun parseTable(lines: List<String>): TableBlockData? {
    if (lines.isEmpty()) return null

    val cleanRows = lines.mapNotNull { line ->
        // Check if separator line e.g. |---|:---|---:|
        if (line.matches(Regex("""^\|[\s\-:|]+\|$"""))) {
            null
        } else {
            val tokens = line.split('|').map { it.trim() }
            val contentCells = if (tokens.size >= 2 && tokens.first().isEmpty() && tokens.last().isEmpty()) {
                tokens.subList(1, tokens.size - 1)
            } else {
                tokens.filter { it.isNotEmpty() }
            }
            contentCells
        }
    }

    if (cleanRows.size < 2) return null
    val headers = cleanRows[0].map { it.replace("**", "").replace("*", "").trim() }
    val dataRows = cleanRows.drop(1).map { row -> row.map { cell -> cell.trim() } }
    return TableBlockData(headers = headers, rows = dataRows)
}

private fun buildAnnotatedStringWithBold(input: String, baseColor: Color): AnnotatedString {
    val sanitized = input.trim()
    return buildAnnotatedString {
        var cursor = 0
        val regex = Regex("""\*\*(.*?)\*\*""")
        val matches = regex.findAll(sanitized)

        for (match in matches) {
            val start = match.range.first
            val end = match.range.last + 1

            if (start > cursor) {
                val normalText = sanitized.substring(cursor, start).replace("**", "")
                append(normalText)
            }

            val boldContent = match.groupValues[1].replace("**", "")
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
            append(boldContent)
            pop()
            cursor = end
        }

        if (cursor < sanitized.length) {
            val trailingText = sanitized.substring(cursor).replace("**", "")
            append(trailingText)
        }
    }
}
