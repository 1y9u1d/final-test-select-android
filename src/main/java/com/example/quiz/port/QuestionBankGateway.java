package com.example.quiz.port;

import java.util.List;

/**
 * 只读题库端口。Android 端读取打包的只读 SQLite 题库，Console 端使用 JDBC。
 * 行 DTO 与原 QuestionBankRepository 中定义保持相同字段，原 loader 解析逻辑无需改变。
 */
public interface QuestionBankGateway {

    String findSystemVersion();

    List<HeaderRow> findHeaders();

    List<QuestionRow> findQuestions(String subjectTitle);

    /** 首页题库列表显示题量使用，不改变任何题目加载或排序语义。 */
    int countQuestions(String subjectTitle);

    record HeaderRow(int id, String title, String testCountJson, String scoreValueJson) {
    }

    record QuestionRow(
            int position,
            int rawIndex,
            String chapter,
            int typeCode,
            String title,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String optionE,
            String answer
    ) {
    }
}
