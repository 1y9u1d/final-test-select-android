package com.example.quiz;

import com.example.quiz.core.FernetCipher;
import com.example.quiz.core.OpenAiAnalysisService;
import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.persistence.DatabaseManager;
import com.example.quiz.persistence.MiscRepository;
import com.example.quiz.persistence.UserDatabaseInitializer;
import com.example.quiz.support.CapturingOutputSink;
import com.example.quiz.support.ScriptedInputSource;
import com.example.quiz.support.TestDatabases;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 用本地回环 HTTP 服务验证 AI 解析迁移后仍遵循原协议与持久化语义，
 * 不访问真实外网、不消耗真实 API Key。
 */
class OpenAiAnalysisServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void successfulAnalysisSendsOriginalProtocolIncrementsCountAndSavesOnF5() throws Exception {
        String aiContent = "## 解析\n- 测试内容";
        try (LocalAiServer server = LocalAiServer.start(200, aiContent)) {
            Path questionDb = TestDatabases.createFixtureQuestionDb(tempDir);
            Path userDb = tempDir.resolve("user_data.db");
            Path analysisFile = tempDir.resolve("out").resolve("analysis.md");
            Path promptOverride = tempDir.resolve("prompt_override.txt");
            Files.writeString(promptOverride, "PROMPT-HINT", StandardCharsets.UTF_8);

            try (DatabaseManager db = DatabaseManager.open(questionDb, userDb)) {
                new UserDatabaseInitializer(db.userConnection()).initialize();
                ObjectMapper mapper = new ObjectMapper();
                FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
                MiscRepository misc = new MiscRepository(db.userConnection());
                misc.updateServiceConfig(
                        cipher.encrypt("sk-test"), server.baseUrl(), "test-model");

                Question question = new Question(
                        0, 7, "第一章", QuestionType.SINGLE, "测试题干",
                        List.of("甲", "乙", "丙", "丁", ""),
                        new AnswerKey.Single(2)
                );
                OpenAiAnalysisService service = new OpenAiAnalysisService(
                        misc, mapper, cipher, analysisFile, promptOverride, HttpClient.newHttpClient());
                ScriptedInputSource input = new ScriptedInputSource().key(InputKey.F5);
                CapturingOutputSink output = new CapturingOutputSink();

                service.analyze(question, "测试科目", input, output);

                input.assertExhausted();
                assertEquals("/chat/completions", server.path().get());
                assertEquals("Bearer sk-test", server.authorization().get());
                JsonNode request = mapper.readTree(server.requestBody().get());
                assertEquals("test-model", request.path("model").asText());
                assertFalse(request.path("stream").asBoolean(true));
                assertEquals("high", request.path("reasoning_effort").asText());
                JsonNode messages = request.path("messages");
                assertEquals(2, messages.size());
                assertTrue(messages.get(0).path("content").asText().contains("你是测试科目科目备考导师"));
                assertTrue(messages.get(0).path("content").asText().contains("PROMPT-HINT"));
                String userPrompt = messages.get(1).path("content").asText();
                assertTrue(userPrompt.contains("题目：[单选题]测试题干"));
                assertTrue(userPrompt.contains("A:甲"));
                assertTrue(userPrompt.contains("答案：['乙']"));

                List<OutputEvent.AiContent> aiContents =
                        output.eventsOfType(OutputEvent.AiContent.class);
                assertEquals(1, aiContents.size());
                assertEquals(aiContent, aiContents.get(0).content());
                assertEquals(7, aiContents.get(0).question().rawIndex());
                assertTrue(output.prompts().stream().anyMatch(prompt -> prompt.contains("按F5保存答案")));

                try (PreparedStatement statement = db.userConnection().prepareStatement(
                        "SELECT call_count, api_key, url, model FROM misc WHERE id=1");
                     ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next());
                    assertEquals(1, resultSet.getInt("call_count"));
                    assertEquals(server.baseUrl(), resultSet.getString("url"));
                    assertEquals("test-model", resultSet.getString("model"));
                    assertEquals("sk-test", cipher.decrypt(resultSet.getString("api_key")));
                }

                String saved = Files.readString(analysisFile, StandardCharsets.UTF_8);
                assertTrue(saved.contains("## 题目：\n[单选题]测试题干\nA:甲\nB:乙\nC:丙\nD:丁\n"));
                assertTrue(saved.endsWith("## 解析：\n" + aiContent));
            }
        }
    }

    @Test
    void serverFailureShowsOriginalMessageAndDoesNotIncrementCount() throws Exception {
        try (LocalAiServer server = LocalAiServer.start(500, "ignored")) {
            Path questionDb = TestDatabases.createFixtureQuestionDb(tempDir);
            Path userDb = tempDir.resolve("user_data.db");
            Path analysisFile = tempDir.resolve("analysis.md");
            Path promptOverride = tempDir.resolve("prompt_override.txt");

            try (DatabaseManager db = DatabaseManager.open(questionDb, userDb)) {
                new UserDatabaseInitializer(db.userConnection()).initialize();
                ObjectMapper mapper = new ObjectMapper();
                FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
                MiscRepository misc = new MiscRepository(db.userConnection());
                misc.updateServiceConfig(
                        cipher.encrypt("sk-test"), server.baseUrl(), "test-model");

                Question question = new Question(
                        0, 8, "第一章", QuestionType.JUDGE, "判断题干",
                        List.of("对", "错", "", "", ""),
                        new AnswerKey.Single(1)
                );
                OpenAiAnalysisService service = new OpenAiAnalysisService(
                        misc, mapper, cipher, analysisFile, promptOverride, HttpClient.newHttpClient());
                // 500 响应走“网络连接错误”分支，服务内部会再读一个继续键。
                ScriptedInputSource input = new ScriptedInputSource().key(InputKey.OTHER);
                CapturingOutputSink output = new CapturingOutputSink();

                service.analyze(question, "测试科目", input, output);

                input.assertExhausted();
                assertTrue(output.eventsOfType(OutputEvent.AiContent.class).isEmpty());
                assertTrue(output.messages().contains("网络连接错误，已跳过生成！"));
                assertFalse(Files.exists(analysisFile));
                try (PreparedStatement statement = db.userConnection().prepareStatement(
                        "SELECT call_count FROM misc WHERE id=1");
                     ResultSet resultSet = statement.executeQuery()) {
                    assertTrue(resultSet.next());
                    assertEquals(0, resultSet.getInt("call_count"));
                }
            }
        }
    }

    private static final class LocalAiServer implements AutoCloseable {
        private final HttpServer server;
        private final AtomicReference<String> requestBody = new AtomicReference<>();
        private final AtomicReference<String> authorization = new AtomicReference<>();
        private final AtomicReference<String> path = new AtomicReference<>();

        private LocalAiServer(HttpServer server) {
            this.server = server;
        }

        static LocalAiServer start(int status, String content) throws IOException {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            ObjectMapper mapper = new ObjectMapper();
            LocalAiServer fixture = new LocalAiServer(server);
            server.createContext("/chat/completions", exchange -> handle(
                    exchange, status, content, mapper, fixture));
            server.start();
            return fixture;
        }

        private static void handle(
                HttpExchange exchange,
                int status,
                String content,
                ObjectMapper mapper,
                LocalAiServer fixture
        ) throws IOException {
            fixture.requestBody.set(new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            fixture.authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            fixture.path.set(exchange.getRequestURI().getPath());

            ObjectNode root = mapper.createObjectNode();
            ArrayNode choices = root.putArray("choices");
            choices.addObject().putObject("message").put("content", content);
            byte[] response = mapper.writeValueAsString(root).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, response.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(response);
            }
        }

        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        AtomicReference<String> requestBody() {
            return requestBody;
        }

        AtomicReference<String> authorization() {
            return authorization;
        }

        AtomicReference<String> path() {
            return path;
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
