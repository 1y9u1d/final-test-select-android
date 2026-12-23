package com.example.quiz.domain;

import java.util.List;
import java.util.TreeSet;

/**
 * 已按题型解析的正确答案。
 * 选项编号沿用原程序的 1 基编号（1=A，2=B，...，5=E）。
 */
public sealed interface AnswerKey permits AnswerKey.Single, AnswerKey.Multiple, AnswerKey.FillBlank {

    /** 单选题和判断题的单个正确选项。 */
    record Single(int optionIndex) implements AnswerKey {
        public Single {
            if (optionIndex < 1 || optionIndex > 5) {
                throw new IllegalArgumentException("单选答案选项越界：" + optionIndex);
            }
        }
    }

    /** 多选题的正确选项集合；构造函数会排序并拒绝重复项。 */
    record Multiple(List<Integer> optionIndexes) implements AnswerKey {
        public Multiple {
            if (optionIndexes == null || optionIndexes.isEmpty()) {
                throw new IllegalArgumentException("多选答案不能为空");
            }
            TreeSet<Integer> sorted = new TreeSet<>();
            for (Integer index : optionIndexes) {
                if (index == null || index < 1 || index > 5) {
                    throw new IllegalArgumentException("多选答案选项越界：" + index);
                }
                if (!sorted.add(index)) {
                    throw new IllegalArgumentException("多选答案包含重复选项：" + index);
                }
            }
            optionIndexes = List.copyOf(sorted);
        }
    }

    /** 填空题的全部可接受答案，匹配时按其中任意一项精确匹配。 */
    record FillBlank(List<String> acceptedAnswers) implements AnswerKey {
        public FillBlank {
            if (acceptedAnswers == null || acceptedAnswers.isEmpty()) {
                throw new IllegalArgumentException("填空答案不能为空");
            }
            for (String answer : acceptedAnswers) {
                if (answer == null || answer.isBlank()) {
                    throw new IllegalArgumentException("填空答案不能包含空字符串");
                }
            }
            acceptedAnswers = List.copyOf(acceptedAnswers);
        }
    }
}
