package com.example.quiz.domain;

/**
 * 题目类型。code 必须与数据库 question 表中的 type 字段一致。
 */
public enum QuestionType {
    SINGLE(1, "单选题"),
    MULTIPLE(2, "多选题"),
    JUDGE(3, "判断题"),
    FILL_BLANK(4, "填空题");

    private final int code;
    private final String label;

    QuestionType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static QuestionType fromCode(int code) {
        for (QuestionType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的题型编码：" + code);
    }
}
