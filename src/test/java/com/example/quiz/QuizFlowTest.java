package com.example.quiz;

import com.example.quiz.core.AiAnalysisService;
import com.example.quiz.core.AnswerEvaluator;
import com.example.quiz.core.QuestionBankLoader;
import com.example.quiz.core.QuizEngine;
import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.AnswerResult;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.persistence.DatabaseManager;
import com.example.quiz.persistence.ProgressRepository;
import com.example.quiz.persistence.UserDatabaseInitializer;
import com.example.quiz.support.CapturingOutputSink;
import com.example.quiz.support.ScriptedInputSource;
import com.example.quiz.support.TestAnswers;
import com.example.quiz.support.TestApplications;
import com.example.quiz.support.TestDatabases;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuizFlowTest {
    @TempDir
    Path tempDir;

    private Path questionDb;

    @BeforeEach
    void setUp() throws Exception {
        questionDb = TestDatabases.createFixtureQuestionDb(tempDir);
    }

    @Test
    void sequentialFlowScoresAndPersistsDoneAndWrong() throws Exception {
        try (DatabaseManager db = openDatabase()) {
            initialize(db);
            QuestionBankLoader loader = TestApplications.loader(db);
            Subject subject = loader.loadSubjects().get(0);
            List<Question> questions = loader.load(subject, new Random(42)).questions();
            assertEquals(4, questions.size());
            assertEquals(QuestionType.SINGLE, questions.get(0).type());
            assertEquals(QuestionType.MULTIPLE, questions.get(1).type());
            assertEquals(QuestionType.JUDGE, questions.get(2).type());
            assertEquals(QuestionType.FILL_BLANK, questions.get(3).type());

            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(subject.id());
            AtomicInteger aiCalls = new AtomicInteger();
            QuizEngine engine = new QuizEngine(progressRepository, countingAi(aiCalls));
            ScriptedInputSource input = new ScriptedInputSource()
                    .key(TestAnswers.correctKey(questions.get(0)))
                    .text(TestAnswers.correctMultipleText(questions.get(1)))
                    .key(TestAnswers.wrongKey(questions.get(2)))
                    .key(InputKey.OTHER) // 错题后的“按其他键开始下一道”
                    .text(TestAnswers.correctFillText(questions.get(3)))
                    .key(InputKey.OTHER); // 结算后的按任意键继续
            CapturingOutputSink output = new CapturingOutputSink();

            SessionSummary summary = engine.run(
                    PracticeMode.SEQUENTIAL, subject, questions, progress, input, output, new Random(7));

            input.assertExhausted();
            assertEquals(7, summary.score());
            assertEquals(1, summary.singleJudgeWrong());
            assertEquals(0, summary.multipleWrong());
            assertEquals(0, summary.fillBlankWrong());
            assertEquals(4, summary.totalQuestions());
            assertNull(summary.fullScore());
            assertNull(summary.passed());
            assertFalse(summary.isExam());
            assertNotNull(summary.elapsed());
            assertEquals(0, aiCalls.get());

            List<OutputEvent.QuestionShown> shown =
                    output.eventsOfType(OutputEvent.QuestionShown.class);
            assertEquals(4, shown.size());
            assertEquals(1, shown.get(0).ordinal());
            assertEquals(4, shown.get(3).total());

            List<OutputEvent.AnswerEvaluated> evaluated =
                    output.eventsOfType(OutputEvent.AnswerEvaluated.class);
            assertEquals(4, evaluated.size());
            assertTrue(evaluated.get(0).result().correct());
            assertTrue(evaluated.get(1).result().correct());
            assertFalse(evaluated.get(2).result().correct());
            assertEquals("B", evaluated.get(2).result().correctAnswer());
            assertTrue(evaluated.get(3).result().correct());
            assertEquals(1, output.eventsOfType(OutputEvent.SessionSummaryShown.class).size());

            try (PreparedStatement statement = db.userConnection().prepareStatement(
                    "SELECT done, wrong FROM user_data WHERE subject_id=?")) {
                statement.setInt(1, subject.id());
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next());
                    assertEquals("[0, 1, 3]", resultSet.getString("done"));
                    assertEquals("[3]", resultSet.getString("wrong"));
                }
            }
        }
    }

    @Test
    void wrongAnswerThenF1InvokesAiAndKeepsWrongRecord() throws Exception {
        try (DatabaseManager db = openDatabase()) {
            initialize(db);
            QuestionBankLoader loader = TestApplications.loader(db);
            Subject subject = loader.loadSubjects().get(0);
            List<Question> questions = loader.load(subject, new Random(5)).questions();
            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(subject.id());
            progress.markWrong(0);
            progressRepository.save(progress);

            AtomicInteger aiCalls = new AtomicInteger();
            AiAnalysisService fakeAi = (question, subjectTitle, input, output) -> {
                aiCalls.incrementAndGet();
                assertEquals(questions.get(0).rawIndex(), question.rawIndex());
                assertEquals(subject.title(), subjectTitle);
                output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.INFO, "FAKE-AI"));
            };
            ScriptedInputSource input = new ScriptedInputSource()
                    .key(TestAnswers.wrongKey(questions.get(0)))
                    .key(InputKey.F1) // 进入假 AI，不应再消耗额外测试输入
                    .key(InputKey.OTHER); // 结算
            CapturingOutputSink output = new CapturingOutputSink();
            QuizEngine engine = new QuizEngine(progressRepository, fakeAi);

            SessionSummary summary = engine.run(
                    PracticeMode.WRONG_REVIEW, subject, questions, progress, input, output, new Random(9));

            input.assertExhausted();
            assertEquals(1, summary.totalQuestions());
            assertEquals(0, summary.score());
            assertEquals(1, summary.singleJudgeWrong());
            assertEquals(1, aiCalls.get());
            assertTrue(output.hasMessageContaining("FAKE-AI"));
            try (PreparedStatement statement = db.userConnection().prepareStatement(
                    "SELECT done, wrong FROM user_data WHERE subject_id=?")) {
                statement.setInt(1, subject.id());
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next());
                    assertEquals("[]", resultSet.getString("done"));
                    assertEquals("[1]", resultSet.getString("wrong"));
                }
            }
        }
    }

    @Test
    void reciteModeRevealsAnswersAndMarksWrongWithoutScoringOrDone() throws Exception {
        try (DatabaseManager db = openDatabase()) {
            initialize(db);
            QuestionBankLoader loader = TestApplications.loader(db);
            Subject subject = loader.loadSubjects().get(0);
            List<Question> questions = loader.load(subject, new Random(11)).questions();
            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(subject.id());

            AtomicInteger aiCalls = new AtomicInteger();
            ScriptedInputSource input = new ScriptedInputSource();
            for (int i = 0; i < questions.size(); i++) {
                input.key(InputKey.OTHER); // 每题“按Esc以退出”提示下按其他键
            }
            input.key(InputKey.OTHER); // 结算
            CapturingOutputSink output = new CapturingOutputSink();
            QuizEngine engine = new QuizEngine(progressRepository, countingAi(aiCalls));

            SessionSummary summary = engine.run(
                    PracticeMode.RECITE, subject, questions, progress, input, output, new Random(12));

            input.assertExhausted();
            assertEquals(0, summary.score());
            assertEquals(0, summary.singleJudgeWrong());
            assertEquals(0, summary.multipleWrong());
            assertEquals(0, summary.fillBlankWrong());
            assertEquals(4, summary.totalQuestions());
            assertEquals(0, aiCalls.get());
            assertEquals(0, output.eventsOfType(OutputEvent.AnswerEvaluated.class).size());
            assertEquals(4, output.eventsOfType(OutputEvent.CorrectAnswerRevealed.class).size());

            try (PreparedStatement statement = db.userConnection().prepareStatement(
                    "SELECT done, wrong FROM user_data WHERE subject_id=?")) {
                statement.setInt(1, subject.id());
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next());
                    assertEquals("[]", resultSet.getString("done"));
                    assertEquals("[1, 2, 3, 4]", resultSet.getString("wrong"));
                }
            }
        }
    }

    @Test
    void examShortageUsesActualQuestionsForFullScore() throws Exception {
        try (DatabaseManager db = openDatabase()) {
            initialize(db);
            QuestionBankLoader loader = TestApplications.loader(db);
            Subject original = loader.loadSubjects().get(0);
            List<Question> questions = loader.load(original, new Random(21)).questions();
            // 实际每题只有 1 道，但配置要求每类 3 道。
            Subject requestedLarger = new Subject(
                    original.id(), original.title(), List.of(3, 3, 3, 3), List.of(2, 3, 1, 2));
            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(original.id());
            AtomicInteger aiCalls = new AtomicInteger();

            ScriptedInputSource input = new ScriptedInputSource()
                    .key(TestAnswers.correctKey(questions.get(0)))
                    .text(TestAnswers.correctMultipleText(questions.get(1)))
                    .key(TestAnswers.correctKey(questions.get(2)))
                    .text(TestAnswers.correctFillText(questions.get(3)))
                    .key(InputKey.OTHER);
            CapturingOutputSink output = new CapturingOutputSink();
            QuizEngine engine = new QuizEngine(progressRepository, countingAi(aiCalls));

            SessionSummary summary = engine.run(
                    PracticeMode.EXAM, requestedLarger, questions, progress, input, output, new Random(22));

            input.assertExhausted();
            assertEquals(PracticeMode.EXAM, summary.mode());
            assertEquals(8, summary.score());
            assertEquals(8, summary.fullScore());
            assertTrue(summary.passed());
            assertEquals(4, summary.totalQuestions());
            List<String> messages = output.messages();
            assertEquals(4, messages.stream().filter(m -> m.contains("题库不足")).count());
            assertEquals(
                    List.of(1, 2, 3, 4),
                    output.eventsOfType(OutputEvent.QuestionShown.class).stream()
                            .map(event -> event.question().rawIndex())
                            .toList()
            );
        }
    }

    @Test
    void evaluatorNormalizesMultipleChoiceAndMatchesFillBlankAlternatives() {
        Subject subject = new Subject(1, "测试", List.of(1, 1, 1, 1), List.of(2, 3, 1, 2));
        AnswerEvaluator evaluator = new AnswerEvaluator();

        Question multiple = new Question(
                0, 1, "章节", QuestionType.MULTIPLE, "多选",
                List.of("甲", "乙", "丙", "丁", "戊"),
                new AnswerKey.Multiple(List.of(1, 2))
        );
        AnswerResult duplicate = evaluator.evaluateMultiple(multiple, subject, "AA");
        assertFalse(duplicate.correct());
        assertEquals("[无效]", duplicate.userAnswer());
        assertEquals("AB", duplicate.correctAnswer());
        AnswerResult numeric = evaluator.evaluateMultiple(multiple, subject, "1, 2");
        assertTrue(numeric.correct());
        assertEquals("AB", numeric.userAnswer());
        assertEquals(3, numeric.scoreDelta());
        assertTrue(evaluator.evaluateMultiple(multiple, subject, "b a").correct());
        assertFalse(evaluator.evaluateMultiple(multiple, subject, "A,C").correct());
        assertFalse(evaluator.evaluateMultiple(multiple, subject, "ABCD").correct());

        Question fill = new Question(
                1, 2, "章节", QuestionType.FILL_BLANK, "填空",
                List.of("", "", "", "", ""),
                new AnswerKey.FillBlank(List.of("答案一 答案二", "备选 方案"))
        );
        AnswerResult trimmed = evaluator.evaluateFillBlank(fill, subject, "  答案一 答案二  ");
        assertTrue(trimmed.correct());
        assertEquals(2, trimmed.scoreDelta());
        assertTrue(evaluator.evaluateFillBlank(fill, subject, "备选 方案").correct());
        AnswerResult tooShort = evaluator.evaluateFillBlank(fill, subject, "答案一");
        assertFalse(tooShort.correct());
        assertEquals("答案一 答案二 / 备选 方案", tooShort.correctAnswer());
        assertEquals(AnswerResult.ErrorCategory.FILL_BLANK, tooShort.category());

        Question single = new Question(
                2, 3, "章节", QuestionType.SINGLE, "单选",
                List.of("甲", "乙", "丙", "丁", ""),
                new AnswerKey.Single(2)
        );
        AnswerResult wrong = evaluator.evaluateSingleOrJudge(single, subject, InputKey.A);
        assertFalse(wrong.correct());
        assertEquals("A", wrong.userAnswer());
        assertEquals("B", wrong.correctAnswer());
        assertEquals(AnswerResult.ErrorCategory.SINGLE_OR_JUDGE, wrong.category());
        assertEquals(0, wrong.scoreDelta());
        assertTrue(evaluator.evaluateSingleOrJudge(single, subject, InputKey.B).correct());
        AnswerResult invalid = evaluator.evaluateSingleOrJudge(single, subject, InputKey.F1);
        assertFalse(invalid.correct());
        assertEquals("[无效]", invalid.userAnswer());
    }

    private DatabaseManager openDatabase() {
        return DatabaseManager.open(questionDb, tempDir.resolve("user_data.db"));
    }

    private static void initialize(DatabaseManager db) throws SQLException {
        new UserDatabaseInitializer(db.userConnection()).initialize();
    }

    private static AiAnalysisService countingAi(AtomicInteger calls) {
        return (question, subjectTitle, input, output) -> calls.incrementAndGet();
    }
}
