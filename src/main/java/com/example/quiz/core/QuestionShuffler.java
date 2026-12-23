package com.example.quiz.core;

import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 选项乱序器。
 *
 * 与原程序一样只对单选题、多选题打乱选项，但这里按“原选项索引”成对移动，
 * 不通过选项文本反查位置，避免题干中出现重复选项文本时产生歧义。
 */
public final class QuestionShuffler {

    public Question shuffle(Question question, Random random) {
        QuestionType type = question.type();
        if (type != QuestionType.SINGLE && type != QuestionType.MULTIPLE) {
            return question;
        }
        List<String> oldOptions = question.options();
        int visibleCount = question.visibleOptionCount();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < visibleCount; i++) {
            slots.add(i);
        }
        // order[k] 表示“原来第 order[k] 个选项”被移动到 slots[k] 对应的槽位。
        List<Integer> order = new ArrayList<>(slots);
        Collections.shuffle(order, random);

        List<String> newOptions = new ArrayList<>(List.of("", "", "", "", ""));
        List<Integer> newOrigins = new ArrayList<>(question.optionOrigins());
        Map<Integer, Integer> oldZeroBasedToNewOneBased = new HashMap<>();
        for (int k = 0; k < order.size(); k++) {
            int oldIndex = order.get(k);
            int newIndex = slots.get(k);
            newOptions.set(newIndex, oldOptions.get(oldIndex));
            newOrigins.set(newIndex, question.optionOrigin(oldIndex + 1));
            oldZeroBasedToNewOneBased.put(oldIndex, newIndex + 1);
        }

        AnswerKey oldKey = question.answerKey();
        AnswerKey newKey;
        if (type == QuestionType.SINGLE) {
            AnswerKey.Single single = (AnswerKey.Single) oldKey;
            Integer mapped = oldZeroBasedToNewOneBased.get(single.optionIndex() - 1);
            if (mapped == null) {
                throw new IllegalArgumentException(
                        "单选题正确答案指向不可见选项，index=" + question.rawIndex());
            }
            newKey = new AnswerKey.Single(mapped);
        } else {
            AnswerKey.Multiple multiple = (AnswerKey.Multiple) oldKey;
            List<Integer> mapped = new ArrayList<>();
            for (Integer optionIndex : multiple.optionIndexes()) {
                Integer newIndex = oldZeroBasedToNewOneBased.get(optionIndex - 1);
                if (newIndex == null) {
                    throw new IllegalArgumentException(
                            "多选题正确答案指向不可见选项，index=" + question.rawIndex());
                }
                mapped.add(newIndex);
            }
            newKey = new AnswerKey.Multiple(mapped);
        }
        return question.withOptions(newOptions, newKey, newOrigins);
    }
}
