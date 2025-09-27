@file:OptIn(ExperimentalFoundationApi::class, org.jetbrains.jewel.foundation.ExperimentalJewelApi::class)

package com.claudecodeplus.ui.jewel.components.tools

import com.claudecodeplus.core.logging.*
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import com.claudecodeplus.ui.models.ToolCall
import com.claudecodeplus.ui.models.ToolCallStatus
import com.claudecodeplus.ui.models.ToolResult
import com.claudecodeplus.ui.jewel.components.tools.*
import com.claudecodeplus.ui.jewel.components.tools.output.*
import com.claudecodeplus.ui.jewel.components.tools.EnhancedTodoDisplay
import com.claudecodeplus.ui.jewel.components.tools.TypedToolCallDisplay
import com.claudecodeplus.sdk.types.*
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.*
import org.jetbrains.jewel.ui.component.styling.TooltipStyle
import org.jetbrains.jewel.ui.theme.tooltipStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.delay
import com.claudecodeplus.ui.services.stringResource
import com.claudecodeplus.ui.services.formatStringResource
import com.claudecodeplus.ui.services.StringResources
import kotlinx.serialization.json.*
import com.claudecodeplus.ui.models.ToolDisplayData
import com.claudecodeplus.ui.models.ToolResultEntry
import com.claudecodeplus.ui.models.TodoItemData
import com.claudecodeplus.sdk.types.TodoWriteToolUse

/**
 * 紧凑的工具调用显示组件
 * 默认单行显示，点击展开详情
 * 已简化：移除复杂的固定显示逻辑，直接控制展开高度
 */
@Composable
fun CompactToolCallDisplay(
    toolCalls: List<ToolCall>,
    modifier: Modifier = Modifier,
    ideIntegration: com.claudecodeplus.ui.services.IdeIntegration? = null,  // IDE 集成接口
    expandedTools: Map<String, Boolean?> = emptyMap(),  // 外部传入的展开状态
    onExpandedChange: ((String, Boolean) -> Unit)? = null
) {

    // 简化的普通显示模式 - 移除复杂的固定显示逻辑
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        toolCalls.forEach { toolCall ->
            CompactToolCallItem(
                toolCall = toolCall,
                ideIntegration = ideIntegration,
                isExpanded = expandedTools[toolCall.id],
                onExpandedChange = onExpandedChange
            )
        }
    }
}

/**
 * 单个工具调用的紧凑显示
 */
@Composable
private fun CompactToolCallItem(
    toolCall: ToolCall,
    ideIntegration: com.claudecodeplus.ui.services.IdeIntegration? = null,
    isExpanded: Boolean? = null,  // 从外部接收展开状态
    onExpandedChange: ((String, Boolean) -> Unit)? = null
) {

    // 使用外部传入的展开状态，如果是TodoWrite则默认展开
    val defaultExpanded = when (toolCall.specificTool) {
        is TodoWriteToolUse, is TaskToolUse -> true
        else -> toolCall.name.contains("TodoWrite", ignoreCase = true) ||
            toolCall.name.contains("Task", ignoreCase = true)
    }
    val canShowInlineDetails = remember(
        toolCall.id,
        toolCall.status,
        toolCall.result,
        toolCall.specificTool
    ) {
        shouldShowToolDetails(toolCall, ideIntegration != null)
    }
    var expanded by remember(toolCall.id, isExpanded) {
        mutableStateOf(isExpanded ?: defaultExpanded)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    // 同步外部状态变化
    LaunchedEffect(isExpanded) {
        if (isExpanded != null && expanded != isExpanded) {
            expanded = isExpanded
        }
    }

    // 展开状态变化时通知上级组件
    LaunchedEffect(expanded) {
        delay(100)  // 简单防抖
        onExpandedChange?.invoke(toolCall.id, expanded)
    }

    LaunchedEffect(canShowInlineDetails, ideIntegration) {
        if (!canShowInlineDetails && ideIntegration != null && expanded) {
            expanded = false
        }
    }
    val accentColor = remember(toolCall.id, toolCall.name, toolCall.specificTool) {
        getToolAccentColor(toolCall)
    }
    val backgroundColor by animateColorAsState(
        targetValue = when {
            expanded -> accentColor.copy(alpha = 0.22f)
            isHovered -> accentColor.copy(alpha = 0.12f)
            else -> JewelTheme.globalColors.panelBackground.copy(alpha = 0.05f)
        },
        animationSpec = tween(200, easing = EaseInOut),
        label = "background_color"
    )
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val copyText = remember(toolCall) { gatherCopyText(toolCall) }
    val cardClickEnabled = canShowInlineDetails || ideIntegration == null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .hoverable(interactionSource),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(accentColor)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ToolCallHeader(
                toolCall = toolCall,
                accentColor = accentColor,
                expanded = expanded,
                canToggle = cardClickEnabled,
                canShowInlineDetails = canShowInlineDetails,
                onToggle = {
                    val handled = ideIntegration?.let {
                        try {
                            it.handleToolClick(toolCall)
                        } catch (_: Exception) {
                            false
                        }
                    } ?: false
                    if (!handled && cardClickEnabled) {
                        expanded = !expanded
                    }
                },
                onIdeAction = {
                    ideIntegration?.handleToolClick(toolCall)
                },
                copyText = copyText,
                onCopy = {
                    if (copyText.isNotBlank()) {
                        clipboardManager.setText(AnnotatedString(copyText))
                    }
                }
            )

            if (expanded && (canShowInlineDetails || ideIntegration == null)) {
                Spacer(modifier = Modifier.height(8.dp))
                ToolCallDetails(
                    toolCall = toolCall,
                    ideIntegration = ideIntegration,
                    accentColor = accentColor
                )
            }
        }
    }
}

/**
 * 工具调用的详细信息
 */
@Composable
private fun ToolCallDetails(
    toolCall: ToolCall,
    ideIntegration: com.claudecodeplus.ui.services.IdeIntegration?,
    accentColor: Color
) {
    if (!shouldShowToolDetails(toolCall)) {
        if (ideIntegration == null) {
            GenericToolDisplay(toolCall, showDetails = true)
        }
        return
    }

    val maxExpandHeight = 300.dp
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(JewelTheme.globalColors.panelBackground.copy(alpha = 0.05f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxExpandHeight)
        ) {
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RenderToolStatus(toolCall)

                    toolCall.displayData?.let {
                        RenderToolDisplayData(it, toolCall, ideIntegration, accentColor)
                    }

                    RenderToolResults(toolCall)
                }
            }
        }
    }
}

@Composable
private fun RenderToolStatus(toolCall: ToolCall) {
    when (toolCall.status) {
        ToolCallStatus.RUNNING, ToolCallStatus.WAITING_RESULT -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.claudecodeplus.ui.jewel.components.tools.JumpingDots()
                Text(
                    text = "工具执行中...",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                    )
                )
            }
        }
        ToolCallStatus.PENDING -> {
            Text(
                text = "等待执行...",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                )
            )
        }
        ToolCallStatus.CANCELLED -> {
            Text(
                text = "工具执行已取消",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                )
            )
        }
        ToolCallStatus.FAILED -> {
            if (toolCall.resultEntries.isEmpty() && toolCall.result == null) {
                Text(
                    text = "工具执行失败",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = Color(0xFFFF6B6B)
                    )
                )
            }
        }
        else -> Unit
    }
}

