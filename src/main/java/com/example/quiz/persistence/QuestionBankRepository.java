package com.example.quiz.persistence;

import com.example.quiz.port.QuestionBankGateway;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 只读访问题库文件。返回原始行，题型答案的语义解析交给 QuestionBankLoader。
 */
public final class QuestionBankRepository implements QuestionBankGateway {
    private final Connection connection;

    public QuestionBankRepository(Connection connection) {
        this.connection = connection;
    }

    /** 对应原程序 SELECT system_version FROM metadata。 */
    @Override
    public String findSystemVersion() {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT system_version FROM metadata")) {
            if (!resultSet.next()) {
                throw new DataAccessException("metadata 表中没有版本记录");
            }
            return Objects.requireNonNullElse(resultSet.getString(1), "");
        } catch (SQLException e) {
            throw new DataAccessException("读取题库版本失败：" + e.getMessage(), e);
        }
    }

    /** 对应原程序 SELECT id,title,test_count,score_val FROM table_headers。 */
    @Override
    public List<QuestionBankGateway.HeaderRow> findHeaders() {
        String sql = "SELECT id, title, test_count, score_val FROM table_headers ORDER BY id";
        List<QuestionBankGateway.HeaderRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rows.add(new QuestionBankGateway.HeaderRow(
                        resultSet.getInt("id"),
                        resultSet.getString("title"),
                        resultSet.getString("test_count"),
                        resultSet.getString("score_val")
                ));
            }
            return List.copyOf(rows);
        } catch (SQLException e) {
            throw new DataAccessException("读取科目表头失败：" + e.getMessage(), e);
        }
    }

    /**
     * 读取指定科目表的全部题目。
     * 原程序用 SELECT * 并依赖元组位置；这里显式列出列并按 index 升序，
     * 保证位置语义稳定。position 由行顺序产生，rawIndex 为原始 index 列值。
     */
    @Override
    public List<QuestionBankGateway.QuestionRow> findQuestions(String subjectTitle) {
        if (subjectTitle == null || subjectTitle.isBlank()) {
            throw new DataAccessException("科目名称为空，无法读取题目表");
        }
        if (!tableExists(subjectTitle)) {
            throw new DataAccessException("科目题目表不存在：" + subjectTitle);
        }
        String quotedTable = quoteIdentifier(subjectTitle);
        String sql = "SELECT \"index\", chapter, type, title, a, b, c, d, e, answer "
                + "FROM " + quotedTable + " ORDER BY \"index\"";
        List<QuestionBankGateway.QuestionRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            int position = 0;
            while (resultSet.next()) {
                rows.add(new QuestionBankGateway.QuestionRow(
                        position++,
                        resultSet.getInt("index"),
                        Objects.requireNonNullElse(resultSet.getString("chapter"), ""),
                        resultSet.getInt("type"),
                        Objects.requireNonNullElse(resultSet.getString("title"), ""),
                        Objects.requireNonNullElse(resultSet.getString("a"), ""),
                        Objects.requireNonNullElse(resultSet.getString("b"), ""),
                        Objects.requireNonNullElse(resultSet.getString("c"), ""),
                        Objects.requireNonNullElse(resultSet.getString("d"), ""),
                        Objects.requireNonNullElse(resultSet.getString("e"), ""),
                        Objects.requireNonNullElse(resultSet.getString("answer"), "")
                ));
            }
            return List.copyOf(rows);
        } catch (SQLException e) {
            throw new DataAccessException("读取科目题目失败：" + subjectTitle + "：" + e.getMessage(), e);
        }
    }

    @Override
    public int countQuestions(String subjectTitle) {
        if (subjectTitle == null || subjectTitle.isBlank()) {
            throw new DataAccessException("科目名称为空，无法统计题量");
        }
        if (!tableExists(subjectTitle)) {
            throw new DataAccessException("科目题目表不存在：" + subjectTitle);
        }
        String sql = "SELECT COUNT(*) FROM " + quoteIdentifier(subjectTitle);
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new DataAccessException("无法统计科目题量：" + subjectTitle);
            }
            return resultSet.getInt(1);
        } catch (SQLException e) {
            throw new DataAccessException("统计科目题量失败：" + subjectTitle + "：" + e.getMessage(), e);
        }
    }

    private boolean tableExists(String name) {
        String sql = "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("检查题目表是否存在失败：" + name, e);
        }
    }

    private static String quoteIdentifier(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

}
