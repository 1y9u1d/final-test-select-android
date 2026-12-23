package com.example.quiz.core;

import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 组题规则（顺序、乱序、错题集、模拟考试），供控制台 QuizEngine 与 Android
 * 可导航会话共用。只返回题号和提示文本，不接触输入输出。
 */
public final class QuizSessionPlanner {

    public record Plan(List<Integer> queue, Integer examFullScore, List<String> warnings) {
        public Plan {
            queue = List.copyOf(queue);
            warnings = List.copyOf(warnings);
        }
    }

    public Plan plan(
            PracticeMode mode,
            Subject subject,
            List<Question> questions,
            UserProgress progress,
            Random random
    ) {
        if (mode == null || !mode.isQuizMode()) {
            throw new IllegalArgumentException("不支持的组题模式：" + mode);
        }
        validateQuestions(questions);
        if (subject == null) {
            throw new IllegalArgumentException("科目不能为空");
        }
        if (progress == null) {
            throw new IllegalArgumentException("学习进度不能为空");
        }
        if (random == null) {
            throw new IllegalArgumentException("随机数源不能为空");
        }

        List<Integer> queue = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Integer examFullScore = null;

        switch (mode) {
            case SEQUENTIAL, RECITE -> {
                for (int i = 0; i < questions.size(); i++) {
                    if (!progress.isDone(i)) {
                        queue.add(i);
                    }
                }
            }
            case RANDOM -> {
                for (int i = 0; i < questions.size(); i++) {
                    if (!progress.isDone(i)) {
                        queue.add(i);
                    }
                }
                Collections.shuffle(queue, random);
            }
            case WRONG_REVIEW -> {
                for (Integer wrongPosition : progress.wrongForSerialization()) {
                    int position = wrongPosition - 1;
                    if (position < 0 || position >= questions.size()) {
                        warnings.add("错题记录包含无效位置，已忽略：" + wrongPosition);
                        continue;
                    }
                    queue.add(position);
                }
            }
            case EXAM -> {
                int fullScore = 0;
                for (QuestionType type : QuestionType.values()) {
                    int requested = subject.testCount(type);
                    List<Integer> pool = new ArrayList<>();
                    for (int i = 0; i < questions.size(); i++) {
                        if (!progress.isDone(i) && questions.get(i).type() == type) {
                            pool.add(i);
                        }
                    }
                    if (requested == 0) {
                        continue;
                    }
                    Collections.shuffle(pool, random);
                    int take = Math.min(requested, pool.size());
                    if (take < requested) {
                        warnings.add("题库不足：[" + type.label() + "] 需要 " + requested
                                + " 道，当前可用 " + pool.size() + " 道，按实际题量组卷并计算满分。");
                    }
                    queue.addAll(pool.subList(0, take));
                    fullScore += take * subject.scoreValue(type);
                }
                examFullScore = fullScore;
            }
            default -> throw new IllegalArgumentException("不支持的组题模式：" + mode);
        }
        return new Plan(queue, examFullScore, warnings);
    }

    /** 题目列表下标必须与 Question.position 一致，乱序只发生在选项层。 */
    public static void validateQuestions(List<Question> questions) {
        if (questions == null) {
            throw new IllegalArgumentException("题目列表不能为空");
        }
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i) == null || questions.get(i).position() != i) {
                throw new IllegalArgumentException("题目列表下标必须与 Question.position 一致，下标=" + i);
            }
        }
    }
}
