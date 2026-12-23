package com.example.quiz.port;

/** 可选的系统提示词覆盖来源。读取失败或不存在时返回空串，与 Python/Java 原降级行为一致。 */
public interface PromptSource {

    String loadOverride();
}
