package com.example.quiz.domain;

/**
 * 当前科目的学习统计。只基于现有 user_data 计算，不保存额外历史记录。
 */
public record SubjectStatistics(
        Subject subject,
        int totalQuestions,
        int doneCount,
        int wrongCount,
        int remainingCount
) {

    public SubjectStatistics {
        if (subject == null) {
            throw new IllegalArgumentException("科目不能为空");
        }
        if (totalQuestions < 0 || doneCount < 0 || wrongCount < 0 || remainingCount < 0) {
            throw new IllegalArgumentException("统计数量不能为负数");
        }
    }

    public double completionPercent() {
        if (totalQuestions == 0) {
            return 0.0;
        }
        return doneCount * 100.0 / totalQuestions;
    }
}
