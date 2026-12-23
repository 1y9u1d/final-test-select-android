package com.example.quiz;

import com.example.quiz.core.AnswerBankCodec;
import com.example.quiz.core.QuestionShuffler;
import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 纠错答案写入 answer 列时必须先按 optionOrigin 映射回原始选项槽位。 */
class AnswerBankCodecTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final QuestionShuffler shuffler = new QuestionShuffler();

    @Test
    void singleAfterShuffleIsEncodedAsOriginalOptionIndex() {
        Question original = new Question(
                0, 10, "章节", QuestionType.SINGLE, "题干",
                List.of("甲", "乙", "丙", "丁", ""),
                new AnswerKey.Single(2)
        );
        for (int seed = 0; seed < 50; seed++) {
            Question shuffled = shuffler.shuffle(original, new Random(seed));
            AnswerKey.Single corrected = new AnswerKey.Single(3);
            String raw = AnswerBankCodec.encodeRawAnswer(shuffled, corrected);
            assertEquals(String.valueOf(shuffled.optionOrigin(3)), raw);
            assertEquals(shuffled.optionText(3), original.optionText(Integer.parseInt(raw)));
        }
    }

    @Test
    void multipleUsesJsonArrayOfSortedOriginalOptionIndexes() throws Exception {
        Question original = new Question(
                0, 11, "章节", QuestionType.MULTIPLE, "多选",
                List.of("甲", "乙", "丙", "丁", "戊"),
                new AnswerKey.Multiple(List.of(1, 3, 5))
        );
        Question shuffled = shuffler.shuffle(original, new Random(8));
        AnswerKey.Multiple corrected = new AnswerKey.Multiple(List.of(4, 1));
        String raw = AnswerBankCodec.encodeRawAnswer(shuffled, corrected);
        List<Integer> decoded = MAPPER.readValue(raw, new TypeReference<List<Integer>>() {});
        assertEquals(
                List.of(shuffled.optionOrigin(1), shuffled.optionOrigin(4)).stream().sorted().toList(),
                decoded
        );
        assertEquals(List.of(1, 4), corrected.optionIndexes());
    }

    @Test
    void fillBlankUsesJsonStringArray() throws Exception {
        Question fill = new Question(
                0, 12, "章节", QuestionType.FILL_BLANK, "填空",
                List.of("", "", "", "", ""),
                new AnswerKey.FillBlank(List.of("旧答案"))
        );
        String raw = AnswerBankCodec.encodeRawAnswer(
                fill, new AnswerKey.FillBlank(List.of("数据加密")));
        List<String> decoded = MAPPER.readValue(raw, new TypeReference<List<String>>() {});
        assertEquals(List.of("数据加密"), decoded);
    }
}
