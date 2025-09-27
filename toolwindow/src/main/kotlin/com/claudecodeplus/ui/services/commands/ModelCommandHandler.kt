package com.claudecodeplus.ui.services.commands

import com.claudecodeplus.ui.models.AiModel
import com.claudecodeplus.ui.models.EnhancedMessage
import com.claudecodeplus.ui.services.MessageInterceptor
import com.claudecodeplus.ui.services.StringResources
import com.claudecodeplus.ui.services.formatStringResource
import com.claudecodeplus.ui.services.stringResource

object ModelCommandHandler {

    suspend fun handle(chain: MessageInterceptor.Chain): Boolean {
        val trimmed = chain.userMessage.content.trim()
        if (!trimmed.startsWith("/model", ignoreCase = true)) {
            return false
        }

        val argument = trimmed.removePrefix("/model").trim()
        if (argument.isBlank()) {
            finishCommand(chain)
            chain.emit(
                EnhancedMessage.Assistant(
                    content = stringResource(StringResources.MODEL_SWITCH_HELP)
                )
            )
            return true
        }

        val sanitized = argument.removeSurrounding("\"").removeSurrounding("'").trim()
        if (sanitized.isBlank()) {
            finishCommand(chain)
            chain.emit(
                EnhancedMessage.Assistant(
                    content = stringResource(StringResources.MODEL_SWITCH_HELP)
                )
            )
            return true
        }

        val cliModel = sanitized.takeUnless { it.equals("default", ignoreCase = true) }

        val result = runCatching {
            chain.client.setModel(cliModel)
            chain.client.getServerInfo()?.get("model")?.toString()?.takeIf { it.isNotBlank() }
                ?: (cliModel ?: "default")
        }

        result.fold(
            onSuccess = { actualModel ->
                chain.sessionObject.applyModelFromCli(actualModel)
                finishCommand(chain)
                chain.emit(
                    EnhancedMessage.Assistant(
                        content = formatStringResource(StringResources.MODEL_SWITCH_SUCCESS, actualModel),
                        model = AiModel.fromCliName(actualModel)
                    )
                )
            },
            onFailure = { error ->
                finishCommand(chain)
                chain.emit(
                    EnhancedMessage.Error(
                        content = formatStringResource(
                            StringResources.MODEL_SWITCH_FAILED,
                            sanitized.ifBlank { "default" },
                            error.message ?: "未知错误"
                        ),
                        throwable = error
                    )
                )
            }
        )

        return true
    }

    private fun finishCommand(chain: MessageInterceptor.Chain) {
        chain.sessionObject.isCommandRunning = false
        chain.sessionObject.isGenerating = false
        chain.sessionObject.currentTaskDescription = null
        chain.sessionObject.taskStartTime = null
    }
}
