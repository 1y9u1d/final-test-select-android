package com.example.quiz;

import com.example.quiz.console.ConsoleApplication;
import com.example.quiz.core.AiAnalysisService;
import com.example.quiz.domain.PracticeMode;
import com.example.quiz.domain.SubjectStatistics;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.persistence.DatabaseManager;
import com.example.quiz.persistence.UserDatabaseInitializer;
import com.example.quiz.support.CapturingOutputSink;
import com.example.quiz.support.ScriptedInputSource;
import com.example.quiz.support.TestApplications;
import com.example.quiz.support.TestDatabases;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleApplicationTest {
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
    void statisticsMenuReadsProgressAndClearOnlyResetsCurrentSubject() throws Exception {
        AiAnalysisService noAi = (question, subjectTitle, input, output) -> {
            throw new AssertionError("统计与清除模式不应调用 AI");
        };
        try (DatabaseManager db = openAndInitialize()) {
            insertProgress(db, 1, "[0, 2]", "[3]");
            insertProgress(db, 99, "[0]", "[]");

            ScriptedInputSource statsInput = new ScriptedInputSource().text("1").text("7");
            CapturingOutputSink statsOutput = new CapturingOutputSink();
            ConsoleApplication statisticsApp =
                    TestApplications.create(db, statsInput, statsOutput, noAi, 3);

            assertEquals(0, statisticsApp.run());
            statsInput.assertExhausted();

            List<OutputEvent.Banner> banners = statsOutput.eventsOfType(OutputEvent.Banner.class);
            assertEquals(1, banners.size());
            assertEquals("test-v1", banners.get(0).version());
            assertEquals(0, banners.get(0).callCount());
            assertEquals(1, statsOutput.eventsOfType(OutputEvent.SubjectList.class).size());

            List<OutputEvent.Menu> menus = statsOutput.eventsOfType(OutputEvent.Menu.class);
            assertEquals(1, menus.size());
            assertEquals(List.of(PracticeMode.values()), menus.get(0).modes());

            List<OutputEvent.StatisticsShown> stats =
                    statsOutput.eventsOfType(OutputEvent.StatisticsShown.class);
            assertEquals(1, stats.size());
            SubjectStatistics statistics = stats.get(0).statistics();
            assertEquals(4, statistics.totalQuestions());
            assertEquals(2, statistics.doneCount());
            assertEquals(1, statistics.wrongCount());
            assertEquals(2, statistics.remainingCount());
            assertEquals(50.0, statistics.completionPercent(), 0.0001);
            assertEquals(0, stats.get(0).callCount());
            assertTrue(statsOutput.eventsOfType(OutputEvent.ClearScreen.class).isEmpty());

            ScriptedInputSource clearInput = new ScriptedInputSource().text("1").text("6");
            CapturingOutputSink clearOutput = new CapturingOutputSink();
            ConsoleApplication clearApp =
                    TestApplications.create(db, clearInput, clearOutput, noAi, 4);
            assertEquals(0, clearApp.run());
            clearInput.assertExhausted();
            assertTrue(clearOutput.hasMessageContaining("已清除"));

            assertEquals("[]", readProgress(db, 1).done());
            assertEquals("[]", readProgress(db, 1).wrong());
            assertEquals("[0]", readProgress(db, 99).done());
            assertEquals("[]", readProgress(db, 99).wrong());
        }
    }

    @Test
    void invalidSubjectAndModeReturnExitCodeOne() throws Exception {
        AiAnalysisService noAi = (question, subjectTitle, input, output) -> {
            throw new AssertionError("无效选择不应调用 AI");
        };
        try (DatabaseManager db = openAndInitialize()) {
            ScriptedInputSource invalidSubject = new ScriptedInputSource().text("abc");
            CapturingOutputSink subjectOutput = new CapturingOutputSink();
            ConsoleApplication app = TestApplications.create(
                    db, invalidSubject, subjectOutput, noAi, 5);
            assertEquals(1, app.run());
            invalidSubject.assertExhausted();
            assertTrue(subjectOutput.hasMessageContaining("无效的科目编号"));

            ScriptedInputSource invalidMode = new ScriptedInputSource().text("1").text("8");
            CapturingOutputSink modeOutput = new CapturingOutputSink();
            ConsoleApplication modeApp = TestApplications.create(
                    db, invalidMode, modeOutput, noAi, 6);
            assertEquals(1, modeApp.run());
            invalidMode.assertExhausted();
            assertTrue(modeOutput.hasMessageContaining("无效的模式编号"));
        }
    }

    private DatabaseManager openAndInitialize() throws Exception {
        DatabaseManager db = DatabaseManager.open(questionDb, userDb);
        new UserDatabaseInitializer(db.userConnection()).initialize();
        return db;
    }

    private static void insertProgress(DatabaseManager db, int subjectId, String done, String wrong)
            throws Exception {
        try (PreparedStatement statement = db.userConnection().prepareStatement(
                "INSERT INTO user_data (subject_id, done, wrong) VALUES (?, ?, ?)")) {
            statement.setInt(1, subjectId);
            statement.setString(2, done);
            statement.setString(3, wrong);
            statement.executeUpdate();
        }
    }

    private static ProgressRow readProgress(DatabaseManager db, int subjectId) throws Exception {
        try (PreparedStatement statement = db.userConnection().prepareStatement(
                "SELECT done, wrong FROM user_data WHERE subject_id=?")) {
            statement.setInt(1, subjectId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new AssertionError("缺少进度记录：" + subjectId);
                }
                return new ProgressRow(resultSet.getString("done"), resultSet.getString("wrong"));
            }
        }
    }

    private record ProgressRow(String done, String wrong) {
    }
}
