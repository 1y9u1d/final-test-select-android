package com.example.quiz.core;

import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.Subject;
import com.example.quiz.interaction.InputKey;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * 纯业务判分器，不读取任何输入输出流。
 *
 * 迁移时明确了以下判定：
 * - 单选/判断接受 A–E（控制台也把 1–5 归一化为 A–E），按正确答案选项编号比较；
 * - 多选统一大小写与分隔空白，允许字母和 1–5，拒绝重复项，要求集合与答案完全相等；
 * - 填空答案来自 JSON 字符串数组，输入裁剪首尾空白后与任一可接受答案精确匹配。
 */
public final class AnswerEvaluator {
    private static final String INVALID = "[无效]";

    public AnswerResult evaluateSingleOrJudge(Question question, Subject subject, InputKey key) {
        if (question.type() != QuestionType.SINGLE && question.type() != QuestionType.JUDGE) {
            throw new IllegalArgumentException("该题不是单选题或判断题：" + question.type());
        }
        int expected = ((AnswerKey.Single) question.answerKey()).optionIndex();
        int chosen = key.optionIndex();
        String userAnswer = chosen == 0 ? INVALID : letter(chosen);
        String correctAnswer = letter(expected);
        boolean correct = chosen == expected;
        if (!correct) {
            return new AnswerResult(
                    false,
                    question.type(),
                    userAnswer,
                    correctAnswer,
                    AnswerResult.ErrorCategory.SINGLE_OR_JUDGE,
                    0
            );
        }
        return new AnswerResult(
                true,
                question.type(),
                userAnswer,
                correctAnswer,
                AnswerResult.ErrorCategory.NONE,
                subject.scoreValue(question.type())
        );
    }

    public AnswerResult evaluateMultiple(Question question, Subject subject, String rawInput) {
        if (question.type() != QuestionType.MULTIPLE) {
            throw new IllegalArgumentException("该题不是多选题：" + question.type());
        }
        AnswerKey.Multiple multiple = (AnswerKey.Multiple) question.answerKey();
        Set<Integer> expected = new TreeSet<>(multiple.optionIndexes());
        String correctAnswer = letters(expected);

        ParsedMultiple parsed = parseMultiple(rawInput);
        if (!parsed.valid()) {
            return new AnswerResult(
                    false,
                    question.type(),
                    INVALID,
                    correctAnswer,
                    AnswerResult.ErrorCategory.MULTIPLE,
                    0
            );
        }
        boolean correct = parsed.indexes().equals(expected);
        if (!correct) {
            return new AnswerResult(
                    false,
                    question.type(),
                    letters(parsed.indexes()),
                    correctAnswer,
                    AnswerResult.ErrorCategory.MULTIPLE,
                    0
            );
        }
        return new AnswerResult(
                true,
                question.type(),
                letters(parsed.indexes()),
                correctAnswer,
                AnswerResult.ErrorCategory.NONE,
                subject.scoreValue(QuestionType.MULTIPLE)
        );
    }

    public AnswerResult evaluateFillBlank(Question question, Subject subject, String rawInput) {
        if (question.type() != QuestionType.FILL_BLANK) {
            throw new IllegalArgumentException("该题不是填空题：" + question.type());
        }
        AnswerKey.FillBlank fillBlank = (AnswerKey.FillBlank) question.answerKey();
        String userAnswer = rawInput == null ? "" : rawInput.strip();
        String correctAnswer = String.join(" / ", fillBlank.acceptedAnswers());
        if (!fillBlank.acceptedAnswers().contains(userAnswer)) {
            return new AnswerResult(
                    false,
                    question.type(),
                    userAnswer,
                    correctAnswer,
                    AnswerResult.ErrorCategory.FILL_BLANK,
                    0
            );
        }
        return new AnswerResult(
                true,
                question.type(),
                userAnswer,
                correctAnswer,
                AnswerResult.ErrorCategory.NONE,
                subject.scoreValue(QuestionType.FILL_BLANK)
        );
    }

    /** 背题模式下展示正确答案，不进行任何用户输入或计分。 */
    public String revealCorrectAnswer(Question question) {
        if (question.answerKey() instanceof AnswerKey.Single single) {
            return letter(single.optionIndex());
        }
        if (question.answerKey() instanceof AnswerKey.Multiple multiple) {
            return letters(multiple.optionIndexes());
        }
        return String.join(" / ", ((AnswerKey.FillBlank) question.answerKey()).acceptedAnswers());
    }

    private ParsedMultiple parseMultiple(String rawInput) {
        if (rawInput == null) {
            return ParsedMultiple.invalid();
        }
        Set<Integer> indexes = new LinkedHashSet<>();
        for (int i = 0; i < rawInput.length(); i++) {
            char c = rawInput.charAt(i);
            if (Character.isWhitespace(c) || c == ',' || c == '，' || c == '、' || c == ';' || c == '；') {
                continue;
            }
            int optionIndex = toOptionIndex(c);
            if (optionIndex == 0) {
                return ParsedMultiple.invalid();
            }
            if (!indexes.add(optionIndex)) {
                // 原实现只比较长度，会接受 AA 这样的重复选项；迁移后明确判为无效。
                return ParsedMultiple.invalid();
            }
        }
        if (indexes.isEmpty()) {
            return ParsedMultiple.invalid();
        }
        return new ParsedMultiple(true, indexes);
    }

    private static int toOptionIndex(char raw) {
        char upper = Character.toUpperCase(raw);
        if (upper >= 'A' && upper <= 'E') {
            return upper - 'A' + 1;
        }
        if (upper >= '1' && upper <= '5') {
            return upper - '0';
        }
        return 0;
    }

    private static String letters(Iterable<Integer> indexes) {
        StringBuilder builder = new StringBuilder();
        for (Integer index : indexes) {
            builder.append(letter(index));
        }
        return builder.toString();
    }

    public static String letter(int optionIndex) {
        if (optionIndex < 1 || optionIndex > 5) {
            throw new IllegalArgumentException("选项编号越界：" + optionIndex);
        }
        return String.valueOf((char) ('A' + optionIndex - 1));
    }

    private record ParsedMultiple(boolean valid, Set<Integer> indexes) {
        static ParsedMultiple invalid() {
            return new ParsedMultiple(false, Set.of());
        }
    }
}