@Composable
private fun RenderToolDisplayData(
    displayData: ToolDisplayData,
    toolCall: ToolCall,
    ideIntegration: com.claudecodeplus.ui.services.IdeIntegration?,
    accentColor: Color
) {
    val textStyle = JewelTheme.defaultTextStyle.copy(fontSize = 11.sp)

    when (displayData) {
        is ToolDisplayData.FileRead -> {
            Text(text = "文件: ${displayData.filePath}", style = textStyle)
            val startLine = displayData.offset?.let { it + 1 }
            displayData.limit?.let {
                Text(
                    text = "范围: ${startLine ?: "?"} 行起, 共 $it 行",
                    style = textStyle
                )
            }
            if (ideIntegration?.isSupported() == true) {
                ToolActionLink("在 IDE 中打开", accentColor) {
                    ideIntegration.openFile(displayData.filePath, startLine, 1)
                }
            }
        }
        is ToolDisplayData.FileWrite -> {
            Text(text = "写入文件: ${displayData.filePath}", style = textStyle)
            Text(text = "内容长度: ${displayData.contentLength}", style = textStyle)
            if (ideIntegration?.isSupported() == true) {
                ToolActionLink("在 IDE 中查看", accentColor) {
                    ideIntegration.openFile(displayData.filePath)
                }
            }
        }
        is ToolDisplayData.FileEdit -> {
            Text(text = "编辑文件: ${displayData.filePath}", style = textStyle)
            Text(
                text = "替换模式: ${if (displayData.replaceAll) "全局" else "单次"}",
                style = textStyle
            )
            if (ideIntegration?.isSupported() == true) {
                ToolActionLink("在 IDE 中查看差异", accentColor) {
                    ideIntegration.showDiff(
                        displayData.filePath,
                        displayData.oldContent,
                        displayData.newContent
                    )
                }
            }
        }
        is ToolDisplayData.MultiEdit -> {
            Text(text = "多处编辑: ${displayData.filePath}", style = textStyle)
            Text(text = "编辑数量: ${displayData.edits.size}", style = textStyle)
            displayData.edits.forEachIndexed { index, edit ->
                Text(
                    text = "#${index + 1}: ${edit.oldString.take(60)} → ${edit.newString.take(60)}",
                    style = textStyle.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            if (ideIntegration?.isSupported() == true) {
                ToolActionLink("在 IDE 中查看文件", accentColor) {
                    ideIntegration.openFile(displayData.filePath)
                }
            }
        }
        is ToolDisplayData.TodoBoard -> {
            val todos = displayData.todos.map {
                TodoWriteToolUse.TodoItem(
                    content = it.content,
                    status = it.status,
                    activeForm = it.activeForm ?: it.content
                )
            }
            EnhancedTodoDisplay(todos = todos, modifier = Modifier.fillMaxWidth())
        }
        is ToolDisplayData.Command -> {
            Text(text = "命令: ${displayData.command}", style = textStyle.copy(fontFamily = FontFamily.Monospace))
            displayData.description?.let {
                Text(text = "描述: $it", style = textStyle)
            }
        }
        is ToolDisplayData.FileSearch -> {
            Text(text = "搜索模式: ${displayData.pattern}", style = textStyle)
            displayData.root?.let { Text(text = "根目录: $it", style = textStyle) }
        }
        is ToolDisplayData.WebRequest -> {
            Text(text = "URL: ${displayData.url}", style = textStyle)
            displayData.prompt?.let { Text(text = "Prompt: $it", style = textStyle) }
        }
    }
}

@Composable
private fun RenderToolResults(toolCall: ToolCall) {
    val entries = toolCall.resultEntries
    if (toolCall.displayData is ToolDisplayData.TodoBoard) {
        // TodoWrite 工具的详细信息已经在任务列表中展示，无需额外结果块
        return
    }
    if (entries.isNotEmpty()) {
        entries.forEachIndexed { index, entry ->
            val header = if (entry.isError) "结果 #${index + 1}（错误）" else "结果 #${index + 1}"
            Text(
                text = header,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (entry.isError) Color(0xFFFF6B6B) else JewelTheme.globalColors.text.normal
                )
            )
            val body = formatRawContent(entry.rawContent)
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.85f)
                    )
                )
            }
        }
    } else {
        toolCall.result?.let { RenderToolResultSummary(it) }
    }
}

