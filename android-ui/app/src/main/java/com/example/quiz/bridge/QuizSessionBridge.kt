package com.example.quiz.bridge

import com.example.quiz.domain.SessionSummary
import com.example.quiz.interaction.InputAbortedException
import com.example.quiz.interaction.InputKey
import com.example.quiz.interaction.InputSource
import com.example.quiz.interaction.OutputEvent
import com.example.quiz.interaction.OutputSink
import java.util.concurrent.LinkedBlockingQueue

enum class InputKind {
    TEXT,
    KEY,
}

private sealed interface UiInput {
    data class TextInput(val value: String) : UiInput
    data class KeyInput(val key: InputKey) : UiInput
    data object Abort : UiInput
}

/**
 * Android 端 InputSource：AI 解析线程在需要 API Key / F5 等语义输入时阻塞等待，
 * ViewModel 从 UI 事件放入文本/语义按键/中止。它不使用 Android API，也不接触 Compose 状态。
 */
class AndroidInputSource(
    private val onAwaiting: (InputKind) -> Unit,
) : InputSource {
    private val queue = LinkedBlockingQueue<UiInput>()

    override fun readText(): String {
        onAwaiting(InputKind.TEXT)
        return when (val input = takeInput()) {
            is UiInput.TextInput -> input.value
            is UiInput.KeyInput -> throw IllegalStateException("当前期待文本输入，却收到了语义按键")
            UiInput.Abort -> throw InputAbortedException("用户中止会话")
        }
    }

    override fun readKey(): InputKey {
        onAwaiting(InputKind.KEY)
        return when (val input = takeInput()) {
            is UiInput.KeyInput -> input.key
            is UiInput.TextInput -> throw IllegalStateException("当前期待语义按键，却收到了文本输入")
            UiInput.Abort -> throw InputAbortedException("用户中止会话")
        }
    }

    fun submitText(value: String) {
        queue.offer(UiInput.TextInput(value))
    }

    fun submitKey(key: InputKey) {
        queue.offer(UiInput.KeyInput(key))
    }

    /** Esc/返回/离开页面时使用；引擎会把它收拢为正常结算。 */
    fun abort() {
        queue.offer(UiInput.Abort)
    }

    private fun takeInput(): UiInput =
        try {
            queue.take()
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InputAbortedException("读取 Android 输入被中断", e)
        }
}

/** Android OutputSink：从引擎线程把 OutputEvent 有序送入事件 Channel，不直接触碰 UI。 */
class AndroidOutputSink(
    private val onEvent: (OutputEvent) -> Unit,
) : OutputSink {
    override fun emit(event: OutputEvent) {
        onEvent(event)
    }
}

sealed interface SessionSignal {
    data class Event(val event: OutputEvent) : SessionSignal
    data class Awaiting(val kind: InputKind) : SessionSignal
    data class Finished(val summary: SessionSummary?, val error: Throwable?) : SessionSignal
}
