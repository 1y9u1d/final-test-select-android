package com.example.quiz.support;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 测试用题库夹具，结构与真实 database.db 完全一致。
 * 一张科目表包含单选、多选、判断、填空各一道题。
 */
public final class TestDatabases {
    public static final String SUBJECT_TITLE = "测试科目";

    private TestDatabases() {
    }

    /**
     * 在 dir 下创建 database.db，返回其路径。
     */
    public static Path createFixtureQuestionDb(Path dir) throws SQLException {
        Path databaseFile = dir.resolve("database.db");
        try (Connection connection = open(databaseFile); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE metadata(
                        id INTEGER PRIMARY KEY CHECK (id = 1),
                        system_version TEXT,
                        update_date DATETIME)""");
            statement.execute("INSERT INTO metadata (id, system_version, update_date) "
                    + "VALUES (1, 'test-v1', '2026-01-01 00:00:00')");
            statement.execute("""
                    CREATE TABLE table_headers(
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        title TEXT,
                        test_count TEXT,
                        score_val TEXT)""");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO table_headers (id, title, test_count, score_val) VALUES (?, ?, ?, ?)")) {
                insert.setInt(1, 1);
                insert.setString(2, SUBJECT_TITLE);
                insert.setString(3, "[1, 1, 1, 1]");
                insert.setString(4, "[2, 3, 1, 2]");
                insert.executeUpdate();
            }
            statement.execute("CREATE TABLE `" + SUBJECT_TITLE + "`("
                    + "`index` INTEGER PRIMARY KEY NOT NULL, chapter TEXT, type INT, title TEXT, "
                    + "a TEXT, b TEXT, c TEXT, d TEXT, e TEXT, answer TEXT)");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO `" + SUBJECT_TITLE + "` VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                addQuestion(insert, 1, "第一章", 1, "单选：哪个是正确选项？",
                        "错误一", "正确二", "错误三", "错误四", "", "2");
                addQuestion(insert, 2, "第一章", 2, "多选：哪些正确？",
                        "甲", "乙", "丙", "丁", "", "[1, 2]");
                addQuestion(insert, 3, "第二章", 3, "判断：这句话正确吗？",
                        "对", "错", "", "", "", "2");
                addQuestion(insert, 4, "第二章", 4, "填空：第一空和第二空",
                        "", "", "", "", "", "[\"答案一 答案二\", \"备选 方案\"]");
            }
        }
        return databaseFile;
    }

    public static Connection open(Path sqliteFile) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + sqliteFile.toAbsolutePath());
    }

    private static void addQuestion(
            PreparedStatement insert,
            int index,
            String chapter,
            int type,
            String title,
            String a,
            String b,
            String c,
            String d,
            String e,
            String answer
    ) throws SQLException {
        insert.setInt(1, index);
        insert.setString(2, chapter);
        insert.setInt(3, type);
        insert.setString(4, title);
        insert.setString(5, a);
        insert.setString(6, b);
        insert.setString(7, c);
        insert.setString(8, d);
        insert.setString(9, e);
        insert.setString(10, answer);
        insert.executeUpdate();
    }
}