@Composable
private fun RenderToolResultSummary(result: ToolResult) {
    when (result) {
        is ToolResult.Success -> {
            Text(
                text = result.output,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.85f)
                )
            )
        }
        is ToolResult.Failure -> {
            Text(
                text = result.error,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        is ToolResult.FileReadResult -> {
            Text(
                text = result.content,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.85f)
                )
            )
        }
        is ToolResult.FileEditResult -> {
            Text(
                text = "旧内容:\n${result.oldContent}",
                style = JewelTheme.defaultTextStyle.copy(fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                color = Color(0xFFFF6B6B)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "新内容:\n${result.newContent}",
                style = JewelTheme.defaultTextStyle.copy(fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                color = Color(0xFF4CAF50)
            )
        }
        is ToolResult.CommandResult -> {
            Text(
                text = result.output,
                style = JewelTheme.defaultTextStyle.copy(fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            )
        }
        is ToolResult.FileSearchResult -> {
            result.files.forEach { file ->
                Text(
                    text = "${file.path}",
                    style = JewelTheme.defaultTextStyle.copy(fontSize = 11.sp)
                )
            }
        }
    }
}

@Composable
private fun ToolActionLink(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        style = JewelTheme.defaultTextStyle.copy(
            fontSize = 11.sp,
            color = color,
            fontWeight = FontWeight.Medium
        ),
        modifier = Modifier
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun ToolCallHeader(
    toolCall: ToolCall,
    accentColor: Color,
    expanded: Boolean,
    canToggle: Boolean,
    canShowInlineDetails: Boolean,
    onToggle: () -> Unit,
    onIdeAction: (() -> Unit)?,
    copyText: String,
    onCopy: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .clickable(
                enabled = canToggle || onIdeAction != null,
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToolTypeBadge(label = getToolIcon(toolCall), accentColor = accentColor)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = getInlineToolDisplay(toolCall),
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = JewelTheme.globalColors.text.normal
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            toolCall.displayName.takeIf { it.isNotBlank() }?.let { name ->
                if (!name.equals(toolCall.name, ignoreCase = true)) {
                    Text(
                        text = name,
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 10.sp,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.65f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        StatusBadge(toolCall.status)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (copyText.isNotBlank()) {
                HeaderActionButton(label = "Copy", accentColor = accentColor, onClick = onCopy)
            }
            onIdeAction?.let {
                HeaderActionButton(label = "IDE", accentColor = accentColor, onClick = it)
            }
            if (canToggle) {
                Text(
                    text = if (expanded) "▾" else "▸",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                    )
                )
            } else if (!canShowInlineDetails) {
                Text(
                    text = "↗",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                    )
                )
            }
        }
    }
}

@Composable
private fun ToolTypeBadge(label: String, accentColor: Color) {
    Text(
        text = label,
        style = JewelTheme.defaultTextStyle.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accentColor.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun StatusBadge(status: ToolCallStatus) {
    val (label, color) = when (status) {
        ToolCallStatus.PENDING -> "待" to Color(0xFF8E8E93)
        ToolCallStatus.RUNNING, ToolCallStatus.WAITING_RESULT -> "执行" to Color(0xFF0A84FF)
        ToolCallStatus.SUCCESS -> "成功" to Color(0xFF30D158)
        ToolCallStatus.FAILED -> "失败" to Color(0xFFFF453A)
        ToolCallStatus.CANCELLED -> "取消" to Color(0xFFFF9F0A)
    }
    Text(
        text = label,
        style = JewelTheme.defaultTextStyle.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun HeaderActionButton(label: String, accentColor: Color, onClick: () -> Unit) {
    Text(
        text = label,
        style = JewelTheme.defaultTextStyle.copy(
            fontSize = 11.sp,
            color = accentColor,
            fontWeight = FontWeight.Medium
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

private fun gatherCopyText(toolCall: ToolCall): String {
    extractTodoItemsForCopy(toolCall)?.let { todoItems ->
        if (todoItems.isNotEmpty()) {
            val completed = todoItems.count { it.status.equals("completed", ignoreCase = true) }
            return buildString {
                appendLine("TodoWrite (${todoItems.size} tasks)")
                appendLine("$completed/${todoItems.size} completed")
                todoItems.forEachIndexed { index, item ->
                    append(index + 1)
                    append(". ")
                    append(item.content)
                    append(" [")
                    append(
                        when (item.status.lowercase()) {
                            "completed" -> "completed"
                            "in_progress" -> "in_progress"
                            "pending" -> "pending"
                            else -> item.status
                        }
                    )
                    append("]")
                    item.activeForm?.takeIf { it.isNotBlank() && !it.equals(item.content, ignoreCase = true) }?.let { detail ->
                        append(" — ")
                        append(detail)
                    }
                    appendLine()
                }
            }.trimEnd()
        }
    }

    val entries = toolCall.resultEntries
    if (entries.isNotEmpty()) {
        return entries.joinToString(separator = "\n\n") { entry ->
            val header = if (entry.isError) "[Error]" else "[Result]"
            val body = formatRawContent(entry.rawContent)
            "$header\n$body"
        }
    }

    val result = toolCall.result ?: return ""
    return when (result) {
        is ToolResult.Success -> result.output
        is ToolResult.Failure -> result.error
        is ToolResult.FileReadResult -> result.content
        is ToolResult.FileEditResult -> "旧内容:\n${result.oldContent}\n\n新内容:\n${result.newContent}"
        is ToolResult.CommandResult -> result.output
        is ToolResult.FileSearchResult -> result.files.joinToString("\n") { it.path }
    }
}

private data class TodoCopyItem(
    val content: String,
    val status: String,
    val activeForm: String?
)

private fun extractTodoItemsForCopy(toolCall: ToolCall): List<TodoCopyItem>? {
    when (val specific = toolCall.specificTool) {
        is TodoWriteToolUse -> {
            return specific.todos.map {
                TodoCopyItem(
                    content = it.content,
                    status = it.status,
                    activeForm = it.activeForm
                )
            }
        }
        else -> Unit
    }

    when (val data = toolCall.displayData) {
        is ToolDisplayData.TodoBoard -> {
            return data.todos.map {
                TodoCopyItem(
                    content = it.content,
                    status = it.status,
                    activeForm = it.activeForm
                )
            }
        }
        else -> Unit
    }

    val todosParam = toolCall.parameters["todos"] ?: return null
    return when (todosParam) {
        is List<*> -> todosParam.mapNotNull { item ->
            when (item) {
                is Map<*, *> -> TodoCopyItem(
                    content = item["content"]?.toString() ?: return@mapNotNull null,
                    status = item["status"]?.toString() ?: "pending",
                    activeForm = item["activeForm"]?.toString()
                )
                is TodoWriteToolUse.TodoItem -> TodoCopyItem(
                    content = item.content,
                    status = item.status,
                    activeForm = item.activeForm
                )
                else -> TodoCopyItem(
                    content = item?.toString() ?: return@mapNotNull null,
                    status = "pending",
                    activeForm = null
                )
            }
        }
        is String -> runCatching {
            val json = Json { ignoreUnknownKeys = true }
            json.parseToJsonElement(todosParam).jsonArray.mapNotNull { element ->
                if (element is JsonObject) {
                    TodoCopyItem(
                        content = element["content"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                        status = element["status"]?.jsonPrimitive?.content ?: "pending",
                        activeForm = element["activeForm"]?.jsonPrimitive?.content
                    )
                } else null
            }
        }.getOrNull()
        else -> null
    }
}

private fun formatRawContent(raw: Any?): String = when (raw) {
    null -> ""
    is String -> raw
    is Number, is Boolean -> raw.toString()
    is JsonElement -> when (raw) {
        is JsonNull -> ""
        is JsonPrimitive -> raw.content
        is JsonArray -> raw.joinToString(separator = "\n") { formatRawContent(it) }
        is JsonObject -> raw.entries.joinToString(separator = "\n") { "${it.key}: ${formatRawContent(it.value)}" }
    }
    is Map<*, *> -> raw.entries.joinToString(separator = "\n") { (key, value) -> "${key}: ${formatRawContent(value)}" }
    is List<*> -> raw.joinToString(separator = "\n") { formatRawContent(it) }
    else -> raw.toString()
}

private fun getToolAccentColor(toolCall: ToolCall): Color {
    val name = toolCall.name.lowercase()
    return when {
        name.contains("read") || name.contains("write") || name.contains("edit") || name.contains("multi") -> Color(0xFF4A90E2)
        name.contains("bash") || name.contains("shell") || name.contains("command") -> Color(0xFF30D158)
        name.contains("todo") || name.contains("task") -> Color(0xFFFFA000)
        name.contains("web") || name.contains("http") -> Color(0xFF26A69A)
        name.contains("glob") || name.contains("grep") -> Color(0xFF9C27B0)
        else -> Color(0xFF6E6EFF)
    }
}

/**
 * 判断是否需要显示工具的详细结果
 * 修复：确保所有状态的工具都可以展开显示
 */


/**
 * 获取工具图标字符串，用于紧凑视图左侧的短标签
 */
private fun getToolIcon(toolCall: ToolCall): String {
    return when (val tool = toolCall.specificTool) {
        is TodoWriteToolUse -> "TODO"
        is TaskToolUse -> "TASK"
        is ReadToolUse -> "READ"
        is WriteToolUse -> "WRITE"
        is EditToolUse -> "EDIT"
        is MultiEditToolUse -> "MULTI"
        is BashToolUse -> "BASH"
        is BashOutputToolUse -> "OUT"
        is KillShellToolUse -> "KILL"
        is ExitPlanModeToolUse -> "PLAN"
        is GlobToolUse -> "GLOB"
        is GrepToolUse -> "GREP"
        is WebFetchToolUse -> "WEB"
        is WebSearchToolUse -> "SRCH"
        is ListMcpResourcesToolUse -> "MCP"
        is ReadMcpResourceToolUse -> "MCP"
        is McpToolUse -> "MCP"
        is NotebookEditToolUse -> "NOTE"
        is UnknownToolUse -> "GEN"
        else -> {
            val fallback = toolCall.name.trim().take(4).uppercase()
            if (fallback.isNotEmpty()) fallback else "TOOL"
        }
    }
}

/**
 * 工具显示信息
 */
private data class ToolDisplayInfo(
    val briefValue: String = "",
    val fullPath: String = ""
)

/**
 * 获取工具的内联显示格式，例如：LS ./desktop
 * ?? 核心改进：使用instanceof检查具体工具类型，避免字符串匹配
 */
private fun getInlineToolDisplay(toolCall: ToolCall): String {
    toolCall.displayData?.let { data ->
        return when (data) {
            is ToolDisplayData.FileRead -> "Read: ${data.filePath.substringAfterLast('/') .substringAfterLast('\\')}"
            is ToolDisplayData.FileWrite -> "Write: ${data.filePath.substringAfterLast('/') .substringAfterLast('\\')}"
            is ToolDisplayData.FileEdit -> "Edit: ${data.filePath.substringAfterLast('/') .substringAfterLast('\\')}"
            is ToolDisplayData.MultiEdit -> "MultiEdit: ${data.filePath.substringAfterLast('/') .substringAfterLast('\\')}"
            is ToolDisplayData.TodoBoard -> "TodoWrite: ${data.todos.size} tasks"
            is ToolDisplayData.Command -> "Bash: ${data.command.take(22).let { if (data.command.length > 25) "$it..." else it }}"
            is ToolDisplayData.FileSearch -> "Search: ${data.pattern}"
            is ToolDisplayData.WebRequest -> "Web: ${data.url.removePrefix("https://").removePrefix("http://").substringBefore("/")}"
        }
    }

    toolCall.specificTool?.let { specificTool ->
        return when (specificTool) {
            is com.claudecodeplus.sdk.types.ReadToolUse -> {
                val fileName = specificTool.filePath.substringAfterLast('/').substringAfterLast('\\')
                "Read: $fileName"
            }
            is com.claudecodeplus.sdk.types.WriteToolUse -> {
                val fileName = specificTool.filePath.substringAfterLast('/').substringAfterLast('\\')
                "Write: $fileName"
            }
            is com.claudecodeplus.sdk.types.EditToolUse -> {
                val fileName = specificTool.filePath.substringAfterLast('/').substringAfterLast('\\')
                "Edit: $fileName"
            }
            is com.claudecodeplus.sdk.types.MultiEditToolUse -> {
                val fileName = specificTool.filePath.substringAfterLast('/').substringAfterLast('\\')
                "MultiEdit: $fileName (${specificTool.edits.size} changes)"
            }
            is com.claudecodeplus.sdk.types.BashToolUse -> {
                val command = specificTool.command
                val compact = if (command.length > 25) command.take(22) + "..." else command
                "Bash: $compact"
            }
            is com.claudecodeplus.sdk.types.GlobToolUse -> "Glob: ${specificTool.pattern}"
            is com.claudecodeplus.sdk.types.GrepToolUse -> {
                val searchTerm = if (specificTool.pattern.length > 20) {
                    specificTool.pattern.take(17) + "..."
                } else {
                    specificTool.pattern
                }
                "Grep: $searchTerm"
            }
            is com.claudecodeplus.sdk.types.WebFetchToolUse -> {
                val domain = specificTool.url
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .substringBefore("/")
                "WebFetch: $domain"
            }
            is com.claudecodeplus.sdk.types.WebSearchToolUse -> {
                val query = if (specificTool.query.length > 20) {
                    specificTool.query.take(17) + "..."
                } else {
                    specificTool.query
                }
                "WebSearch: $query"
            }
            is com.claudecodeplus.sdk.types.TodoWriteToolUse -> "${specificTool.todos.size} tasks"
            is com.claudecodeplus.sdk.types.TaskToolUse -> {
                val description = specificTool.description
                val shortDesc = if (description.length > 20) description.take(17) + "..." else description
                "Task: $shortDesc"
            }
            is com.claudecodeplus.sdk.types.NotebookEditToolUse -> {
                val fileName = specificTool.notebookPath.substringAfterLast('/').substringAfterLast('\\')
                "NotebookEdit: $fileName"
            }
            is com.claudecodeplus.sdk.types.McpToolUse -> "${specificTool.serverName}.${specificTool.functionName}"
            else -> toolCall.name
        }
    }

    val toolName = toolCall.name
    val primaryParam = getPrimaryParamValue(toolCall)

    return when {
        isSingleParamTool(toolName) && primaryParam != null -> {
            when {
                toolName.contains("Read", ignoreCase = true) ||
                    toolName.contains("Write", ignoreCase = true) ||
                    toolName.contains("LS", ignoreCase = true) -> {
                    val fileName = primaryParam.substringAfterLast('/').substringAfterLast('\\')
                    "$toolName: $fileName"
                }
                toolName.contains("Web", ignoreCase = true) -> {
                    val domain = primaryParam
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .substringBefore("/")
                    "$toolName: $domain"
                }
                toolName.contains("Bash", ignoreCase = true) -> {
                    val command = if (primaryParam.length > 25) primaryParam.take(22) + "..." else primaryParam
                    "$toolName: $command"
                }
                toolName.contains("Grep", ignoreCase = true) ||
                    toolName.contains("Search", ignoreCase = true) -> {
                    val term = if (primaryParam.length > 20) primaryParam.take(17) + "..." else primaryParam
                    "$toolName: $term"
                }
                else -> "$toolName: $primaryParam"
            }
        }
        primaryParam != null -> {
            val displayParam = if (primaryParam.length > 25) primaryParam.take(22) + "..." else primaryParam
            "$toolName: $displayParam"
        }
        else -> toolName
    }
}

/**
 * 获取参数摘要（用于多参数工具的第二行显示）
 */
private fun getParameterSummary(toolCall: ToolCall): String {
    if (toolCall.parameters.size <= 1) return ""
    
    
    // 回退到原有的基于名称匹配的逻辑（兼容性）
    return when {
        // MCP工具显示服务器名称
        toolCall.name.startsWith("mcp__", ignoreCase = true) -> {
            val serverName = toolCall.name.substringAfter("mcp__").substringBefore("__")
            "via $serverName"
        }
        // Edit工具显示编辑数量（回退逻辑）
        toolCall.name.contains("Edit", ignoreCase = true) -> {
            val editsCount = toolCall.parameters["edits"]?.let {
                if (it is List<*>) it.size else 1
            } ?: 1
            formatStringResource(StringResources.EDIT_CHANGES, editsCount)
        }
        // Search/Grep工具显示搜索范围（回退逻辑）
        toolCall.name.contains("Search", ignoreCase = true) ||
        toolCall.name.contains("Grep", ignoreCase = true) -> {
            val glob = toolCall.parameters["glob"]?.toString()
            val type = toolCall.parameters["type"]?.toString()
            when {
                glob != null -> "in $glob"
                type != null -> ".$type files"
                else -> formatStringResource(StringResources.PARAMETERS_COUNT, toolCall.parameters.size - 1)
            }
        }
        // Glob工具显示匹配模式（回退逻辑）
        toolCall.name.contains("Glob", ignoreCase = true) -> {
            val pattern = toolCall.parameters["pattern"]?.toString()
            if (pattern != null) "pattern: $pattern" else "${toolCall.parameters.size} 个参数"
        }
        // 其他工具显示参数数量
        else -> "${toolCall.parameters.size} 个参数"
    }
}

/**
 * 获取工具的显示信息
 */
private fun getToolDisplayInfo(toolCall: ToolCall): ToolDisplayInfo {
    // 对于单参数工具
    if (isSingleParamTool(toolCall.name)) {
        val paramValue = getPrimaryParamValue(toolCall)
        if (paramValue != null) {
            return when {
                // 文件路径类工具
                toolCall.name.contains("Read", ignoreCase = true) ||
                toolCall.name.contains("Write", ignoreCase = true) ||
                toolCall.name.contains("LS", ignoreCase = true) -> {
                    val fileName = paramValue.substringAfterLast('/').substringAfterLast('\\')
                    ToolDisplayInfo(
                        briefValue = fileName,
                        fullPath = paramValue
                    )
                }
                // URL类工具
                toolCall.name.contains("Web", ignoreCase = true) -> {
                    val domain = paramValue
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .substringBefore("/")
                    ToolDisplayInfo(
                        briefValue = domain,
                        fullPath = paramValue
                    )
                }
                // 其他单参数工具
                else -> ToolDisplayInfo(
                    briefValue = if (paramValue.length > 40) {
                        paramValue.take(37) + "..."
                    } else {
                        paramValue
                    }
                )
            }
        }
    }
    
    // 对于多参数工具，使用摘要格式
    val briefInfo = formatToolBriefInfo(toolCall)
    return ToolDisplayInfo(briefValue = briefInfo)
}

/**
 * 格式化参数显示
 */
private fun formatParameters(parameters: Map<String, Any>): String {
    return parameters.entries.joinToString("\n") { (key, value) ->
        "$key: ${formatValue(value)}"
    }
}

private fun formatValue(value: Any?): String {
    return when (value) {
        is String -> if (value.length > 80) "\"${value.take(80)}...\"" else "\"$value\""
        is List<*> -> "[${value.size} items]"
        is Map<*, *> -> "{${value.size} entries}"
        null -> "null"
        else -> value.toString()
    }
}

/**
 * Glob 文件匹配结果显示
 */
@Composable
private fun FileMatchResultDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            val output = result.output
            val lines = output.split('\n').filter { it.isNotBlank() }
            
            if (lines.isEmpty()) {
                Text(
                    text = "?? 未找到匹配的文件",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                    )
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = formatStringResource(StringResources.FILES_FOUND, lines.size),
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    
                    Column(
                        modifier = Modifier
                            .heightIn(max = 120.dp)  // 减少最大高度
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        lines.take(20).forEach { filePath ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Copy",
                                    style = JewelTheme.defaultTextStyle.copy(fontSize = 10.sp)
                                )
                                Text(
                                    text = filePath.substringAfterLast('/').ifEmpty { filePath },
                                    style = JewelTheme.defaultTextStyle.copy(
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = JewelTheme.globalColors.text.normal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        
                        if (lines.size > 20) {
                            Text(
                                text = formatStringResource(StringResources.FILES_MORE, lines.size - 20),
                                style = JewelTheme.defaultTextStyle.copy(
                                    fontSize = 10.sp,
                                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                }
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = "? ${result.error}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * 搜索结果显示（Grep/Search）
 */
@Composable
private fun SearchResultDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            val output = result.output
            val lines = output.split('\n').filter { it.isNotBlank() }
            
            if (lines.isEmpty()) {
                Text(
                    text = "?? 未找到匹配的内容",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                    )
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // 搜索统计
                    val pattern = toolCall.parameters["pattern"]?.toString() ?: ""
                    Text(
                        text = formatStringResource(StringResources.SEARCH_RESULTS, pattern, lines.size),
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    
                    // 搜索结果列表
                    Column(
                        modifier = Modifier
                            .heightIn(max = 140.dp)  // 减少最大高度
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        lines.take(15).forEach { line ->
                            val parts = line.split(':', limit = 3)
                            if (parts.size >= 2) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 1.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    // 文件名
                                    Text(
                                        text = parts[0].substringAfterLast('/'),
                                        style = JewelTheme.defaultTextStyle.copy(
                                            fontSize = 10.sp,
                                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f),
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier.width(120.dp)
                                    )
                                    
                                    // 行号
                                    if (parts.size >= 3) {
                                        Text(
                                            text = parts[1],
                                            style = JewelTheme.defaultTextStyle.copy(
                                                fontSize = 10.sp,
                                                color = JewelTheme.globalColors.text.normal.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier.width(40.dp)
                                        )
                                        
                                        // 匹配内容
                                        Text(
                                            text = parts[2].trim(),
                                            style = JewelTheme.defaultTextStyle.copy(
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = JewelTheme.globalColors.text.normal
                                            ),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = parts[1],
                                            style = JewelTheme.defaultTextStyle.copy(
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = JewelTheme.globalColors.text.normal
                                            ),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        
                        if (lines.size > 15) {
                            Text(
                                text = formatStringResource(StringResources.SEARCH_MORE, lines.size - 15),
                                style = JewelTheme.defaultTextStyle.copy(
                                    fontSize = 10.sp,
                                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                }
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = "? ${result.error}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * 网页内容显示（WebFetch）
 */
@Composable
private fun WebContentDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            val url = toolCall.parameters["url"]?.toString() ?: ""
            val content = result.output
            
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // URL 标题
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Copy",
                        style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
                    )
                    Text(
                        text = url.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                
                // 内容摘要
                Text(
                    text = if (content.length > 400) content.take(397) + "..." else content,  // 减少字符数
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 11.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f),
                        lineHeight = 15.sp  // 减少行高
                    ),
                    modifier = Modifier
                        .heightIn(max = 100.dp)  // 减少最大高度
                        .verticalScroll(rememberScrollState())
                )
                
                // 内容统计
                Text(
                    text = formatStringResource(StringResources.CONTENT_LENGTH, content.length),
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 10.sp,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.5f)
                    )
                )
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = "? ${result.error}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * 子任务处理显示（Task）
 */
@Composable
private fun SubTaskDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            val output = result.output
            val description = toolCall.parameters["description"]?.toString() ?: "执行任务"
            
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "?? $description",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                
                Text(
                    text = if (output.length > 250) output.take(247) + "..." else output,
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                    ),
                    modifier = Modifier
                        .heightIn(max = 100.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = formatStringResource(StringResources.TASK_EXECUTION_FAILED, result.error),
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * Jupyter 操作显示（NotebookEdit）
 */
@Composable
private fun NotebookOperationDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            val notebookPath = toolCall.parameters["notebook_path"]?.toString() ?: ""
            val cellNumber = toolCall.parameters["cell_number"]?.toString()
            val editMode = toolCall.parameters["edit_mode"]?.toString() ?: "replace"
            
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 操作标题
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Copy",
                        style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
                    )
                    Text(
                        text = "${editMode.uppercase()} ${notebookPath.substringAfterLast('/')}",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                
                // 单元格信息
                if (cellNumber != null) {
                    Text(
                        text = "Cell: $cellNumber",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 11.sp,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                        )
                    )
                }
                
                // 操作结果
                val output = result.output
                if (output.isNotEmpty()) {
                    Text(
                        text = if (output.length > 200) output.take(197) + "..." else output,
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                        ),
                        modifier = Modifier
                            .heightIn(max = 80.dp)
                            .verticalScroll(rememberScrollState())
                    )
                } else {
                    Text(
                        text = "? 操作完成",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 11.sp,
                            color = Color(0xFF4CAF50)
                        )
                    )
                }
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = formatStringResource(StringResources.NOTEBOOK_OPERATION_FAILED, result.error),
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * MCP 工具统一显示
 */
@Composable
private fun MCPToolDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            val toolName = toolCall.name
            val serverName = toolName.substringAfter("mcp__").substringBefore("__")
            val functionName = toolName.substringAfterLast("__")
            
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // MCP 工具标题
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Copy",
                        style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
                    )
                    Text(
                        text = "$serverName.$functionName",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                
                // 主要参数
                val mainParams = toolCall.parameters.entries.take(2)
                if (mainParams.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        mainParams.forEach { (key, value) ->
                            Text(
                                text = "$key: ${formatValue(value)}",
                                style = JewelTheme.defaultTextStyle.copy(
                                    fontSize = 10.sp,
                                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                                )
                            )
                        }
                    }
                }
                
                // 结果摘要
                val output = result.output
                Text(
                    text = if (output.length > 200) output.take(197) + "..." else output,
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                    ),
                    modifier = Modifier
                        .heightIn(max = 100.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = formatStringResource(StringResources.MCP_TOOL_FAILED, result.error),
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * 格式化时间长度
 */
private fun formatDuration(millis: Long): String {
    return when {
        millis < 1000 -> "${millis}ms"
        millis < 60000 -> "${millis / 1000}.${(millis % 1000) / 100}s"
        else -> "${millis / 60000}m ${(millis % 60000) / 1000}s"
    }
}

/**
 * 格式化字节数
 */
private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> "${bytes / (1024 * 1024)} MB"
    }
}

/**
 * 根据工具类型格式化结果展示
 */
@Composable
private fun formatToolResult(toolCall: ToolCall) {
    // ?? TodoWrite特殊处理：永远显示input.todos，与result无关
    if (toolCall.name.contains("TodoWrite", ignoreCase = true)) {
        // 优先使用specificTool
        if (toolCall.specificTool is TodoWriteToolUse) {
            val todoTool = toolCall.specificTool as TodoWriteToolUse
            // logD("[CompactToolCallDisplay] ?? 使用specificTool路由到EnhancedTodoDisplay: 任务数量=${todoTool.todos.size}")
            EnhancedTodoDisplay(todos = todoTool.todos)
            return
        }

        // 回退：从parameters中提取todos
        val todosParam = toolCall.parameters["todos"]
        if (todosParam != null) {
            // logD("[CompactToolCallDisplay] ?? 使用parameters回退到EnhancedTodoDisplay")
            EnhancedTodoDisplay(toolCall = toolCall)  // 传递整个toolCall，让组件自己解析
            return
        }

        // 最后回退：显示简单状态
    //         logD("[CompactToolCallDisplay] ?? TodoWrite工具无法找到todos数据")
        Text(
            text = "? 任务列表已更新",
            style = JewelTheme.defaultTextStyle.copy(
                fontSize = 12.sp,
                color = Color(0xFF4CAF50)
            )
        )
        return
    }

    when {
        // Edit/MultiEdit 使用 Diff 展示
        toolCall.name.contains("Edit", ignoreCase = true) -> {
            DiffResultDisplay(toolCall)
        }

        // Read/Write 使用内容预览
        toolCall.name.contains("Read", ignoreCase = true) ||
        toolCall.name.contains("Write", ignoreCase = true) -> {
            FileContentPreview(toolCall)
        }

        // LS 使用文件列表展示
        toolCall.name.contains("LS", ignoreCase = true) -> {
            FileListDisplay(toolCall)
        }
        
        // Bash 命令使用命令结果展示
        toolCall.name.contains("Bash", ignoreCase = true) -> {
            CommandResultDisplay(toolCall)
        }

        // Glob 文件匹配结果展示
        toolCall.name.contains("Glob", ignoreCase = true) -> {
            FileMatchResultDisplay(toolCall)
        }
        
        // Grep/Search 搜索结果展示
        toolCall.name.contains("Grep", ignoreCase = true) ||
        toolCall.name.contains("Search", ignoreCase = true) -> {
            SearchResultDisplay(toolCall)
        }
        
        // WebFetch 网页内容展示
        toolCall.name.contains("WebFetch", ignoreCase = true) -> {
            WebContentDisplay(toolCall)
        }
        
        // Task 子任务处理展示
        toolCall.name.contains("Task", ignoreCase = true) -> {
            SubTaskDisplay(toolCall)
        }
        
        // NotebookEdit Jupyter 操作展示
        toolCall.name.contains("NotebookEdit", ignoreCase = true) -> {
            NotebookOperationDisplay(toolCall)
        }
        
        // MCP 工具统一展示（以 mcp__ 开头）
        toolCall.name.startsWith("mcp__", ignoreCase = true) -> {
            MCPToolDisplay(toolCall)
        }
        
        // 其他工具使用默认展示
        else -> {
            DefaultResultDisplay(toolCall)
        }
    }
}

/**
 * 通用的工具结果显示组件
 * @param toolCall 工具调用信息
 * @param limitHeight 是否限制高度
 * @param maxHeight 最大高度（仅在 limitHeight = true 时生效）
 */
@Composable
private fun ToolResultContent(
    toolCall: ToolCall,
    limitHeight: Boolean = false,
    maxHeight: Dp = 200.dp
) {
    val result = toolCall.result ?: return
    
    if (result is ToolResult.Success) {
        val modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(JewelTheme.globalColors.panelBackground.copy(alpha = 0.3f))
            .padding(4.dp)
            .then(
                if (limitHeight) {
                    Modifier.heightIn(max = maxHeight)
                } else {
                    Modifier
                }
            )
        
        Box(modifier = modifier) {
            val scrollState = if (limitHeight) rememberScrollState() else null
            
            Text(
                text = result.output,
                style = JewelTheme.defaultTextStyle.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                ),
                modifier = if (scrollState != null) {
                    Modifier.verticalScroll(scrollState)
                } else {
                    Modifier
                }
            )
        }
    } else if (result is ToolResult.Failure) {
        Text(
            text = "? ${result.error}",
            style = JewelTheme.defaultTextStyle.copy(
                fontSize = 12.sp,
                color = Color(0xFFFF6B6B)
            )
        )
    }
}

/**
 * 文件内容预览
 */
@Composable
private fun FileContentPreview(toolCall: ToolCall) {
    // 使用通用组件，不限制高度
    ToolResultContent(
        toolCall = toolCall,
        limitHeight = false
    )
}

/**
 * 文件列表展示
 */
@Composable
private fun FileListDisplay(toolCall: ToolCall) {
    // 使用通用组件，不限制高度
    ToolResultContent(
        toolCall = toolCall,
        limitHeight = false
    )
}

/**
 * 命令结果展示 - 使用 ANSI 终端显示
 */
@Composable
private fun CommandResultDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    // 执行结果
    when (result) {
        is ToolResult.Success -> {
            val output = result.output
            
            // 过滤掉空行，只保留有内容的行
            val cleanedOutput = output.lines()
                .filter { it.trim().isNotEmpty() }
                .joinToString("\n")
            
            // 直接使用 ANSI 终端显示输出 - 进一步减少显示行数节省空间
            AnsiOutputView(
                text = cleanedOutput,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 8,  // 进一步减少到8行
                onCopy = { copiedText ->
                    // TODO: 实现复制到剪贴板
                }
            )
        }
        is ToolResult.Failure -> {
            Text(
                text = "? ${result.error}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        else -> {}
    }
}

/**
 * 默认结果展示
 */
@Composable
private fun DefaultResultDisplay(toolCall: ToolCall) {
    val result = toolCall.result ?: return
    
    when (result) {
        is ToolResult.Success -> {
            // 对结果内容进行智能过滤和简化
            val cleanedContent = cleanToolResultContent(result.output, toolCall.name)
            
            if (cleanedContent.isNotEmpty()) {
                // 根据工具类型决定是否限制高度
                val shouldLimitHeight = shouldLimitToolHeight(toolCall)
                
                // 创建简化后的工具调用对象
                val simplifiedToolCall = toolCall.copy(
                    result = ToolResult.Success(cleanedContent)
                )
                
                ToolResultContent(
                    toolCall = simplifiedToolCall,
                    limitHeight = shouldLimitHeight,
                    maxHeight = 120.dp
                )
            } else {
                // 如果内容被完全过滤掉，显示简单的成功状态
                Text(
                    text = "? 执行成功",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 12.sp,
                        color = Color(0xFF4CAF50)
                    )
                )
            }
        }
        is ToolResult.Failure -> {
            Text(
                text = "? ${result.error}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    color = Color(0xFFFF6B6B)
                )
            )
        }
        is ToolResult.FileSearchResult -> {
            Text(
                text = "?? 找到 ${result.files.size} 个文件 (总计 ${result.totalCount})",
                style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
            )
        }
        else -> {}
    }
}

/**
 * 判断工具是否应该限制高度
 */
private fun shouldLimitToolHeight(toolCall: ToolCall): Boolean {
    return when {
        toolCall.name.contains("Grep", ignoreCase = true) -> true
        toolCall.name.contains("Glob", ignoreCase = true) -> true
        toolCall.name.contains("Read", ignoreCase = true) -> true
        toolCall.name.contains("LS", ignoreCase = true) -> true
        else -> false
    }
}

/**
 * 格式化 Tooltip 中的参数值显示
 */
private fun formatTooltipValue(value: Any?): String {
    return when (value) {
        is String -> {
            when {
                value.length > 200 -> value.take(197) + "..."
                else -> value
            }
        }
        is List<*> -> "[${value.size} items]"
        is Map<*, *> -> "{${value.size} entries}"
        null -> "null"
        else -> value.toString()
    }
}

/**
 * 清理工具结果内容，过滤技术噪音
 */
private fun cleanToolResultContent(content: String, toolName: String): String {
    if (content.isBlank()) return ""
    
    // MCP 工具统一过滤
    if (toolName.startsWith("mcp__", ignoreCase = true)) {
        return cleanMcpToolResult(content, toolName)
    }
    
    return when {
        // 文件操作工具 - 只显示关键信息
        toolName.contains("LS", ignoreCase = true) -> cleanLsOutput(content)
        toolName.contains("Read", ignoreCase = true) -> cleanReadOutput(content)
        toolName.contains("Write", ignoreCase = true) -> cleanWriteOutput(content)
        toolName.contains("Edit", ignoreCase = true) -> cleanEditOutput(content)
        
        // 系统工具 - 过滤配置和技术信息
        toolName.contains("Bash", ignoreCase = true) -> cleanBashOutput(content)
        toolName.contains("info", ignoreCase = true) -> cleanInfoOutput(content)
        
        // 其他工具保持原有内容但限制长度
        else -> if (content.length > 500) content.take(497) + "..." else content
    }
}

/**
 * 清理 MCP 工具结果 - 增强版，更精准的内容过滤
 */
private fun cleanMcpToolResult(content: String, toolName: String): String {
    val serverName = toolName.substringAfter("mcp__").substringBefore("__")
    val functionName = toolName.substringAfterLast("__")
    
    // 过滤常见的 MCP 技术输出
    return when {
        // 数据库操作结果
        serverName.contains("postgres", ignoreCase = true) -> {
            when {
                content.contains("rows affected", ignoreCase = true) -> extractRowsAffected(content)
                content.contains("SELECT", ignoreCase = true) -> {
                    val lines = content.lines().filter { it.trim().isNotEmpty() }
                    "?? 查询结果 (${lines.size} 行数据)"
                }
                content.contains("error", ignoreCase = true) -> "? 数据库操作失败"
                functionName.contains("list", ignoreCase = true) -> {
                    val count = content.lines().filter { it.trim().isNotEmpty() }.size
                    "?? 列出 $count 项"
                }
                else -> "? 数据库操作成功"
            }
        }
        
        // Redis 操作结果
        serverName.contains("redis", ignoreCase = true) -> {
            when {
                content.contains("error", ignoreCase = true) || content.contains("fail", ignoreCase = true) -> 
                    "? Redis 操作失败"
                functionName.contains("get", ignoreCase = true) && content.length > 50 ->
                    "?? 获取数据 (${content.length} 字符)"
                functionName.contains("set", ignoreCase = true) -> "?? 数据写入成功"
                functionName.contains("search", ignoreCase = true) -> {
                    val matches = content.lines().filter { it.trim().isNotEmpty() }.size
                    "?? 搜索到 $matches 项结果"
                }
                else -> "? Redis 操作成功"
            }
        }
        
        // Excel 操作结果
        serverName.contains("excel", ignoreCase = true) -> {
            when {
                functionName.contains("read", ignoreCase = true) -> {
                    if (content.contains("rows", ignoreCase = true)) {
                        "?? Excel 数据读取完成"
                    } else {
                        "?? Excel 文件读取完成"
                    }
                }
                functionName.contains("write", ignoreCase = true) -> "?? Excel 数据写入完成"
                functionName.contains("format", ignoreCase = true) -> "?? Excel 格式设置完成"
                functionName.contains("create", ignoreCase = true) -> "?? Excel 文件创建完成"
                else -> "? Excel 操作完成"
            }
        }
        
        // XMind 操作结果
        serverName.contains("xmind", ignoreCase = true) -> {
            when {
                functionName.contains("read", ignoreCase = true) -> "?? 思维导图解析完成"
                functionName.contains("search", ignoreCase = true) -> "?? 思维导图搜索完成"
                functionName.contains("extract", ignoreCase = true) -> "?? 节点提取完成"
                else -> "? XMind 操作完成"
            }
        }
        
        // Gradle 类查找结果
        serverName.contains("gradle", ignoreCase = true) -> {
            when {
                functionName.contains("find_class", ignoreCase = true) -> {
                    if (content.contains("找到", ignoreCase = true)) {
                        "?? 类查找完成"
                    } else {
                        "? 未找到指定类"
                    }
                }
                functionName.contains("get_source", ignoreCase = true) -> "?? 源码获取完成"
                else -> "? Gradle 操作完成"
            }
        }
        
        // 其他 MCP 工具的智能处理
        else -> {
            when {
                content.length > 500 -> {
                    // 长内容，智能提取摘要
                    val lines = content.lines().filter { it.trim().isNotEmpty() }
                    val dataLines = lines.filter { line ->
                        !line.contains("server", ignoreCase = true) &&
                        !line.contains("config", ignoreCase = true) &&
                        !line.contains("debug", ignoreCase = true) &&
                        line.length < 120
                    }
                    
                    if (dataLines.isNotEmpty()) {
                        "${dataLines.take(2).joinToString("\n")}\n... (${lines.size} 行数据)"
                    } else {
                        "? $functionName 执行完成 (${lines.size} 行输出)"
                    }
                }
                content.length > 100 -> {
                    // 中等长度内容，保留关键信息
                    val lines = content.lines().filter { it.trim().isNotEmpty() }.take(3)
                    lines.joinToString("\n")
                }
                else -> content // 短内容保持原样
            }
        }
    }
}

/**
 * 清理 LS 命令输出 - 增强版，更智能的分类统计
 */
private fun cleanLsOutput(content: String): String {
    val lines = content.lines().filter { it.trim().isNotEmpty() }
    
    if (lines.size <= 8) {
        return content  // 内容不多，保持原样
    }
    
    // 分析文件类型
    val directories = lines.count { line ->
        line.startsWith("d") || line.endsWith("/") || 
        (!line.contains(".") && !line.contains(" "))
    }
    val files = lines.size - directories
    
    val summary = buildString {
        append("?? ")
        if (directories > 0 && files > 0) {
            append("${directories} 个目录, ${files} 个文件")
        } else if (directories > 0) {
            append("${directories} 个目录")
        } else {
            append("${files} 个文件")
        }
    }
    
    return buildString {
        append(summary)
        append("\n")
        append(lines.take(6).joinToString("\n"))
        if (lines.size > 6) {
            append("\n... 还有 ${lines.size - 6} 项")
        }
    }
}

/**
 * 清理读文件输出 - 增强版，智能内容摘要
 */
private fun cleanReadOutput(content: String): String {
    val lines = content.lines()
    
    // 短文件内容，保持原样
    if (lines.size <= 12 && content.length <= 800) {
        return content
    }
    
    // 长文件，显示摘要信息
    val nonEmptyLines = lines.filter { it.trim().isNotEmpty() }
    val fileType = when {
        lines.any { it.trim().startsWith("{") || it.trim().startsWith("[") } -> "JSON"
        lines.any { it.trim().startsWith("<") } -> "XML/HTML"
        lines.any { it.contains("function") || it.contains("class") } -> "代码"
        lines.any { it.startsWith("#") } -> "配置"
        else -> "文本"
    }
    
    return buildString {
        append("?? $fileType 文件内容 (${lines.size} 行, ${content.length} 字符)")
        append("\n")
        append(lines.take(8).joinToString("\n"))
        if (lines.size > 8) {
            append("\n... 还有 ${lines.size - 8} 行")
        }
    }
}

/**
 * 清理写文件输出
 */
private fun cleanWriteOutput(content: String): String {
    return when {
        content.contains("successfully", ignoreCase = true) -> "? 文件写入成功"
        content.contains("created", ignoreCase = true) -> "? 文件创建成功"
        content.contains("error", ignoreCase = true) -> "? 文件操作失败"
        else -> if (content.length > 100) "? 文件操作完成" else content
    }
}

/**
 * 清理编辑文件输出
 */
private fun cleanEditOutput(content: String): String {
    return when {
        content.contains("successfully", ignoreCase = true) -> "? 文件编辑成功"
        content.contains("modified", ignoreCase = true) -> "? 文件修改完成"
        content.contains("error", ignoreCase = true) -> "? 编辑失败"
        else -> if (content.length > 100) "? 文件编辑完成" else content
    }
}

/**
 * 清理 Bash 命令输出 - 增强版，更激进的过滤
 */
private fun cleanBashOutput(content: String): String {
    val lines = content.lines().filter { it.trim().isNotEmpty() }
    
    // 对不同类型的命令输出采用不同的处理策略
    return when {
        // 文件列表类命令 (ls, find等)
        lines.any { it.contains(".") && (it.contains("/") || it.contains("\\")) } -> {
            val fileLines = lines.filter { 
                it.contains(".") && (it.contains("/") || it.contains("\\"))
            }
            if (fileLines.size > 10) {
                "?? 找到 ${fileLines.size} 个文件\n${fileLines.take(8).joinToString("\n")}\n... 还有 ${fileLines.size - 8} 个文件"
            } else {
                fileLines.joinToString("\n")
            }
        }
        
        // 统计信息类命令
        lines.any { it.contains("total") || it.contains("count") || it.contains("=") } -> {
            lines.filter { 
                it.contains("total") || it.contains("count") || 
                it.contains("=") || it.length < 50 
            }.take(5).joinToString("\n")
        }
        
        // 长输出内容，只保留关键信息
        lines.size > 15 -> {
            val keyLines = lines.filter { line ->
                line.length < 100 && 
                !line.startsWith("#") && 
                !line.startsWith("//") &&
                !line.trim().startsWith("*") &&
                line.trim().isNotEmpty()
            }.take(8)
            
            if (keyLines.isNotEmpty()) {
                "${keyLines.joinToString("\n")}\n... (${lines.size - keyLines.size} 行省略)"
            } else {
                "? 命令执行完成 (${lines.size} 行输出)"
            }
        }
        
        // 短输出，保持原样但限制长度
        else -> {
            val cleanedContent = lines.joinToString("\n")
            if (cleanedContent.length > 400) {
                cleanedContent.take(397) + "..."
            } else {
                cleanedContent
            }
        }
    }
}

/**
 * 清理信息命令输出（如 MCP info）
 */
private fun cleanInfoOutput(content: String): String {
    // 过滤掉大段的配置和服务器列表
    val lines = content.lines().filter { line ->
        !line.contains("[") && 
        !line.contains("{") &&
        !line.contains("server", ignoreCase = true) &&
        !line.contains("config", ignoreCase = true) &&
        line.trim().isNotEmpty()
    }
    
    return if (lines.isEmpty()) {
        "? 信息查询完成"
    } else {
        lines.take(5).joinToString("\n")
    }
}

/**
 * 从数据库输出中提取影响行数
 */
private fun extractRowsAffected(content: String): String {
    val regex = "(\\d+)\\s+rows?\\s+affected".toRegex(RegexOption.IGNORE_CASE)
    val match = regex.find(content)
    return if (match != null) {
        "? 操作成功，影响 ${match.groupValues[1]} 行"
    } else {
        "? 数据库操作完成"
    }
}

/**
 * 格式化工具调用的简要信息
 */
private fun formatToolBriefInfo(toolCall: ToolCall): String {
    val primaryValue = getPrimaryParamValue(toolCall)
    
    return when {
        // 单参数工具，直接显示参数值
        isSingleParamTool(toolCall.name) && primaryValue != null -> {
            when {
                toolCall.name.contains("Read", ignoreCase = true) ||
                toolCall.name.contains("Write", ignoreCase = true) ||
                toolCall.name.contains("LS", ignoreCase = true) -> {
                    // 对于文件路径，只显示文件名
                    primaryValue.substringAfterLast('/').substringAfterLast('\\')
                }
                else -> primaryValue.take(40)
            }
        }
        
        
        // Edit/MultiEdit 显示修改数量（回退逻辑）
        toolCall.name.contains("Edit", ignoreCase = true) -> {
            val editsCount = toolCall.parameters["edits"]?.let {
                if (it is List<*>) it.size else 1
            } ?: 1
            val fileName = primaryValue?.substringAfterLast('/')?.substringAfterLast('\\') ?: ""
            "$fileName ($editsCount changes)"
        }
        
        // Search/Grep 显示搜索模式（回退逻辑）
        toolCall.name.contains("Search", ignoreCase = true) ||
        toolCall.name.contains("Grep", ignoreCase = true) -> {
            val pattern = toolCall.parameters["pattern"] ?: toolCall.parameters["query"] ?: ""
            val glob = toolCall.parameters["glob"]?.toString()?.let { " in $it" } ?: ""
            "\"$pattern\"$glob"
        }
        
        // TodoWrite 显示任务信息（回退逻辑）
        toolCall.name.contains("TodoWrite", ignoreCase = true) -> {
            val todos = toolCall.parameters["todos"] as? List<*>
            if (todos != null) {
                "更新 ${todos.size} 个任务"
            } else {
                "任务管理"
            }
        }
        
        // 其他工具显示第一个参数
        else -> {
            toolCall.parameters.values.firstOrNull()?.toString()?.take(40) ?: ""
        }
    }
}







private fun shouldShowToolDetails(toolCall: ToolCall, hasIdeIntegration: Boolean = false): Boolean {
    if (toolCall.status == ToolCallStatus.FAILED) {
        return true
    }
    if (hasIdeIntegration && (toolCall.name.equals("Write", ignoreCase = true) ||
            toolCall.name.equals("Edit", ignoreCase = true) ||
            toolCall.name.equals("MultiEdit", ignoreCase = true))) {
        return false
    }
    if (toolCall.displayData != null) return true
    if (toolCall.resultEntries.isNotEmpty()) return true
    if (toolCall.result != null) return true
    return toolCall.status != ToolCallStatus.PENDING
}
