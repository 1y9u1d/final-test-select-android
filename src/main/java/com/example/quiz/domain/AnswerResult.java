package com.example.quiz.domain;

/**
 * 一次作答的结果，用 domain 类型传递到展示层。
 */
public record AnswerResult(
        boolean correct,
        QuestionType questionType,
        String userAnswer,
        String correctAnswer,
        ErrorCategory category,
        int scoreDelta
) {

    public enum ErrorCategory {
        NONE,
        SINGLE_OR_JUDGE,
        MULTIPLE,
        FILL_BLANK
    }

    public AnswerResult {
        if (questionType == null) {
            throw new IllegalArgumentException("题型不能为空");
        }
        if (userAnswer == null) {
            userAnswer = "";
        }
        if (correctAnswer == null || correctAnswer.isEmpty()) {
            throw new IllegalArgumentException("正确答案展示文本不能为空");
        }
        if (correct && category != ErrorCategory.NONE) {
            throw new IllegalArgumentException("答对时错误分类必须为 NONE");
        }
        if (!correct && category == ErrorCategory.NONE) {
            throw new IllegalArgumentException("答错时必须指定错误分类");
        }
        if (scoreDelta < 0) {
            throw new IllegalArgumentException("得分增量不能为负数");
        }
    }
}
