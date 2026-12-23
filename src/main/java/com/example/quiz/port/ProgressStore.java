package com.example.quiz.port;

import com.example.quiz.domain.UserProgress;

/**
 * 用户学习进度的持久化端口。JDBC 与 Android Room 分别实现。
 * 语义与原 ProgressRepository 完全一致：done 为 0 基位置，wrong 为 1 基位置。
 */
public interface ProgressStore {

    UserProgress loadOrCreate(int subjectId);

    void save(UserProgress progress);

    void clear(int subjectId);
}
