package com.claudecodeplus.ui.services

import com.claudecodeplus.core.logging.*
import com.claudecodeplus.sdk.ClaudeCodeSdkClient
import com.claudecodeplus.ui.models.*
import com.claudecodeplus.ui.services.commands.ModelCommandHandler
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Logger

/**
 * Claude Code SDK 适配器
 *
 * 替代 GlobalCliWrapper，提供基于 claude-code-sdk 的统一接口。
 * 负责管理多个会话的 SDK 客户端实例，处理消息流转和状态同步。
 *
 * 主要功能：
 * - 会话管理：为每个会话创建独立的 SDK 客户端
 * - 消息转换：SDK 消息 ↔ EnhancedMessage
 * - 回调分发：将消息分发到对应的会话回调
 * - 生命周期管理：客户端连接、断开、清理
 */
object ClaudeCodeSdkAdapter {
    private val logger = Logger.getLogger(ClaudeCodeSdkAdapter::class.java.name)

    /**
     * 会话ID到SDK客户端的映射
     */
    private val sessionClients = ConcurrentHashMap<String, ClaudeCodeSdkClient>()

    /**
     * 会话ID到消息回调的映射
     */
    private val sessionCallbacks = ConcurrentHashMap<String, (EnhancedMessage) -> Unit>()

    /**
     * 会话ID到协程作用域的映射，用于管理每个会话的协程
     */
    private val sessionScopes = ConcurrentHashMap<String, CoroutineScope>()

    private val modelCommandInterceptor = MessageInterceptor { chain ->
        ModelCommandHandler.handle(chain)
    }

    /**
     * 用户消息拦截器列表
     */
    private val messageInterceptors = CopyOnWriteArrayList<MessageInterceptor>().apply {
        add(modelCommandInterceptor)
    }

    /**
     * 为指定会话创建或获取 SDK 客户端
     */
    suspend fun getOrCreateClient(
        sessionId: String,
        sessionObject: SessionObject,
        project: Project? = null
    ): ClaudeCodeSdkClient {
        return sessionClients.getOrPut(sessionId) {
            logger.info("📱 为会话 $sessionId 创建新的 SDK 客户端")

            // 构建配置选项
            val options = SdkMessageConverter.buildClaudeCodeOptions(sessionObject, project)

            // 创建客户端
            val client = ClaudeCodeSdkClient(options)

            // 创建会话作用域
            val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            sessionScopes[sessionId] = scope

            logger.info("✅ 会话 $sessionId 的 SDK 客户端已创建")
            client
        }
    }

    /**
     * 为会话发送消息
     */
    suspend fun sendMessage(
        sessionId: String,
        message: EnhancedMessage.User,
        sessionObject: SessionObject,
        project: Project? = null
    ): Flow<EnhancedMessage> {
        logD("🚀🚀🚀 [ClaudeCodeSdkAdapter] sendMessage 函数被调用!! sessionId=$sessionId, content=${message.content.take(50)}")
        logger.info("🚀 [ClaudeCodeSdkAdapter] sendMessage 被调用: sessionId=$sessionId, content=${message.content.take(50)}")

        return try {
            logD("🔧 [ClaudeCodeSdkAdapter] 尝试获取或创建客户端...")
            val client = getOrCreateClient(sessionId, sessionObject, project)

            if (!client.isConnected()) {
                logD("🔌 [ClaudeCodeSdkAdapter] 连接会话 $sessionId 的 SDK 客户端")
                logger.info("🔌 连接会话 $sessionId 的 SDK 客户端")
                client.connect()
            }

            val responses = mutableListOf<EnhancedMessage>()
            val interceptorsSnapshot = messageInterceptors.toList()
            val chain = RealChain(
                interceptors = interceptorsSnapshot,
                index = 0,
                sessionId = sessionId,
                currentMessage = message,
                sessionObject = sessionObject,
                project = project,
                client = client,
                responses = responses
            )

            val handled = chain.proceed(message)
            if (handled) {
                flow {
                    responses.forEach { emit(it) }
                }
            } else {
                performQuery(sessionId, chain.userMessage, sessionObject, client)
            }
        } catch (e: CancellationException) {
            logger.info("⚠️ sendMessage 操作被取消: ${e.message}")
            throw e
        } catch (e: Exception) {
            logger.severe("❌ [ClaudeCodeSdkAdapter] sendMessage 异常: ${e.message}")
            logE("Exception caught", e)
            flow {
                emit(
                    EnhancedMessage.Error(
                        content = "发送消息失败: ${e.message}",
                        timestamp = System.currentTimeMillis(),
                        throwable = e
                    )
                )
            }
        }
    }

