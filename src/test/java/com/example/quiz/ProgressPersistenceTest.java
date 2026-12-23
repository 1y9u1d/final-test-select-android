package com.example.quiz;

import com.example.quiz.core.AiAnalysisService;
import com.example.quiz.core.QuestionBankLoader;
import com.example.quiz.core.QuizEngine;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.SessionSummary;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.interaction.InputKey;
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
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressPersistenceTest {
    @TempDir
    Path tempDir;

    private Path questionDb;
    private Path userDb;

    @BeforeEach
    void setUp() throws Exception {
        questionDb = TestDatabases.createFixtureQuestionDb(tempDir);
        userDb = tempDir.resolve("user_data.db");
    }

    @Test
    void answersSurviveCloseAndReopenAndWrongReviewCanCorrectThem() throws Exception {
        // 第一阶段：顺序刷题，多选题答错，其余答对。
        try (DatabaseManager db = open()) {
            new UserDatabaseInitializer(db.userConnection()).initialize();
            QuestionBankLoader loader = TestApplications.loader(db);
            Subject subject = loader.loadSubjects().get(0);
            List<Question> questions = loader.load(subject, new Random(101)).questions();
            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(subject.id());
            AiAnalysisService noAi = (question, subjectTitle, input, output) -> {
                throw new AssertionError("测试中不应触发 AI");
            };
            ScriptedInputSource input = new ScriptedInputSource()
                    .key(TestAnswers.correctKey(questions.get(0)))
                    .text(TestAnswers.wrongMultipleText(questions.get(1)))
                    .key(InputKey.OTHER) // 错题后的继续键
                    .key(TestAnswers.correctKey(questions.get(2)))
                    .text(TestAnswers.correctFillText(questions.get(3)))
                    .key(InputKey.OTHER); // 结算
            QuizEngine engine = new QuizEngine(progressRepository, noAi);

            SessionSummary first = engine.run(
                    PracticeMode.SEQUENTIAL, subject, questions, progress,
                    input, new CapturingOutputSink(), new Random(102));

            input.assertExhausted();
            assertEquals(5, first.score()); // 单选 2 + 判断 1 + 填空 2
            assertEquals(1, first.multipleWrong());
            assertEquals(4, first.totalQuestions());
        }

        // 关闭连接后重新打开，直接读 SQLite 原始文本，确认没有依赖内存状态。
        try (DatabaseManager db = open()) {
            try (PreparedStatement statement = db.userConnection().prepareStatement(
                    "SELECT done, wrong FROM user_data WHERE subject_id=1");
                 ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                assertEquals("[0, 2, 3]", resultSet.getString("done"));
                assertEquals("[2]", resultSet.getString("wrong"));
            }
        }

        // 第二阶段：重开进程，错题集只剩多选题，答对后应从 wrong 移除并加入 done。
        try (DatabaseManager db = open()) {
            new UserDatabaseInitializer(db.userConnection()).initialize();
            QuestionBankLoader loader = TestApplications.loader(db);
            Subject subject = loader.loadSubjects().get(0);
            List<Question> questions = loader.load(subject, new Random(201)).questions();
            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(subject.id());
            assertEquals(List.of(0, 2, 3), progress.done());
            assertEquals(List.of(2), progress.wrong());

            ScriptedInputSource input = new ScriptedInputSource()
                    .text(TestAnswers.correctMultipleText(questions.get(1)))
                    .key(InputKey.OTHER); // 结算
            AiAnalysisService noAi = (question, subjectTitle, in, output) -> {
                throw new AssertionError("测试中不应触发 AI");
            };
            QuizEngine engine = new QuizEngine(progressRepository, noAi);
            SessionSummary second = engine.run(
                    PracticeMode.WRONG_REVIEW, subject, questions, progress,
                    input, new CapturingOutputSink(), new Random(202));

            input.assertExhausted();
            assertEquals(1, second.totalQuestions());
            assertEquals(3, second.score());
            assertEquals(0, second.multipleWrong());
            // 原程序按追加顺序保存 done，因此纠正错题后的新位置 1 追加在末尾。
            assertEquals(List.of(0, 2, 3, 1), progress.done());
            assertTrue(progress.wrong().isEmpty());
        }

        // 再次关闭、重开，验证错题纠正也已持久化。
        try (DatabaseManager db = open()) {
            new UserDatabaseInitializer(db.userConnection()).initialize();
            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(1);
            assertEquals(List.of(0, 2, 3, 1), progress.done());
            assertTrue(progress.wrong().isEmpty());
            try (PreparedStatement statement = db.userConnection().prepareStatement(
                    "SELECT done, wrong FROM user_data WHERE subject_id=1");
                 ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                assertEquals("[0, 2, 3, 1]", resultSet.getString("done"));
                assertEquals("[]", resultSet.getString("wrong"));
            }
        }
    }

    private DatabaseManager open() {
        return DatabaseManager.open(questionDb, userDb);
    }
}
