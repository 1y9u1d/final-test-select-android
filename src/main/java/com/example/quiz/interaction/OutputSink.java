package com.example.quiz.interaction;

/**
 * 输出端口。核心只发送结构化事件，不直接接触 System.out 或 ANSI 控制码。
 */
public interface OutputSink {

    void emit(OutputEvent event);
}
