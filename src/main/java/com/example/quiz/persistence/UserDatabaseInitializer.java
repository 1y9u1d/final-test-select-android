package com.example.quiz.persistence;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 仅负责用户库的幂等初始化。
 * 表结构和默认行必须与原 Python 程序的 CREATE TABLE / seed 完全兼容，
 * 不新增任何表、字段或索引。
 */
public final class UserDatabaseInitializer {
    private final Connection connection;

    public UserDatabaseInitializer(Connection connection) {
        this.connection = connection;
    }

    public void initialize() {
        String createUserData = """
                CREATE TABLE IF NOT EXISTS user_data(
                    subject_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    done TEXT,
                    wrong TEXT)""";
        String createMisc = """
                CREATE TABLE IF NOT EXISTS misc(
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    call_count INTEGER,
                    api_key TEXT,
                    url TEXT,
                    model TEXT)""";
        // 与原程序一致：id=1 的默认行只在不存在时插入，已有 API Key 和调用次数绝不被覆盖。
        String seedMisc = """
                INSERT INTO misc (id, call_count, api_key, url, model)
                VALUES (1, 0, '', '', '')
                ON CONFLICT(id) DO NOTHING""";

        try {
            // 原程序用户库使用 autocommit；确保当前连接不是悬空事务状态。
            if (!connection.getAutoCommit()) {
                connection.setAutoCommit(true);
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute(createUserData);
                statement.execute(createMisc);
                statement.execute(seedMisc);
            }
        } catch (SQLException e) {
            throw new DataAccessException("初始化用户数据库失败：" + e.getMessage(), e);
        }
    }
}
