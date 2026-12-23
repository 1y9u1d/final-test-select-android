package com.example.quiz;

import com.example.quiz.core.AiAnalysisEngine;
import com.example.quiz.core.FernetCipher;
import com.example.quiz.domain.AnswerKey;
import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.port.AiTransport;
import com.example.quiz.port.AnalysisArchive;
import com.example.quiz.port.MiscStore;
import com.example.quiz.support.CapturingOutputSink;
import com.example.quiz.support.ScriptedInputSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 Android 端也使用的纯 Java AiAnalysisEngine 端口实现。
 * 测试全部使用内存 fake，不访问网络、文件系统或真实 API Key。
 */
class AiAnalysisEngineTest {
    private static final String AI_CONTENT = "## 解析\n- 测试内容";

    @Test
    void successUsesPortsCountsOnceAndArchivesTheOriginalMarkdownBlock() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
        FakeMiscStore misc = new FakeMiscStore(new MiscStore.MiscConfig(
                0, cipher.encrypt("sk-test"), "https://ai.example.test/", "mock-model"));
        FakeTransport transport = new FakeTransport(successResponse(mapper, AI_CONTENT));
        FakeArchive archive = new FakeArchive();
        ScriptedInputSource input = new ScriptedInputSource().key(InputKey.F5);
        CapturingOutputSink output = new CapturingOutputSink();

        AiAnalysisEngine engine = new AiAnalysisEngine(
                misc, mapper, cipher, transport, archive, () -> "PROMPT-HINT");
        engine.analyze(singleQuestion(), "测试科目", input, output);

        input.assertExhausted();
        assertEquals("https://ai.example.test/chat/completions", transport.endpoint);
        assertEquals("sk-test", transport.apiKey);
        assertTrue(transport.requestBody.contains("\"reasoning_effort\":\"high\""));
        assertTrue(transport.requestBody.contains("PROMPT-HINT"));
        assertTrue(transport.requestBody.contains("你是测试科目科目备考导师"));
        JsonNode request = mapper.readTree(transport.requestBody);
        String systemPrompt = request.path("messages").get(0).path("content").asText();
        assertEquals(
                "你是测试科目科目备考导师，当用户给出相关题目时，务必解释该题目每个选项的对错、"
                        + "并给出解题思路。PROMPT-HINT使用Markdown格式输出，但不要输出表格。",
                systemPrompt);
        assertEquals(1, misc.config.callCount());
        List<OutputEvent.AiContent> contents = output.eventsOfType(OutputEvent.AiContent.class);
        assertEquals(1, contents.size());
        assertEquals(AI_CONTENT, contents.get(0).content());
        assertEquals("\n## 题目：\n[单选题]测试题干\nA:甲\nB:乙\nC:丙\nD:丁\n"
                + "\n## 解析：\n" + AI_CONTENT, archive.saved);
    }

    @Test
    void transportFailureShowsOriginalMessageAndDoesNotCount() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
        FakeMiscStore misc = new FakeMiscStore(new MiscStore.MiscConfig(
                0, cipher.encrypt("sk-test"), "https://ai.example.test", "mock-model"));
        FakeTransport transport = new FakeTransport(new IOException("offline"));
        FakeArchive archive = new FakeArchive();
        ScriptedInputSource input = new ScriptedInputSource().key(InputKey.OTHER);
        CapturingOutputSink output = new CapturingOutputSink();

        new AiAnalysisEngine(misc, mapper, cipher, transport, archive, () -> "")
                .analyze(singleQuestion(), "测试科目", input, output);

        input.assertExhausted();
        assertTrue(output.messages().contains("网络连接错误，已跳过生成！"));
        assertTrue(output.eventsOfType(OutputEvent.AiContent.class).isEmpty());
        assertEquals(0, misc.config.callCount());
        assertNull(archive.saved);
    }

    @Test
    void missingKeyIsEncryptedAndStoredWithOriginalDefaults() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
        FakeMiscStore misc = new FakeMiscStore(
                new MiscStore.MiscConfig(0, "", "", ""));
        FakeTransport transport = new FakeTransport(successResponse(mapper, AI_CONTENT));
        FakeArchive archive = new FakeArchive();
        ScriptedInputSource input = new ScriptedInputSource()
                .text("sk-new")
                .key(InputKey.OTHER);
        CapturingOutputSink output = new CapturingOutputSink();

        new AiAnalysisEngine(misc, mapper, cipher, transport, archive, () -> "")
                .analyze(singleQuestion(), "测试科目", input, output);

        input.assertExhausted();
        assertEquals("https://api.deepseek.com", misc.config.url());
        assertEquals("deepseek-v4-flash", misc.config.model());
        assertEquals("sk-new", cipher.decrypt(misc.config.apiKey()));
        assertTrue(!misc.config.apiKey().contains("sk-new"));
        assertEquals(1, misc.config.callCount());
        assertTrue(output.prompts().stream().anyMatch(p -> p.contains("请输入您的api-key")));
        assertNull(archive.saved);
    }

    private static Question singleQuestion() {
        return new Question(
                0, 7, "第一章", QuestionType.SINGLE, "测试题干",
                List.of("甲", "乙", "丙", "丁", ""),
                new AnswerKey.Single(2)
        );
    }

    private static String successResponse(ObjectMapper mapper, String content) throws Exception {
        ObjectNode root = mapper.createObjectNode();
        ArrayNode choices = root.putArray("choices");
        choices.addObject().putObject("message").put("content", content);
        return mapper.writeValueAsString(root);
    }

    private static final class FakeMiscStore implements MiscStore {
        private MiscStore.MiscConfig config;

        FakeMiscStore(MiscStore.MiscConfig config) {
            this.config = config;
        }

        @Override
        public MiscConfig load() {
            return config;
        }

        @Override
        public void updateServiceConfig(String encryptedApiKey, String url, String model) {
            config = new MiscConfig(config.callCount(), encryptedApiKey, url, model);
        }

        @Override
        public void incrementCallCount() {
            config = new MiscConfig(config.callCount() + 1, config.apiKey(), config.url(), config.model());
        }
    }

    private static final class FakeTransport implements AiTransport {
        private final String response;
        private final IOException failure;
        private String endpoint;
        private String apiKey;
        private String requestBody;

        FakeTransport(String response) {
            this.response = response;
            this.failure = null;
        }

        FakeTransport(IOException failure) {
            this.response = null;
            this.failure = failure;
        }

        @Override
        public String send(String endpointUrl, String apiKey, String requestBody)
                throws IOException {
            this.endpoint = endpointUrl;
            this.apiKey = apiKey;
            this.requestBody = requestBody;
            if (failure != null) throw failure;
            return response;
        }
    }

    private static final class FakeArchive implements AnalysisArchive {
        private String saved;

        @Override
        public void append(String markdownBlock) {
            saved = saved == null ? markdownBlock : saved + markdownBlock;
        }
    }
}
