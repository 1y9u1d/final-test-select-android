package com.example.quiz.interaction;

/**
 * 控制台/触摸层向核心提供的语义按键，不包含任何物理键盘监听实现。
 * A–E 对应选项 1–5；F1/F5 对应原程序的 AI 解析与保存命令；OTHER 表示其他任意键。
 */
public enum InputKey {
    A(1),
    B(2),
    C(3),
    D(4),
    E(5),
    F1(0),
    F5(0),
    OTHER(0);

    private final int optionIndex;

    InputKey(int optionIndex) {
        this.optionIndex = optionIndex;
    }

    /** 选项键返回 1–5，功能键和 OTHER 返回 0。 */
    public int optionIndex() {
        return optionIndex;
    }
}
