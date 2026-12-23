package com.example.quiz.support;

import com.example.quiz.console.ConsoleApplication;
import com.example.quiz.core.AiAnalysisService;
import com.example.quiz.core.QuestionBankLoader;
import com.example.quiz.interaction.InputSource;
import com.example.quiz.interaction.OutputSink;
import com.example.quiz.persistence.DatabaseManager;
import com.example.quiz.persistence.MiscRepository;
import com.example.quiz.persistence.ProgressRepository;
import com.example.quiz.persistence.QuestionBankRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Random;

/**
 * 用真实 SQLite 测试库组装 ConsoleApplication。
 */
public final class TestApplications {
    private TestApplications() {
    }

    public static ConsoleApplication create(
            DatabaseManager databaseManager,
            InputSource input,
            OutputSink output,
            AiAnalysisService aiAnalysisService,
            long seed
    ) {
        ObjectMapper objectMapper = new ObjectMapper();
        QuestionBankLoader loader = new QuestionBankLoader(
                new QuestionBankRepository(databaseManager.questionConnection()), objectMapper);
        ProgressRepository progressRepository =
                new ProgressRepository(databaseManager.userConnection(), objectMapper);
        MiscRepository miscRepository = new MiscRepository(databaseManager.userConnection());
        return new ConsoleApplication(
                loader,
                progressRepository,
                miscRepository,
                aiAnalysisService,
                input,
                output,
                new Random(seed)
        );
    }

    public static QuestionBankLoader loader(DatabaseManager databaseManager) {
        return new QuestionBankLoader(
                new QuestionBankRepository(databaseManager.questionConnection()), new ObjectMapper());
    }

    public static ProgressRepository progressRepository(DatabaseManager databaseManager) {
        return new ProgressRepository(databaseManager.userConnection(), new ObjectMapper());
    }
}
