@file:OptIn(ExperimentalFoundationApi::class, org.jetbrains.jewel.foundation.ExperimentalJewelApi::class)

package com.claudecodeplus.ui.jewel.components.tools.shared

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.claudecodeplus.ui.models.ToolCall
import com.claudecodeplus.ui.models.ToolCallStatus
import com.claudecodeplus.ui.models.ToolResult
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Text

/**
 * Shared reusable tool display components.
 *
 * These composables are used across multiple tool displays to avoid duplication
 * and to keep styling consistent.
 */

/**
 * Generic tool header showing icon, name, subtitle and status.
 */
@Composable
fun ToolHeaderDisplay(
    icon: String,
    toolName: String,
    subtitle: String,
    status: ToolCallStatus,
    onHeaderClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .then(
                if (onHeaderClick != null) {
                    Modifier.clickable { onHeaderClick() }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Tool icon placeholder; we use plain text labels instead of emoji to avoid encoding issues
        Text(
            text = icon,
            style = JewelTheme.defaultTextStyle.copy(fontSize = 14.sp)
        )

        // Tool name and subtitle
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = toolName,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = JewelTheme.globalColors.text.normal
                )
            )
            Text(
                text = subtitle,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 10.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Status indicator text
        Text(
            text = when (status) {
                ToolCallStatus.PENDING -> "Pending"
                ToolCallStatus.RUNNING, ToolCallStatus.WAITING_RESULT -> "Running"
                ToolCallStatus.SUCCESS -> "Success"
                ToolCallStatus.FAILED -> "Failed"
                ToolCallStatus.CANCELLED -> "Cancelled"
            },
            style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
        )
    }
}

/**
 * Displays file content for read/write/edit-style tool outputs.
 */
@Composable
fun FileContentDisplay(
    content: String,
    filePath: String? = null,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Optional file path header
        filePath?.let { path ->
            Text(
                text = "[File] ${path.substringAfterLast('/')}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                )
            )
        }

        // File content body
        SelectionContainer {
            Text(
                text = content,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f),
                    lineHeight = 16.sp  // Slightly larger line height improves readability (~1.45x)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (maxLines != Int.MAX_VALUE) {
                            Modifier.heightIn(max = (maxLines * 16).dp)
                        } else {
                            Modifier
                        }
                    )
                    .verticalScroll(rememberScrollState()),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Search result list shared by Glob/Grep style tools.
 */
@Composable
fun SearchResultDisplay(
    results: List<String>,
    searchTerm: String? = null,
    totalCount: Int? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val count = totalCount ?: results.size
        Text(
            text = buildString {
                append("[Search] ")
                if (searchTerm != null) {
                    append("Query \"")
                    append(searchTerm)
                    append("\" ")
                }
                append("found ")
                append(count)
                append(" result")
                if (count != 1) {
                    append('s')
                }
            },
            style = JewelTheme.defaultTextStyle.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
            )
        )

        if (results.isEmpty()) {
            Text(
                text = "No matches found",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 10.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                )
            )
        } else {
            Column(
                modifier = Modifier
                    .heightIn(max = 120.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                results.take(20).forEach { result ->
                    Text(
                        text = result,
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (results.size > 20) {
                    Text(
                        text = "... plus ${results.size - 20} more",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 9.sp,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                        )
                    )
                }
            }
        }
    }
}

/**
 * Web content summary used by WebFetch/WebSearch tools.
 */
@Composable
fun WebContentDisplay(
    content: String,
    url: String? = null,
    title: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[Web]",
                style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
            )
            Text(
                text = title ?: url?.let {
                    it.removePrefix("https://")
                        .removePrefix("http://")
                        .substringBefore("/")
                } ?: "Web content",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        SelectionContainer {
            Text(
                text = if (content.length > 300) content.take(297) + "..." else content,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 10.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f),
                    lineHeight = 15.sp
                ),
                modifier = Modifier
                    .heightIn(max = 80.dp)
                    .verticalScroll(rememberScrollState())
            )
        }

        Text(
            text = "Content length: ${content.length} chars",
            style = JewelTheme.defaultTextStyle.copy(
                fontSize = 9.sp,
                color = JewelTheme.globalColors.text.normal.copy(alpha = 0.5f)
            )
        )
    }
}

/**
 * Diff summary display shared by edit-style tools (Edit/MultiEdit).
 */
@Composable
fun DiffDisplay(
    oldContent: String?,
    newContent: String?,
    filePath: String? = null,
    changeCount: Int? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // File metadata summary
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[Diff]",
                style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
            )
            Text(
                text = buildString {
                    append(filePath?.substringAfterLast('/') ?: "File edit")
                    if (changeCount != null) {
                        append(" ($changeCount changes)")
                    }
                },
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                )
            )
        }

        // Diff body preview (trimmed for brevity)
        if (oldContent != null && newContent != null) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(JewelTheme.globalColors.panelBackground.copy(alpha = 0.3f))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Removed content preview
                if (oldContent.isNotEmpty()) {
                    Text(
                        text = "- ${oldContent.take(100)}${if (oldContent.length > 100) "..." else ""}",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFF6B6B)
                        )
                    )
                }

                // Added content preview
                if (newContent.isNotEmpty()) {
                    Text(
                        text = "+ ${newContent.take(100)}${if (newContent.length > 100) "..." else ""}",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF4CAF50)
                        )
                    )
                }
            }
        }
    }
}

/**
 * Terminal output display shared by Bash-style tools.
 */
@Composable
fun TerminalOutputDisplay(
    output: String,
    command: String? = null,
    exitCode: Int? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Command summary
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[Cmd]",
                style = JewelTheme.defaultTextStyle.copy(fontSize = 12.sp)
            )
            Text(
                text = buildString {
                    append(command?.take(30) ?: "Command")
                    if (command != null && command.length > 30) append("...")
                    if (exitCode != null) {
                        append(" (exit code: $exitCode)")
                    }
                },
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                )
            )
        }

        // Output body
        SelectionContainer {
            Text(
                text = output,
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f),
                    lineHeight = 12.sp
                ),
                modifier = Modifier
                    .heightIn(max = 100.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}

/**
 * Generic ToolResult renderer used as a safe fallback.
 */
@Composable
fun ToolResultDisplay(
    result: ToolResult,
    modifier: Modifier = Modifier
) {
    when (result) {
        is ToolResult.Success -> {
            Text(
                text = if (result.output.length > 200) {
                    result.output.take(197) + "..."
                } else {
                    result.output
                },
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.8f)
                ),
                modifier = modifier
            )
        }
        is ToolResult.Failure -> {
            Text(
                text = "Error: ${result.error}",
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    color = Color(0xFFFF6B6B)
                ),
                modifier = modifier
            )
        }
        else -> {
            Text(
                text = result.toString(),
                style = JewelTheme.defaultTextStyle.copy(
                    fontSize = 11.sp,
                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                ),
                modifier = modifier
            )
        }
    }
}
