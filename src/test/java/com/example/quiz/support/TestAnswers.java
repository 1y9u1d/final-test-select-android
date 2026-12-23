package com.example.quiz.support;

import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.interaction.InputKey;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 根据乱序后的题目计算测试输入。
 */
public final class TestAnswers {
    private TestAnswers() {
    }

    public static InputKey correctKey(Question question) {
        int index = ((AnswerKey.Single) question.answerKey()).optionIndex();
        return InputKey.values()[index - 1];
    }

    public static InputKey wrongKey(Question question) {
        int expected = ((AnswerKey.Single) question.answerKey()).optionIndex();
        int wrong = expected == 1 ? 2 : 1;
        return InputKey.values()[wrong - 1];
    }

    public static String correctMultipleText(Question question) {
        return multipleText(question).stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }

    public static String wrongMultipleText(Question question) {
        List<Integer> correct = ((AnswerKey.Multiple) question.answerKey()).optionIndexes();
        for (int i = 1; i <= 5; i++) {
            if (!correct.contains(i)) {
                return String.valueOf(i);
            }
        }
        throw new IllegalStateException("无法构造错误多选答案");
    }

    public static String correctFillText(Question question) {
        return ((AnswerKey.FillBlank) question.answerKey()).acceptedAnswers().get(0);
    }

    private static List<Integer> multipleText(Question question) {
        return ((AnswerKey.Multiple) question.answerKey()).optionIndexes();
    }
}
