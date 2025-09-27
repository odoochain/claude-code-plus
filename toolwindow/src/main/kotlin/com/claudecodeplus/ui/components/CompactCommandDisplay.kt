package com.claudecodeplus.ui.jewel.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.jewel.foundation.theme.JewelTheme
import org.jetbrains.jewel.ui.component.Icon
import org.jetbrains.jewel.ui.component.Text
import org.jetbrains.jewel.ui.icons.AllIconsKeys
import com.claudecodeplus.ui.jewel.components.tools.JumpingDots

/**
 * 压缩命令的状态
 */
enum class CompactCommandStatus {
    INITIATED,    // 用户输入了 /compact 命令
    PROCESSING,   // 正在处理压缩
    COMPLETED     // 压缩完成
}

data class CompactCommandInfo(
    val status: CompactCommandStatus,
    val outputText: String? = null
)

/**
 * 压缩命令展示组件
 * 用于显示 /compact 命令的执行状态
 */
@Composable
fun CompactCommandDisplay(
    status: CompactCommandStatus,
    message: String = "",
    outputText: String? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                when (status) {
                    CompactCommandStatus.INITIATED -> Color(0xFF1976D2).copy(alpha = 0.1f)  // 蓝色
                    CompactCommandStatus.PROCESSING -> Color(0xFFF57C00).copy(alpha = 0.1f)  // 橙色
                    CompactCommandStatus.COMPLETED -> Color(0xFF388E3C).copy(alpha = 0.1f)   // 绿色
                }
            )
            .border(
                1.dp,
                when (status) {
                    CompactCommandStatus.INITIATED -> Color(0xFF1976D2).copy(alpha = 0.3f)  // 蓝色
                    CompactCommandStatus.PROCESSING -> Color(0xFFF57C00).copy(alpha = 0.3f)  // 橙色
                    CompactCommandStatus.COMPLETED -> Color(0xFF388E3C).copy(alpha = 0.3f)   // 绿色
                },
                RoundedCornerShape(8.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 状态图标
            when (status) {
                CompactCommandStatus.INITIATED -> {
                    Icon(
                        key = AllIconsKeys.Actions.Refresh,
                        contentDescription = "压缩命令",
                        modifier = Modifier.size(20.dp),
                        tint = Color(0xFF1976D2)  // 蓝色
                    )
                }
                CompactCommandStatus.PROCESSING -> {
                    JumpingDots(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFFF57C00)  // 橙色
                    )
                }
                CompactCommandStatus.COMPLETED -> {
                    Icon(
                        key = AllIconsKeys.Actions.Commit,
                        contentDescription = "压缩完成",
                        modifier = Modifier.size(20.dp),
                        tint = Color(0xFF388E3C)  // 绿色
                    )
                }
            }
            
            // 状态文本
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = when (status) {
                        CompactCommandStatus.INITIATED -> "/compact"
                        CompactCommandStatus.PROCESSING -> "正在压缩会话..."
                        CompactCommandStatus.COMPLETED -> "会话压缩完成"
                    },
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = when (status) {
                            CompactCommandStatus.INITIATED -> Color(0xFF1976D2)  // 蓝色
                            CompactCommandStatus.PROCESSING -> Color(0xFFF57C00)  // 橙色
                            CompactCommandStatus.COMPLETED -> Color(0xFF388E3C)   // 绿色
                        }
                    )
                )
                
                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 12.sp,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.7f)
                        )
                    )
                }
                
                // 完成状态的提示
                if (status == CompactCommandStatus.COMPLETED) {
                    val normalizedOutput = outputText?.trim()
                    normalizedOutput
                        ?.takeIf { it.isNotEmpty() && !it.equals("Compacted", ignoreCase = true) }
                        ?.let { output ->
                            Text(
                                text = output,
                                style = JewelTheme.defaultTextStyle.copy(
                                    fontSize = 11.sp,
                                    color = JewelTheme.globalColors.text.normal.copy(alpha = 0.65f)
                                )
                            )
                        }
                    Text(
                        text = "💡 按 Ctrl+R 查看完整摘要",
                        style = JewelTheme.defaultTextStyle.copy(
                            fontSize = 11.sp,
                            color = JewelTheme.globalColors.text.normal.copy(alpha = 0.6f)
                        )
                    )
                }
            }
            
            // 处理中的时间提示
            if (status == CompactCommandStatus.PROCESSING) {
                Text(
                    text = "约需 30 秒",
                    style = JewelTheme.defaultTextStyle.copy(
                        fontSize = 11.sp,
                        color = JewelTheme.globalColors.text.disabled
                    )
                )
            }
        }
    }
}

/**
 * 从消息内容中解析压缩命令状态
 */
private val compactStdoutRegex = Regex(
    "<local-command-stdout>(.*?)</local-command-stdout>",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)

fun parseCompactCommandInfo(content: String): CompactCommandInfo? {
    val stdoutMatch = compactStdoutRegex.find(content)
    val stdoutText = stdoutMatch?.groupValues?.getOrNull(1)?.trim()
    if (stdoutText != null && stdoutText.contains("compacted", ignoreCase = true)) {
        return CompactCommandInfo(CompactCommandStatus.COMPLETED, stdoutText)
    }

    if (content.contains("<command-name>/compact</command-name>", ignoreCase = true)) {
        val status = if (content.contains("<command-message>compact</command-message>", ignoreCase = true)) {
            CompactCommandStatus.PROCESSING
        } else {
            CompactCommandStatus.INITIATED
        }
        return CompactCommandInfo(status)
    }

    return null
}

/**
 * 判断消息是否是压缩命令相关消息
 */
fun isCompactCommandMessage(content: String): Boolean {
    if (content.contains("<command-name>/compact</command-name>", ignoreCase = true)) {
        return true
    }
    if (compactStdoutRegex.containsMatchIn(content)) {
        val stdout = compactStdoutRegex.find(content)?.groupValues?.getOrNull(1)?.trim()
        if (stdout != null && stdout.contains("compacted", ignoreCase = true)) {
            return true
        }
    }
    val lower = content.lowercase()
    return lower.startsWith("caveat:") && lower.contains("local commands")
}
