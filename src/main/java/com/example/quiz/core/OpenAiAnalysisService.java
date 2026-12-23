package com.example.quiz.core;

import com.example.quiz.domain.Question;
import com.example.quiz.interaction.InputSource;
import com.example.quiz.interaction.OutputSink;
import com.example.quiz.persistence.MiscRepository;
import com.example.quiz.port.AiTransport;
import com.example.quiz.port.AnalysisArchive;
import com.example.quiz.port.MiscStore;
import com.example.quiz.port.PromptSource;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;

/**
 * 桌面 JVM 的 AI 适配器：保留原构造签名，把 JDBC misc、JDK HttpClient 与本地文件
 * 转成纯 Java AiAnalysisEngine 的端口实现。控制台行为与既有测试保持不变。
 */
public final class OpenAiAnalysisService implements AiAnalysisService {
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(180);

    private final AiAnalysisEngine delegate;

    public OpenAiAnalysisService(
            MiscRepository miscRepository,
            ObjectMapper objectMapper,
            FernetCipher fernetCipher,
            Path analysisFile,
            Path promptOverrideFile,
            HttpClient httpClient
    ) {
        MiscStore miscStore = new MiscStore() {
            @Override
            public MiscConfig load() {
                MiscRepository.MiscConfig config = miscRepository.load();
                return new MiscConfig(
                        config.callCount(), config.apiKey(), config.url(), config.model());
            }

            @Override
            public void updateServiceConfig(String encryptedApiKey, String url, String model) {
                miscRepository.updateServiceConfig(encryptedApiKey, url, model);
            }

            @Override
            public void incrementCallCount() {
                miscRepository.incrementCallCount();
            }
        };

        AiTransport aiTransport = (endpointUrl, apiKey, requestBody) -> {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpointUrl))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("AI 接口返回 HTTP " + response.statusCode());
            }
            return response.body();
        };

        AnalysisArchive analysisArchive = markdownBlock -> {
            if (analysisFile.getParent() != null) {
                Files.createDirectories(analysisFile.getParent());
            }
            Files.writeString(
                    analysisFile,
                    markdownBlock,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        };

        PromptSource promptSource = () -> {
            try {
                if (Files.isRegularFile(promptOverrideFile)) {
                    return Files.readString(promptOverrideFile, StandardCharsets.UTF_8).strip();
                }
            } catch (IOException ignored) {
                // 与原程序降级行为一致：读不到覆盖提示词时使用空串。
            }
            return "";
        };

        this.delegate = new AiAnalysisEngine(
                miscStore,
                objectMapper,
                fernetCipher,
                aiTransport,
                analysisArchive,
                promptSource
        );
    }

    @Override
    public void analyze(Question question, String subjectTitle, InputSource input, OutputSink output) {
        delegate.analyze(question, subjectTitle, input, output);
    }
}
