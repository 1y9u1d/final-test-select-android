package com.example.quiz.core;

import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * 把当前选项顺序下的纠错答案编码回题库 answer 列的原始约定：
 * 单选/判断 → 原始选项序号字符串；多选 → 原始选项序号 JSON 整数数组；
 * 填空 → 可接受答案 JSON 字符串数组。
 *
 * 选项可能经过乱序：这里通过 Question.optionOrigin 把展示槽位映射回题库原槽位，
 * 不按选项文本匹配（重复文本也能正确写入）。
 */
public final class AnswerBankCodec {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AnswerBankCodec() {
    }

    public static String encodeRawAnswer(Question question, AnswerKey correctedKey) {
        if (question == null || correctedKey == null) {
            throw new IllegalArgumentException("题目和答案不能为空");
        }
        try {
            if (correctedKey instanceof AnswerKey.Single single) {
                return Integer.toString(question.optionOrigin(single.optionIndex()));
            }
            if (correctedKey instanceof AnswerKey.Multiple multiple) {
                List<Integer> rawIndexes = multiple.optionIndexes().stream()
                        .map(question::optionOrigin)
                        .sorted()
                        .toList();
                return MAPPER.writeValueAsString(rawIndexes);
            }
            if (correctedKey instanceof AnswerKey.FillBlank fillBlank) {
                return MAPPER.writeValueAsString(fillBlank.acceptedAnswers());
            }
            throw new IllegalArgumentException("不支持的答案类型：" + correctedKey.getClass().getName());
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("编码题库 answer 失败：" + e.getMessage(), e);
        }
    }
}
