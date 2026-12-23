package com.example.quiz.persistence;

import com.example.quiz.domain.UserProgress;
import com.example.quiz.port.ProgressStore;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 读写 user_data 表。写入使用自动提交，使每次作答后立刻落盘，
 * 与原程序 user_conn(autocommit=True) 的语义一致。
 */
public final class ProgressRepository implements ProgressStore {
    private final Connection connection;
    private final ObjectMapper objectMapper;
    private final TypeReference<List<Integer>> integerListType = new TypeReference<>() {
    };

    public ProgressRepository(Connection connection, ObjectMapper objectMapper) {
        this.connection = connection;
        this.objectMapper = objectMapper;
    }

    /**
     * 读取进度；不存在时插入 '[]','[]'（对应原 selector 的 INSERT）。
     */
    @Override
    public UserProgress loadOrCreate(int subjectId) {
        UserProgress existing = find(subjectId);
        if (existing != null) {
            return existing;
        }
        String sql = "INSERT INTO user_data (subject_id, done, wrong) VALUES (?, '[]', '[]')";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, subjectId);
            statement.executeUpdate();
            return new UserProgress(subjectId, List.of(), List.of());
        } catch (SQLException e) {
            throw new DataAccessException("初始化科目进度失败，subject_id=" + subjectId + "：" + e.getMessage(), e);
        }
    }

    private UserProgress find(int subjectId) {
        String sql = "SELECT done, wrong FROM user_data WHERE subject_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, subjectId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                List<Integer> done = parseIntegerList(resultSet.getString("done"), "done", subjectId);
                List<Integer> wrong = parseIntegerList(resultSet.getString("wrong"), "wrong", subjectId);
                return new UserProgress(subjectId, done, wrong);
            }
        } catch (SQLException e) {
            throw new DataAccessException("读取科目进度失败，subject_id=" + subjectId + "：" + e.getMessage(), e);
        }
    }

    /**
     * 对应原 save() 中的 UPDATE。JSON 文本使用 Python json.dumps 的空格风格，
     * 例如 [0, 2]，保持现有数据可读且语义一致。
     */
    @Override
    public void save(UserProgress progress) {
        String doneJson = toIntegerListJson(progress.doneForSerialization());
        String wrongJson = toIntegerListJson(progress.wrongForSerialization());
        String sql = "UPDATE user_data SET done = ?, wrong = ? WHERE subject_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, doneJson);
            statement.setString(2, wrongJson);
            statement.setInt(3, progress.subjectId());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("保存科目进度失败，subject_id=" + progress.subjectId() + "：" + e.getMessage(), e);
        }
    }

    /** 对应原 clear()：只清除当前科目，不触碰其他科目。 */
    @Override
    public void clear(int subjectId) {
        String sql = "UPDATE user_data SET done = '[]', wrong = '[]' WHERE subject_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, subjectId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("清除科目进度失败，subject_id=" + subjectId + "：" + e.getMessage(), e);
        }
    }

    private List<Integer> parseIntegerList(String json, String field, int subjectId) {
        if (json == null) {
            throw new DataAccessException("user_data." + field + " 为空值，subject_id=" + subjectId);
        }
        try {
            List<Integer> values = objectMapper.readValue(json, integerListType);
            if (values == null) {
                throw new DataAccessException("user_data." + field + " 不是 JSON 数组，subject_id=" + subjectId);
            }
            return values;
        } catch (JsonProcessingException e) {
            throw new DataAccessException(
                    "user_data." + field + " 不是合法的整数 JSON 数组，subject_id=" + subjectId + "：" + json,
                    e
            );
        }
    }

    private static String toIntegerListJson(List<Integer> values) {
        return values.stream().map(String::valueOf).collect(Collectors.joining(", ", "[", "]"));
    }
}
