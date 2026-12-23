package com.example.quiz.persistence;

/**
 * 数据库结构、连接或数据内容不符合迁移约定时抛出。
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