    /**
     * 注册会话回调
     */
    fun registerSessionCallback(sessionId: String, callback: (EnhancedMessage) -> Unit) {
        sessionCallbacks[sessionId] = callback
        logger.info("📞 注册会话 $sessionId 的消息回调")
    }

    /**
     * 注销会话回调
     */
    fun unregisterSessionCallback(sessionId: String) {
        sessionCallbacks.remove(sessionId)
        logger.info("📞 注销会话 $sessionId 的消息回调")
    }

    /**
     * 注册用户消息拦截器
     */
    fun registerMessageInterceptor(interceptor: MessageInterceptor) {
        messageInterceptors.add(interceptor)
    }

    /**
     * 中断会话
     */
    suspend fun interruptSession(sessionId: String) {
        val client = sessionClients[sessionId]
        if (client != null) {
            logger.info("⏹️ 中断会话 $sessionId")
            client.interrupt()
        } else {
            logger.warning("⚠️ 尝试中断不存在的会话: $sessionId")
        }
    }

    /**
     * 切换会话使用的模型
     */
    suspend fun setModel(sessionId: String, model: AiModel) {
        val client = sessionClients[sessionId]
        if (client != null) {
            if (!client.isConnected()) {
                client.connect()
            }
            val cliModel = if (model == AiModel.DEFAULT) null else model.cliName
            logger.info("🔄 会话 $sessionId 切换模型为 ${cliModel ?: "default"}")
            client.setModel(cliModel)
        } else {
            logger.warning("⚠️ 尝试在不存在的会话上切换模型: $sessionId")
        }
    }

    /**
     * 切换会话的权限模式
     */
    suspend fun setPermissionMode(sessionId: String, mode: PermissionMode) {
        val client = sessionClients[sessionId]
        if (client != null) {
            if (!client.isConnected()) {
                client.connect()
            }
            logger.info("🛡️ 会话 $sessionId 切换权限模式为 ${mode.cliName}")
            client.setPermissionMode(mode.sdkMode)
        } else {
            logger.warning("⚠️ 尝试在不存在的会话上切换权限模式: $sessionId")
        }
    }

    /**
     * 关闭指定会话
     */
    suspend fun closeSession(sessionId: String) {
        logger.info("🚪 关闭会话 $sessionId")

        // 移除回调
        sessionCallbacks.remove(sessionId)

        // 断开并移除客户端
        val client = sessionClients.remove(sessionId)
        client?.disconnect()

        // 取消并移除作用域
        val scope = sessionScopes.remove(sessionId)
        scope?.cancel()

        logger.info("✅ 会话 $sessionId 已关闭")
    }

    /**
     * 获取会话状态信息
     */
    fun getSessionInfo(sessionId: String): Map<String, Any>? {
        val client = sessionClients[sessionId]
        return client?.getServerInfo()
    }

    /**
     * 检查会话是否已连接
     */
    fun isSessionConnected(sessionId: String): Boolean {
        val client = sessionClients[sessionId]
        return client?.isConnected() == true
    }

    /**
     * 获取所有活跃会话ID
     */
    fun getActiveSessionIds(): Set<String> {
        return sessionClients.keys.toSet()
    }

    /**
     * 获取活跃会话数量
     */
    fun getActiveSessionCount(): Int {
        return sessionClients.size
    }

    /**
     * 关闭所有会话（应用关闭时调用）
     */
    suspend fun closeAllSessions() {
        logger.info("🚪 关闭所有会话")

        val sessionIds = sessionClients.keys.toList()
        sessionIds.forEach { sessionId ->
            closeSession(sessionId)
        }

        logger.info("✅ 所有会话已关闭")
    }

