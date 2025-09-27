package com.claudecodeplus.toolwindow

import androidx.compose.runtime.MutableState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import com.claudecodeplus.ui.components.chat.ModernChatView
import org.jetbrains.jewel.bridge.theme.SwingBridgeTheme
import org.jetbrains.jewel.foundation.ExperimentalJewelApi
import javax.swing.JComponent
import javax.swing.JPanel
import java.awt.BorderLayout

/**
 * 为插件模块提供 Compose 面板的工厂类
 * 解决跨模块 Compose 类加载器问题
 */
object PluginComposeFactory {
    
    /**
     * 创建带会话管理的聊天 Compose 面板
     */
    @OptIn(ExperimentalJewelApi::class)
    fun createComposePanel(
        workingDirectory: String,
        themeStateHolder: MutableState<Boolean>? = null
    ): JComponent {
        return JPanel(BorderLayout()).apply {
            val composePanel = ComposePanel()
            
            // 设置 Compose 内容
            composePanel.setContent {
                // 手动提供 GlobalColors 上下文，解决主题错误
                SwingBridgeTheme {
                    // 读取主题状态以触发重组
                    themeStateHolder?.value
                    ModernChatView(
                        projectPath = workingDirectory,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            
            // 添加到面板，确保使用全部空间
            add(composePanel, BorderLayout.CENTER)
        }
    }
}
