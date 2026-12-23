package com.example.quiz.domain;

import java.util.Optional;

/**
 * 主菜单模式。1–6 对应原程序，7 为迁移时新增的只读统计入口。
 */
public enum PracticeMode {
    SEQUENTIAL(1, "顺序刷题"),
    RANDOM(2, "乱序刷题"),
    WRONG_REVIEW(3, "错题集"),
    EXAM(4, "模拟考试"),
    RECITE(5, "背题模式"),
    CLEAR(6, "清除数据"),
    STATISTICS(7, "学习统计");

    private final int menuNumber;
    private final String label;

    PracticeMode(int menuNumber, String label) {
        this.menuNumber = menuNumber;
        this.label = label;
    }

    public int menuNumber() {
        return menuNumber;
    }

    public String label() {
        return label;
    }

    public boolean isQuizMode() {
        return this != CLEAR && this != STATISTICS;
    }

    public static Optional<PracticeMode> fromMenuNumber(int number) {
        for (PracticeMode mode : values()) {
            if (mode.menuNumber == number) {
                return Optional.of(mode);
            }
        }
        return Optional.empty();
    }
}