    private suspend fun performQuery(
        sessionId: String,
        message: EnhancedMessage.User,
        sessionObject: SessionObject,
        client: ClaudeCodeSdkClient
    ): Flow<EnhancedMessage> {
        logD("📤 [ClaudeCodeSdkAdapter] 发送消息到 CLI: sessionId=$sessionId")
        logger.info("📤 会话 $sessionId 正在向 CLI 发送消息")

        client.query(message.content, sessionId)

        return client.receiveResponse()
            .onStart {
                logD("🎬 [ClaudeCodeSdkAdapter] 响应流开始...")
                logger.info("🎬 会话 $sessionId 响应流开始")
            }
            .map { sdkMessage ->
                logD("📨 [ClaudeCodeSdkAdapter] 收到SDK原始消息: ${sdkMessage::class.simpleName}")
                logger.info("📨 会话 $sessionId 收到 SDK 消息: ${sdkMessage::class.simpleName}")

                val enhancedMessage = SdkMessageConverter.fromSdkMessage(sdkMessage, sessionObject)
                logger.info("✅ 会话 $sessionId 转换后消息: role=${enhancedMessage.role}")
                enhancedMessage
            }
            .catch { error ->
                when (error) {
                    is CancellationException -> {
                        logger.info("⚠️ 会话 $sessionId 操作被取消: ${error.message}")
                        throw error
                    }
                    else -> {
                        logger.severe("❌ 会话 $sessionId 消息处理错误: ${error.message}")
                        emit(
                            EnhancedMessage.Error(
                                content = "处理消息时发生错误: ${error.message}",
                                timestamp = System.currentTimeMillis(),
                                throwable = error
                            )
                        )
                    }
                }
            }
    }

    /**
     * 为会话启动消息监听
     * 这个方法启动一个协程来持续监听 SDK 客户端的消息
     */
    fun startSessionMessageListening(
        sessionId: String,
        client: ClaudeCodeSdkClient,
        sessionObject: SessionObject,
        callback: (EnhancedMessage) -> Unit
    ) {
        val scope = sessionScopes[sessionId] ?: return

        scope.launch {
            try {
                client.receiveResponse().collect { sdkMessage ->
                    val enhancedMessage = SdkMessageConverter.fromSdkMessage(sdkMessage, sessionObject)
                    callback(enhancedMessage)
                }
            } catch (e: CancellationException) {
                // 协程取消是正常的生命周期事件，不需要报错
                logger.info("⚠️ 会话 $sessionId 消息监听被取消: ${e.message}")
                // 重新抛出以保持协程语义
                throw e
            } catch (e: Exception) {
                logger.severe("❌ 会话 $sessionId 消息监听异常: ${e.message}")
                callback(EnhancedMessage.Error(
                    content = "消息监听异常: ${e.message}",
                    timestamp = System.currentTimeMillis(),
                    throwable = e
                ))
            }
        }
    }

    private class RealChain(
        private val interceptors: List<MessageInterceptor>,
        private val index: Int,
        override val sessionId: String,
        private var currentMessage: EnhancedMessage.User,
        override val sessionObject: SessionObject,
        override val project: Project?,
        override val client: ClaudeCodeSdkClient,
        private val responses: MutableList<EnhancedMessage>
    ) : MessageInterceptor.Chain {

        override var userMessage: EnhancedMessage.User
            get() = currentMessage
            set(value) {
                currentMessage = value
            }

        override fun emit(message: EnhancedMessage) {
            responses += message
        }

        override suspend fun proceed(message: EnhancedMessage.User): Boolean {
            currentMessage = message
            if (index >= interceptors.size) {
                return false
            }
            val next = RealChain(interceptors, index + 1, sessionId, currentMessage, sessionObject, project, client, responses)
            val handled = interceptors[index].intercept(next)
            currentMessage = next.userMessage
            return handled
        }
    }
}

fun interface MessageInterceptor {
    suspend fun intercept(chain: Chain): Boolean

    interface Chain {
        val sessionId: String
        var userMessage: EnhancedMessage.User
        val sessionObject: SessionObject
        val project: Project?
        val client: ClaudeCodeSdkClient

        fun emit(message: EnhancedMessage)
        suspend fun proceed(message: EnhancedMessage.User = this.userMessage): Boolean
    }
}
