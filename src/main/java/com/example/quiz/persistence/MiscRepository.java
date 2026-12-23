package com.example.quiz.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

/**
 * 读写 misc 表。除 AI 服务配置与 call_count 外，不改变任何字段含义。
 */
public final class MiscRepository {
    private final Connection connection;

    public MiscRepository(Connection connection) {
        this.connection = connection;
    }

    public MiscConfig load() {
        String sql = "SELECT call_count, api_key, url, model FROM misc WHERE id = 1";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new DataAccessException("misc 表缺少 id=1 的配置行");
            }
            return new MiscConfig(
                    resultSet.getInt("call_count"),
                    Objects.requireNonNullElse(resultSet.getString("api_key"), ""),
                    Objects.requireNonNullElse(resultSet.getString("url"), ""),
                    Objects.requireNonNullElse(resultSet.getString("model"), "")
            );
        } catch (SQLException e) {
            throw new DataAccessException("读取 misc 配置失败：" + e.getMessage(), e);
        }
    }

    public void updateServiceConfig(String encryptedApiKey, String url, String model) {
        String sql = "UPDATE misc SET api_key = ?, url = ?, model = ? WHERE id = 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, encryptedApiKey);
            statement.setString(2, url);
            statement.setString(3, model);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("保存 AI 服务配置失败：" + e.getMessage(), e);
        }
    }

    public void incrementCallCount() {
        String sql = "UPDATE misc SET call_count = call_count + 1 WHERE id = 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("更新 AI 调用次数失败：" + e.getMessage(), e);
        }
    }

    public record MiscConfig(int callCount, String apiKey, String url, String model) {
    }
}
