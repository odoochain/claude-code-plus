package com.claudecodeplus.ui.jewel.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.claudecodeplus.core.logging.*
import androidx.compose.foundation.shape.RoundedCornerShape
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Document
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.Heading
import org.commonmark.node.HardLineBreak
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListBlock
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Text

/**
 * 简单的 Markdown 渲染器 - 使用 CommonMark 解析并用 Compose 组件按块渲染
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun SimpleMarkdownRenderer(
    markdown: String,
    onCodeAction: (code: String, language: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    SelectionContainer {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            blocks.forEach { block ->
                RenderBlock(block, depth = 0, onCodeAction = onCodeAction)
            }
        }
    }
}

// MARK: - 数据结构

internal sealed interface MarkdownBlock
internal data class HeadingBlock(val level: Int, val content: AnnotatedString) : MarkdownBlock
internal data class ParagraphBlock(val content: AnnotatedString) : MarkdownBlock
internal data class BulletListBlock(val items: List<ListItemBlock>) : MarkdownBlock
internal data class OrderedListBlock(val startNumber: Int, val items: List<ListItemBlock>) : MarkdownBlock
internal data class CodeBlockBlock(val code: String) : MarkdownBlock
internal data class QuoteBlock(val blocks: List<MarkdownBlock>) : MarkdownBlock
internal object HorizontalRuleBlock : MarkdownBlock
internal data class ListItemBlock(val blocks: List<MarkdownBlock>)

private val markdownExtensions = listOf(
    TablesExtension.create(),
    StrikethroughExtension.create()
)

private val listIndent = 16.dp

// MARK: - 解析逻辑

internal fun parseMarkdownBlocks(markdown: String): List<MarkdownBlock> {
    if (markdown.isBlank()) return emptyList()
    val parser = Parser.builder().extensions(markdownExtensions).build()
    val document = parser.parse(markdown) as Document
    val blocks = mutableListOf<MarkdownBlock>()
    var child = document.firstChild
    while (child != null) {
        convertBlock(child)?.let(blocks::add)
        child = child.next
    }
    return blocks
}

private fun convertBlock(node: Node): MarkdownBlock? = when (node) {
    is Heading -> {
        val content = buildInlineText(node)
        if (content.text.isBlank()) null else HeadingBlock(node.level, content)
    }
    is Paragraph -> {
        val content = buildInlineText(node)
        if (content.text.isBlank()) null else ParagraphBlock(content)
    }
    is BulletList -> BulletListBlock(parseListItems(node))
    is OrderedList -> {
        val start = node.markerStartNumber?.takeIf { it > 0 } ?: 1
        OrderedListBlock(start, parseListItems(node))
    }
    is FencedCodeBlock -> CodeBlockBlock(node.literal.trimEnd())
    is IndentedCodeBlock -> CodeBlockBlock(node.literal.trimEnd())
    is BlockQuote -> {
        val nested = parseChildBlocks(node)
        if (nested.isEmpty()) null else QuoteBlock(nested)
    }
    is ThematicBreak -> HorizontalRuleBlock
    else -> parseChildBlocks(node).takeIf { it.isNotEmpty() }?.let { QuoteBlock(it) }
}

private fun parseChildBlocks(node: Node): List<MarkdownBlock> {
    val result = mutableListOf<MarkdownBlock>()
    var child = node.firstChild
    while (child != null) {
        convertBlock(child)?.let(result::add)
        child = child.next
    }
    return result
}

private fun parseListItems(list: ListBlock): List<ListItemBlock> {
    val items = mutableListOf<ListItemBlock>()
    var child = list.firstChild
    while (child is ListItem) {
        val blocks = parseChildBlocks(child)
        if (blocks.isEmpty()) {
            val content = buildInlineText(child)
            if (content.text.isNotBlank()) {
                items.add(ListItemBlock(listOf(ParagraphBlock(content))))
            }
        } else {
            items.add(ListItemBlock(blocks))
        }
        child = child.next
    }
    return items
}

// MARK: - 渲染逻辑

@Composable
private fun RenderBlock(block: MarkdownBlock, depth: Int, onCodeAction: (code: String, language: String) -> Unit) {
    val baseStyle = JewelTheme.defaultTextStyle
    when (block) {
        is HeadingBlock -> {
            val style = when (block.level) {
                1 -> baseStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
                2 -> baseStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
                3 -> baseStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp)
                else -> baseStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp)
            }
            Text(
                text = block.content,
                style = style,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = depthPadding(depth))
            )
        }
        is ParagraphBlock -> {
            Text(
                text = block.content,
                style = baseStyle.copy(fontSize = 13.sp, lineHeight = 20.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = depthPadding(depth))
            )
        }
        is BulletListBlock -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                block.items.forEach { item ->
                    RenderListItem(marker = "•", item = item, depth = depth, onCodeAction = onCodeAction)
                }
            }
        }
        is OrderedListBlock -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                block.items.forEachIndexed { index, item ->
                    val marker = "${block.startNumber + index}."
                    RenderListItem(marker = marker, item = item, depth = depth, onCodeAction = onCodeAction)
                }
            }
        }
        is CodeBlockBlock -> {
            val codeStyle = baseStyle.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = depthPadding(depth))
                    .background(JewelTheme.globalColors.panelBackground.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = block.code, style = codeStyle)
            }
        }
        is QuoteBlock -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = depthPadding(depth))
                    .background(JewelTheme.globalColors.panelBackground.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                    .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                block.blocks.forEach { nested ->
                    RenderBlock(nested, depth = depth + 1, onCodeAction = onCodeAction)
                }
            }
        }
        HorizontalRuleBlock -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = depthPadding(depth))
                    .height(1.dp)
                    .background(JewelTheme.globalColors.borders.normal.copy(alpha = 0.6f))
            )
        }
    }
}

@Composable
private fun RenderListItem(marker: String, item: ListItemBlock, depth: Int, onCodeAction: (code: String, language: String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = depthPadding(depth)),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = marker,
            style = JewelTheme.defaultTextStyle.copy(fontSize = 13.sp, lineHeight = 20.sp),
            modifier = Modifier.width(24.dp),
            textAlign = TextAlign.End
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item.blocks.forEachIndexed { index, block ->
                val childDepth = if (block is ParagraphBlock) 0 else depth + 1
                RenderBlock(block, depth = childDepth, onCodeAction = onCodeAction)
            }
        }
    }
}

private fun depthPadding(depth: Int): Dp = (listIndent.value * depth).dp

// MARK: - Inline 构建

private fun buildInlineText(node: Node): AnnotatedString = buildAnnotatedString {
    appendInlineChildren(node)
}

private fun AnnotatedString.Builder.appendInlineChildren(node: Node) {
    var child = node.firstChild
    while (child != null) {
        appendInlineNode(child)
        child = child.next
    }
}

private fun AnnotatedString.Builder.appendInlineNode(node: Node) {
    when (node) {
        is Text -> append(node.literal)
        is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInlineChildren(node) }
        is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInlineChildren(node) }
        is Code -> withStyle(
            SpanStyle(
                fontFamily = FontFamily.Monospace,
                background = Color(0x1A000000)
            )
        ) { append(node.literal) }
        is Link -> withStyle(
            SpanStyle(
                color = Color(0xFF2196F3),
                textDecoration = TextDecoration.Underline
            )
        ) { appendInlineChildren(node) }
        is HardLineBreak -> append("\n")
        is SoftLineBreak -> append(" ")
        is BulletList, is OrderedList -> { /* 列表在块级渲染，这里忽略 */ }
        else -> appendInlineChildren(node)
    }
}
