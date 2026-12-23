package com.example.quiz;

import com.example.quiz.persistence.UserDatabaseInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseInitializerTest {
    @TempDir
    Path tempDir;

    @Test
    void createsOriginalSchemaAndSeedsMiscRow() throws Exception {
        Path userDb = tempDir.resolve("user_data.db");
        try (Connection connection = com.example.quiz.support.TestDatabases.open(userDb)) {
            new UserDatabaseInitializer(connection).initialize();

            List<String> tables = new ArrayList<>();
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT name FROM sqlite_master WHERE type='table' ORDER BY name")) {
                while (resultSet.next()) {
                    tables.add(resultSet.getString(1));
                }
            }
            assertTrue(tables.contains("user_data"));
            assertTrue(tables.contains("misc"));

            assertEquals(List.of("subject_id", "done", "wrong"), columnNames(connection, "user_data"));
            assertEquals(List.of("id", "call_count", "api_key", "url", "model"), columnNames(connection, "misc"));
            assertEquals(List.of("subject_id"), primaryKeyColumns(connection, "user_data"));
            assertEquals(List.of("id"), primaryKeyColumns(connection, "misc"));

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT id, call_count, api_key, url, model FROM misc")) {
                assertTrue(resultSet.next());
                assertEquals(1, resultSet.getInt("id"));
                assertEquals(0, resultSet.getInt("call_count"));
                assertEquals("", resultSet.getString("api_key"));
                assertEquals("", resultSet.getString("url"));
                assertEquals("", resultSet.getString("model"));
            }
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM user_data")) {
                assertTrue(resultSet.next());
                assertEquals(0, resultSet.getInt(1));
            }

            // misc 是原程序中的单行表，id=2 必须被 CHECK 约束拒绝。
            assertThrows(Exception.class, () -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("INSERT INTO misc (id, call_count, api_key, url, model) "
                            + "VALUES (2, 0, '', '', '')");
                }
            });
        }
    }

    @Test
    void repeatedInitializationPreservesExistingMiscAndProgress() throws Exception {
        Path userDb = tempDir.resolve("user_data.db");
        try (Connection connection = com.example.quiz.support.TestDatabases.open(userDb)) {
            UserDatabaseInitializer initializer = new UserDatabaseInitializer(connection);
            initializer.initialize();
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("UPDATE misc SET call_count=7, api_key='cipher', "
                        + "url='https://example.invalid', model='model-x' WHERE id=1");
                statement.executeUpdate("INSERT INTO user_data (subject_id, done, wrong) "
                        + "VALUES (4, '[0, 1]', '[2]')");
            }

            initializer.initialize();
            initializer.initialize();

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT call_count, api_key, url, model FROM misc WHERE id=1")) {
                assertTrue(resultSet.next());
                assertEquals(7, resultSet.getInt("call_count"));
                assertEquals("cipher", resultSet.getString("api_key"));
                assertEquals("https://example.invalid", resultSet.getString("url"));
                assertEquals("model-x", resultSet.getString("model"));
            }
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(
                         "SELECT done, wrong FROM user_data WHERE subject_id=4")) {
                assertTrue(resultSet.next());
                assertEquals("[0, 1]", resultSet.getString("done"));
                assertEquals("[2]", resultSet.getString("wrong"));
            }
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM user_data")) {
                assertTrue(resultSet.next());
                assertEquals(1, resultSet.getInt(1));
            }
        }
    }

    private static List<String> columnNames(Connection connection, String table) throws Exception {
        List<String> names = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (resultSet.next()) {
                names.add(resultSet.getString("name"));
            }
        }
        return names;
    }

    private static List<String> primaryKeyColumns(Connection connection, String table) throws Exception {
        List<String> names = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("PRAGMA table_info(" + table + ")")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    if (resultSet.getInt("pk") > 0) {
                        names.add(resultSet.getString("name"));
                    }
                }
            }
        }
        return names;
    }
}
