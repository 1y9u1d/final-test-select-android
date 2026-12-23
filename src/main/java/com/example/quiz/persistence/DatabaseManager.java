package com.example.quiz.persistence;

import org.sqlite.SQLiteConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 管理题库库（只读）与用户库（读写）两个 JDBC 连接。
 */
public final class DatabaseManager implements AutoCloseable {
    static {
        try {
            // fat jar / 精简运行环境中显式注册驱动，避免依赖 ServiceLoader 扫描失败。
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Connection questionConnection;
    private final Connection userConnection;

    private DatabaseManager(Connection questionConnection, Connection userConnection) {
        this.questionConnection = questionConnection;
        this.userConnection = userConnection;
    }

    public static DatabaseManager open(Path questionDb, Path userDb) {
        Path questionPath = questionDb.toAbsolutePath().normalize();
        Path userPath = userDb.toAbsolutePath().normalize();
        if (!Files.isRegularFile(questionPath)) {
            throw new DataAccessException("题库文件不存在：" + questionPath);
        }
        if (Files.isDirectory(userPath)) {
            throw new DataAccessException("用户数据库路径是目录：" + userPath);
        }
        if (userPath.getParent() != null) {
            try {
                Files.createDirectories(userPath.getParent());
            } catch (IOException e) {
                throw new DataAccessException("无法创建用户数据库目录：" + userPath.getParent(), e);
            }
        }

        Connection questions = null;
        Connection user = null;
        try {
            SQLiteConfig readOnlyConfig = new SQLiteConfig();
            readOnlyConfig.setReadOnly(true);
            Properties readOnlyProperties = readOnlyConfig.toProperties();
            questions = DriverManager.getConnection("jdbc:sqlite:" + questionPath, readOnlyProperties);

            SQLiteConfig userConfig = new SQLiteConfig();
            userConfig.setBusyTimeout(5_000);
            user = DriverManager.getConnection("jdbc:sqlite:" + userPath, userConfig.toProperties());
            return new DatabaseManager(questions, user);
        } catch (SQLException e) {
            closeQuietly(questions);
            closeQuietly(user);
            throw new DataAccessException("打开 SQLite 数据库失败：" + e.getMessage(), e);
        }
    }

    public Connection questionConnection() {
        return questionConnection;
    }

    public Connection userConnection() {
        return userConnection;
    }

    @Override
    public void close() {
        closeQuietly(questionConnection);
        closeQuietly(userConnection);
    }

    private static void closeQuietly(Connection connection) {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // 关闭阶段的异常不覆盖主要业务结果。
            }
        }
    }
}
