package com.example.quiz.interaction;

/**
 * 输入被 Esc 或 EOF 中断。核心收到后应完成当前会话的结算再退出。
 */
public class InputAbortedException extends RuntimeException {

    public InputAbortedException(String message) {
        super(message);
    }

    public InputAbortedException(String message, Throwable cause) {
        super(message, cause);
    }
}
