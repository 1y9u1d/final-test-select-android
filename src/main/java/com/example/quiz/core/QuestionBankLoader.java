package com.example.quiz.core;

import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.Subject;
import com.example.quiz.persistence.DataAccessException;
import com.example.quiz.port.QuestionBankGateway;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 把题库原始行解析成领域对象，并按原程序语义在加载时打乱选项。
 */
public final class QuestionBankLoader {
    private final QuestionBankGateway repository;
    private final ObjectMapper objectMapper;
    private final QuestionShuffler shuffler;
    private final TypeReference<List<Integer>> integerListType = new TypeReference<>() {
    };
    private final TypeReference<List<String>> stringListType = new TypeReference<>() {
    };

    public QuestionBankLoader(QuestionBankGateway repository, ObjectMapper objectMapper) {
        this(repository, objectMapper, new QuestionShuffler());
    }

    public QuestionBankLoader(
            QuestionBankGateway repository,
            ObjectMapper objectMapper,
            QuestionShuffler shuffler
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.shuffler = shuffler;
    }

    public String loadSystemVersion() {
        return repository.findSystemVersion();
    }

    /** 解析 table_headers，得到全部科目及考试配置。 */
    public List<Subject> loadSubjects() {
        List<QuestionBankGateway.HeaderRow> headers = repository.findHeaders();
        List<Subject> subjects = new ArrayList<>();
        for (QuestionBankGateway.HeaderRow header : headers) {
            try {
                List<Integer> testCounts = parseIntegerArray(header.testCountJson());
                List<Integer> scoreValues = parseIntegerArray(header.scoreValueJson());
                subjects.add(new Subject(header.id(), header.title(), testCounts, scoreValues));
            } catch (RuntimeException e) {
                throw new DataAccessException("解析科目表头失败，id=" + header.id() + "：" + e.getMessage(), e);
            }
        }
        return List.copyOf(subjects);
    }

    /**
     * 读取科目全部题目，解析答案并打乱选项。
     * 题目顺序固定为 index 升序，Question.position 为 0 基行位置。
     */
    public LoadedSubject load(Subject subject, Random random) {
        List<QuestionBankGateway.QuestionRow> rows = repository.findQuestions(subject.title());
        List<Question> questions = new ArrayList<>(rows.size());
        for (QuestionBankGateway.QuestionRow row : rows) {
            Question question = parseQuestion(subject.title(), row);
            questions.add(shuffler.shuffle(question, random));
        }
        return new LoadedSubject(subject, questions);
    }

    private Question parseQuestion(String subjectTitle, QuestionBankGateway.QuestionRow row) {
        String context = "科目[" + subjectTitle + "] index=" + row.rawIndex();
        QuestionType type;
        try {
            type = QuestionType.fromCode(row.typeCode());
        } catch (IllegalArgumentException e) {
            throw new DataAccessException(context + " 的题型编码无法识别：" + row.typeCode(), e);
        }

        List<String> options = List.of(
                row.optionA(), row.optionB(), row.optionC(), row.optionD(), row.optionE()
        );
        int visibleCount = switch (type) {
            case SINGLE, MULTIPLE -> row.optionE().isEmpty() ? 4 : 5;
            case JUDGE -> 2;
            case FILL_BLANK -> 0;
        };

        try {
            AnswerKey answerKey;
            switch (type) {
                case SINGLE -> {
                    int index = Integer.parseInt(row.answer().strip());
                    ensureOptionVisible(index, visibleCount, context);
                    answerKey = new AnswerKey.Single(index);
                }
                case JUDGE -> {
                    int index = Integer.parseInt(row.answer().strip());
                    ensureOptionVisible(index, 2, context);
                    answerKey = new AnswerKey.Single(index);
                }
                case MULTIPLE -> {
                    List<Integer> indexes = objectMapper.readValue(row.answer(), integerListType);
                    answerKey = new AnswerKey.Multiple(indexes);
                    for (Integer index : ((AnswerKey.Multiple) answerKey).optionIndexes()) {
                        ensureOptionVisible(index, visibleCount, context);
                    }
                }
                case FILL_BLANK -> {
                    List<String> acceptedAnswers = objectMapper.readValue(row.answer(), stringListType);
                    answerKey = new AnswerKey.FillBlank(acceptedAnswers);
                }
                default -> throw new IllegalStateException("未处理的题型：" + type);
            }
            return new Question(
                    row.position(),
                    row.rawIndex(),
                    row.chapter(),
                    type,
                    row.title(),
                    options,
                    answerKey
            );
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new DataAccessException(context + " 的答案格式非法：" + e.getMessage(), e);
        }
    }

    private static void ensureOptionVisible(int optionIndex, int visibleCount, String context) {
        if (optionIndex < 1 || optionIndex > visibleCount) {
            throw new IllegalArgumentException(
                    context + " 的正确答案指向不可见选项：" + optionIndex + "，可见选项数 " + visibleCount);
        }
    }

    private List<Integer> parseIntegerArray(String json) {
        if (json == null) {
            throw new IllegalArgumentException("JSON 数组为空");
        }
        try {
            List<Integer> values = objectMapper.readValue(json, integerListType);
            if (values == null) {
                throw new IllegalArgumentException("不是 JSON 数组");
            }
            return values;
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("不是合法的整数 JSON 数组：" + json, e);
        }
    }

    public record LoadedSubject(Subject subject, List<Question> questions) {
        public LoadedSubject {
            if (subject == null) {
                throw new IllegalArgumentException("科目不能为空");
            }
            questions = List.copyOf(questions);
            for (int i = 0; i < questions.size(); i++) {
                if (questions.get(i).position() != i) {
                    throw new IllegalArgumentException("题目位置必须与列表下标一致，下标=" + i);
                }
            }
        }
    }
}
