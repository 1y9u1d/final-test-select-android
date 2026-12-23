package com.example.quiz.core;

import com.example.quiz.domain.Subject;
import com.example.quiz.domain.SubjectStatistics;
import com.example.quiz.domain.UserProgress;

/**
 * 基于现有 user_data 计算当前科目的完成与错题情况。
 * done 的合法范围是 [0, total)，wrong 的合法范围是 [1, total]。
 */
public final class StatisticsService {

    public SubjectStatistics compute(Subject subject, int totalQuestions, UserProgress progress) {
        if (totalQuestions < 0) {
            throw new IllegalArgumentException("题目总数不能为负数");
        }
        int doneCount = (int) progress.done().stream()
                .filter(position -> position >= 0 && position < totalQuestions)
                .count();
        int wrongCount = (int) progress.wrong().stream()
                .filter(position -> position >= 1 && position <= totalQuestions)
                .count();
        int remainingCount = totalQuestions - doneCount;
        return new SubjectStatistics(subject, totalQuestions, doneCount, wrongCount, remainingCount);
    }
}
