package com.example.quiz.domain;

import java.util.List;
import java.util.HashSet;

/**
 * 一道题。position 是它在当前科目表中的 0 基行位置，用于 done/wrong 进度；
 * rawIndex 是题干中的原始 index 值，仅用于显示。
 *
 * options 固定保存 A–E 五个槽位，当前选项顺序与 answerKey 的编号保持一致。
 */
public record Question(
        int position,
        int rawIndex,
        String chapter,
        QuestionType type,
        String title,
        List<String> options,
        AnswerKey answerKey,
        /** 当前展示选项槽位对应的原始题库选项编号（1 基），用于把纠错答案写回 answer 列。 */
        List<Integer> optionOrigins
) {

    public Question {
        if (position < 0) {
            throw new IllegalArgumentException("题目位置不能为负数");
        }
        if (rawIndex < 0) {
            throw new IllegalArgumentException("题目 index 不能为负数");
        }
        if (chapter == null) {
            chapter = "";
        }
        if (type == null) {
            throw new IllegalArgumentException("题型不能为空");
        }
        if (title == null) {
            throw new IllegalArgumentException("题干不能为空");
        }
        if (options == null || options.size() != 5) {
            throw new IllegalArgumentException("选项列表必须恰好包含 A–E 五个槽位");
        }
        for (String option : options) {
            if (option == null) {
                throw new IllegalArgumentException("选项文本不能为空值");
            }
        }
        options = List.copyOf(options);
        if (answerKey == null) {
            throw new IllegalArgumentException("答案不能为空");
        }
        boolean compatible = switch (type) {
            case SINGLE, JUDGE -> answerKey instanceof AnswerKey.Single;
            case MULTIPLE -> answerKey instanceof AnswerKey.Multiple;
            case FILL_BLANK -> answerKey instanceof AnswerKey.FillBlank;
        };
        if (!compatible) {
            throw new IllegalArgumentException("题型与答案解析类型不匹配：" + type);
        }
        if (optionOrigins == null || optionOrigins.size() != 5) {
            throw new IllegalArgumentException("选项来源列表必须恰好包含五个槽位");
        }
        for (Integer origin : optionOrigins) {
            if (origin == null || origin < 1 || origin > 5) {
                throw new IllegalArgumentException("选项来源编号必须在 1–5 之间：" + origin);
            }
        }
        if (new HashSet<>(optionOrigins).size() != 5) {
            throw new IllegalArgumentException("选项来源编号不能重复：" + optionOrigins);
        }
        optionOrigins = List.copyOf(optionOrigins);
    }

    /** 未打乱选项的题：展示槽位与题库原选项编号一一对应。 */
    public Question(
            int position,
            int rawIndex,
            String chapter,
            QuestionType type,
            String title,
            List<String> options,
            AnswerKey answerKey
    ) {
        this(position, rawIndex, chapter, type, title, options, answerKey, List.of(1, 2, 3, 4, 5));
    }

    /** 返回 1 基选项编号对应的文本。 */
    public String optionText(int optionIndex) {
        if (optionIndex < 1 || optionIndex > 5) {
            throw new IllegalArgumentException("选项编号越界：" + optionIndex);
        }
        return options.get(optionIndex - 1);
    }

    public boolean hasOptionE() {
        return !options.get(4).isEmpty();
    }

    /** 原程序只对单选/多选展示 A–D，E 非空时才展示。判断题只展示 A、B。 */
    public int visibleOptionCount() {
        return switch (type) {
            case SINGLE, MULTIPLE -> hasOptionE() ? 5 : 4;
            case JUDGE -> 2;
            case FILL_BLANK -> 0;
        };
    }

    /** 当前顺序下正确选项的文本内容，供 AI 提示词使用。 */
    public List<String> correctAnswerContents() {
        if (answerKey instanceof AnswerKey.Single single) {
            return List.of(optionText(single.optionIndex()));
        }
        if (answerKey instanceof AnswerKey.Multiple multiple) {
            return multiple.optionIndexes().stream().map(this::optionText).toList();
        }
        return ((AnswerKey.FillBlank) answerKey).acceptedAnswers();
    }

    /** 返回当前展示选项编号对应的原始题库选项编号（均为 1 基）。 */
    public int optionOrigin(int optionIndex) {
        if (optionIndex < 1 || optionIndex > 5) {
            throw new IllegalArgumentException("选项编号越界：" + optionIndex);
        }
        return optionOrigins.get(optionIndex - 1);
    }

    public Question withOptions(
            List<String> newOptions,
            AnswerKey newAnswerKey,
            List<Integer> newOptionOrigins
    ) {
        return new Question(
                position, rawIndex, chapter, type, title, newOptions, newAnswerKey, newOptionOrigins);
    }

    /** 选项顺序不变时替换正确答案（保留展示槽位到原题库选项的映射）。 */
    public Question withAnswerKey(AnswerKey newAnswerKey) {
        return new Question(
                position, rawIndex, chapter, type, title, options, newAnswerKey, optionOrigins);
    }

    public Question withOptions(List<String> newOptions, AnswerKey newAnswerKey) {
        return new Question(
                position, rawIndex, chapter, type, title, newOptions, newAnswerKey, optionOrigins);
    }
}
