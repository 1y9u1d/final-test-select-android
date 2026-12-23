package com.example.quiz;

import com.example.quiz.core.QuestionShuffler;
import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionShufflingTest {
    private final QuestionShuffler shuffler = new QuestionShuffler();

    @Test
    void singleChoiceAnswerFollowsOptionAfterShuffle() {
        Question original = new Question(
                0, 10, "章节", QuestionType.SINGLE, "题干",
                List.of("甲", "乙", "丙", "丁", "戊"),
                new AnswerKey.Single(3)
        );

        for (int seed = 0; seed < 200; seed++) {
            Question shuffled = shuffler.shuffle(original, new Random(seed));
            AnswerKey.Single answer = (AnswerKey.Single) shuffled.answerKey();
            assertEquals("丙", shuffled.optionText(answer.optionIndex()));
            assertEquals(5, shuffled.visibleOptionCount());
            assertEquals(sorted(original.options()), sorted(shuffled.options()));
            assertEquals(5, shuffled.options().size());
            for (int displayIndex = 1; displayIndex <= 5; displayIndex++) {
                assertEquals(
                        original.optionText(shuffled.optionOrigin(displayIndex)),
                        shuffled.optionText(displayIndex)
                );
            }
        }
        // 不能修改原对象。
        assertEquals(new AnswerKey.Single(3), original.answerKey());
        assertEquals(List.of("甲", "乙", "丙", "丁", "戊"), original.options());
    }

    @Test
    void multipleChoiceAnswerSetFollowsOptionsAfterShuffle() {
        Question original = new Question(
                0, 11, "章节", QuestionType.MULTIPLE, "多选",
                List.of("甲", "乙", "丙", "丁", "戊"),
                new AnswerKey.Multiple(List.of(1, 3, 5))
        );
        List<String> expectedTexts = List.of("甲", "丙", "戊");
        List<String> expectedTextsSorted = sorted(expectedTexts);

        for (int seed = 0; seed < 200; seed++) {
            Question shuffled = shuffler.shuffle(original, new Random(seed));
            AnswerKey.Multiple answer = (AnswerKey.Multiple) shuffled.answerKey();
            List<String> texts = new ArrayList<>();
            for (Integer index : answer.optionIndexes()) {
                texts.add(shuffled.optionText(index));
            }
            assertEquals(expectedTextsSorted, sorted(texts));
            assertEquals(3, answer.optionIndexes().size());
        }
    }

    @Test
    void missingOptionEStaysHiddenAndShuffleStillWorks() {
        Question original = new Question(
                0, 12, "章节", QuestionType.SINGLE, "无E",
                List.of("甲", "乙", "丙", "丁", ""),
                new AnswerKey.Single(2)
        );
        for (int seed = 0; seed < 50; seed++) {
            Question shuffled = shuffler.shuffle(original, new Random(seed));
            AnswerKey.Single answer = (AnswerKey.Single) shuffled.answerKey();
            assertEquals("乙", shuffled.optionText(answer.optionIndex()));
            assertEquals(4, shuffled.visibleOptionCount());
            assertEquals("", shuffled.options().get(4));
            assertTrue(answer.optionIndex() <= 4);
        }
    }

    @Test
    void judgeAndFillBlankAreNotShuffled() {
        Question judge = new Question(
                0, 13, "章节", QuestionType.JUDGE, "判断",
                List.of("对", "错", "", "", ""),
                new AnswerKey.Single(2)
        );
        Question fill = new Question(
                1, 14, "章节", QuestionType.FILL_BLANK, "填空",
                List.of("", "", "", "", ""),
                new AnswerKey.FillBlank(List.of("答案一", "备选"))
        );
        assertSame(judge, shuffler.shuffle(judge, new Random(1)));
        assertSame(fill, shuffler.shuffle(fill, new Random(1)));
    }

    @Test
    void duplicateOptionTextIsStillHandledByIndexPairing() {
        Question original = new Question(
                0, 15, "章节", QuestionType.SINGLE, "重复选项",
                List.of("重复", "不同", "重复", "其他", ""),
                new AnswerKey.Single(3)
        );
        for (int seed = 0; seed < 100; seed++) {
            Question shuffled = shuffler.shuffle(original, new Random(seed));
            AnswerKey.Single answer = (AnswerKey.Single) shuffled.answerKey();
            assertEquals("重复", shuffled.optionText(answer.optionIndex()));
            assertEquals(4, shuffled.visibleOptionCount());
            // 重复文本不能靠文本匹配来判断原始槽位，来源编号仍必须一一对应。
            for (int displayIndex = 1; displayIndex <= 4; displayIndex++) {
                assertEquals(
                        original.optionText(shuffled.optionOrigin(displayIndex)),
                        shuffled.optionText(displayIndex)
                );
            }
        }
    }

    private static List<String> sorted(List<String> values) {
        List<String> copy = new ArrayList<>(values);
        Collections.sort(copy);
        return copy;
    }
}
