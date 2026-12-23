package com.example.quiz.domain;

import java.time.Duration;

/**
 * 一次刷题/考试会话的结算数据。
 * 非考试模式下 fullScore 和 passed 为 null。
 */
public record SessionSummary(
        PracticeMode mode,
        int score,
        int singleJudgeWrong,
        int multipleWrong,
        int fillBlankWrong,
        int totalQuestions,
        Duration elapsed,
        Integer fullScore,
        Boolean passed
) {

    public SessionSummary {
        if (mode == null || !mode.isQuizMode()) {
            throw new IllegalArgumentException("结算模式必须是刷题或考试模式");
        }
        if (elapsed == null || elapsed.isNegative()) {
            throw new IllegalArgumentException("用时不能为负数");
        }
        if (mode == PracticeMode.EXAM) {
            if (fullScore == null || fullScore < 0 || passed == null) {
                throw new IllegalArgumentException("模拟考试必须提供满分与是否合格");
            }
        } else if (fullScore != null || passed != null) {
            throw new IllegalArgumentException("非考试模式不应携带满分与合格标记");
        }
    }

    public boolean isExam() {
        return mode == PracticeMode.EXAM;
    }

    public long elapsedSeconds() {
        return elapsed.getSeconds();
    }
}
