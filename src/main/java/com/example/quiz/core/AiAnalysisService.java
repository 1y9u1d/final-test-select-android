package com.example.quiz.core;

import com.example.quiz.domain.Question;
import com.example.quiz.interaction.InputSource;
import com.example.quiz.interaction.OutputSink;

/**
 * AI 解析用例。输入/输出通过端口注入，便于测试替身和 Android 端替换。
 */
public interface AiAnalysisService {

    /**
     * 执行原程序 F1 触发的完整交互：必要时询问 API Key、请求解析、
     * 成功后累加调用次数并等待 F5 保存。
     */
    void analyze(Question question, String subjectTitle, InputSource input, OutputSink output);
}
