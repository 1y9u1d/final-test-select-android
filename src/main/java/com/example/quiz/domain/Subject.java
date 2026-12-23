package com.example.quiz.domain;

import java.util.List;

/**
 * 科目及其模拟考试配置，对应 table_headers 的一行。
 */
public record Subject(int id, String title, List<Integer> testCounts, List<Integer> scoreValues) {

    public Subject {
        if (id <= 0) {
            throw new IllegalArgumentException("科目 ID 必须为正数");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("科目名称不能为空");
        }
        if (testCounts == null || testCounts.size() != 4) {
            throw new IllegalArgumentException("test_count 必须包含 4 个元素，科目：" + title);
        }
        if (scoreValues == null || scoreValues.size() != 4) {
            throw new IllegalArgumentException("score_val 必须包含 4 个元素，科目：" + title);
        }
        testCounts = List.copyOf(testCounts);
        scoreValues = List.copyOf(scoreValues);
        for (Integer value : testCounts) {
            if (value == null || value < 0) {
                throw new IllegalArgumentException("test_count 不能包含空值或负数，科目：" + title);
            }
        }
        for (Integer value : scoreValues) {
            if (value == null || value < 0) {
                throw new IllegalArgumentException("score_val 不能包含空值或负数，科目：" + title);
            }
        }
    }

    public int testCount(QuestionType type) {
        return testCounts.get(type.ordinal());
    }

    public int scoreValue(QuestionType type) {
        return scoreValues.get(type.ordinal());
    }
}
