package com.example.quiz;

import com.example.quiz.core.FernetCipher;
import com.example.quiz.core.QuestionBankLoader;
import com.example.quiz.domain.Subject;
import com.example.quiz.domain.UserProgress;
import com.example.quiz.persistence.DatabaseManager;
import com.example.quiz.persistence.MiscRepository;
import com.example.quiz.persistence.ProgressRepository;
import com.example.quiz.persistence.UserDatabaseInitializer;
import com.example.quiz.support.TestApplications;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 使用真实题库/用户库副本验证旧数据兼容性；原始文件只参与复制和哈希校验。
 */
class LegacyDatabaseCompatibilityTest {
    // 测试资源是输入题库/用户库的不可变副本，避免运行验收修改 data/ 后导致测试失败。
    private static final Path ORIGINAL_QUESTION_DB =
            Path.of("src", "test", "resources", "legacy", "database.db");
    private static final Path ORIGINAL_USER_DB =
            Path.of("src", "test", "resources", "legacy", "user_data.db");

    @TempDir
    Path tempDir;

    @Test
    void loadsAllLegacySubjectsAndPreservesExistingUserData() throws Exception {
        assertTrue(Files.isRegularFile(ORIGINAL_QUESTION_DB));
        assertTrue(Files.isRegularFile(ORIGINAL_USER_DB));
        String questionHashBefore = sha256(ORIGINAL_QUESTION_DB);
        String userHashBefore = sha256(ORIGINAL_USER_DB);

        Path copiedQuestionDb = tempDir.resolve("database.db");
        Path copiedUserDb = tempDir.resolve("user_data.db");
        Files.copy(ORIGINAL_QUESTION_DB, copiedQuestionDb, StandardCopyOption.REPLACE_EXISTING);
        Files.copy(ORIGINAL_USER_DB, copiedUserDb, StandardCopyOption.REPLACE_EXISTING);

        try (DatabaseManager db = DatabaseManager.open(copiedQuestionDb, copiedUserDb)) {
            // 真实用户库的幂等初始化不得重写已有 API Key、调用次数或进度。
            new UserDatabaseInitializer(db.userConnection()).initialize();

            QuestionBankLoader loader = TestApplications.loader(db);
            assertEquals("v3.3", loader.loadSystemVersion());
            List<Subject> subjects = loader.loadSubjects();
            assertEquals(13, subjects.size());
            assertEquals(
                    List.of(645, 1244, 146, 195, 60, 150, 180, 44, 101, 74, 200, 338, 100),
                    subjects.stream()
                            .map(subject -> {
                                try {
                                    return loader.load(subject, new Random(subject.id())).questions().size();
                                } catch (RuntimeException e) {
                                    throw new AssertionError("加载科目失败：" + subject.title(), e);
                                }
                            })
                            .toList()
            );

            Subject xiGai = subjects.stream()
                    .filter(subject -> subject.id() == 12)
                    .findFirst()
                    .orElseThrow();
            assertEquals("习概", xiGai.title());
            assertEquals(List.of(20, 0, 0, 5), xiGai.testCounts());
            QuestionBankLoader.LoadedSubject loadedXiGai = loader.load(xiGai, new Random(12));
            assertEquals(338, loadedXiGai.questions().size());
            // index 列有空洞：第 11 行（0 基位置 10）的原始 index 是 16。
            assertEquals(16, loadedXiGai.questions().get(10).rawIndex());
            assertEquals(10, loadedXiGai.questions().get(10).position());
            assertEquals(337, loadedXiGai.questions().get(337).position());
            assertEquals(384, loadedXiGai.questions().get(337).rawIndex());

            ProgressRepository progressRepository = TestApplications.progressRepository(db);
            UserProgress progress = progressRepository.loadOrCreate(4);
            assertEquals(List.of(), progress.done());
            assertEquals(List.of(1), progress.wrong());

            MiscRepository.MiscConfig misc = new MiscRepository(db.userConnection()).load();
            assertEquals(1, misc.callCount());
            assertFalse(misc.apiKey().isBlank());
            assertFalse(misc.url().isBlank());
            assertFalse(misc.model().isBlank());
            // 原 user_data.db 中的 Fernet 密文必须能被 Java 实现解开；测试不输出明文。
            FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
            assertFalse(cipher.decrypt(misc.apiKey()).isBlank());

            // 题库连接必须是只读的，防止控制台流程意外写题库。
            assertThrows(SQLException.class, () -> {
                try (var statement = db.questionConnection().createStatement()) {
                    statement.executeUpdate("CREATE TABLE should_not_be_created (id INTEGER)");
                }
            });
        }

        assertEquals(questionHashBefore, sha256(ORIGINAL_QUESTION_DB));
        assertEquals(userHashBefore, sha256(ORIGINAL_USER_DB));
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file)));
    }
}
