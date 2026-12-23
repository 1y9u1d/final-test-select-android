package com.example.quiz.core;

import com.example.quiz.domain.Question;
import com.example.quiz.domain.QuestionType;
import com.example.quiz.interaction.InputKey;
import com.example.quiz.interaction.InputSource;
import com.example.quiz.interaction.OutputEvent;
import com.example.quiz.interaction.OutputSink;
import com.example.quiz.port.AiTransport;
import com.example.quiz.port.AnalysisArchive;
import com.example.quiz.port.MiscStore;
import com.example.quiz.port.PromptSource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AI 解析的纯 Java 用例：保留原 OpenAiAnalysisService 的交互协议、提示词、
 * API Key 加密/配置语义、调用次数与失败提示；网络/文件/配置通过端口注入。
 */
public final class AiAnalysisEngine implements AiAnalysisService {
    public static final String DEFAULT_MODEL = "deepseek-v4-flash";
    public static final String DEFAULT_BASE_URL = "https://api.deepseek.com";
    private static final String NETWORK_ERROR_MESSAGE = "网络连接错误，已跳过生成！";

    private final MiscStore miscStore;
    private final ObjectMapper objectMapper;
    private final FernetCipher fernetCipher;
    private final AiTransport aiTransport;
    private final AnalysisArchive analysisArchive;
    private final PromptSource promptSource;

    public AiAnalysisEngine(
            MiscStore miscStore,
            ObjectMapper objectMapper,
            FernetCipher fernetCipher,
            AiTransport aiTransport,
            AnalysisArchive analysisArchive,
            PromptSource promptSource
    ) {
        this.miscStore = miscStore;
        this.objectMapper = objectMapper;
        this.fernetCipher = fernetCipher;
        this.aiTransport = aiTransport;
        this.analysisArchive = analysisArchive;
        this.promptSource = promptSource;
    }

    @Override
    public void analyze(Question question, String subjectTitle, InputSource input, OutputSink output) {
        output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.INFO, "解析生成中……"));
        AiSettings settings = resolveSettings(input, output);

        String content;
        try {
            content = requestAnalysis(settings, question, subjectTitle);
        } catch (InterruptedException e) {
            // 与原 Python/Java 实现一致：网络失败提示并等待继续，同时恢复中断标记。
            handleNetworkFailure(input, output);
            Thread.currentThread().interrupt();
            return;
        } catch (IOException | IllegalArgumentException e) {
            handleNetworkFailure(input, output);
            return;
        }

        // 只有成功拿到模型内容后才增加 call_count，和原程序一致。
        miscStore.incrementCallCount();
        output.emit(new OutputEvent.ClearScreen());
        output.emit(new OutputEvent.AiContent(question, content));
        output.emit(new OutputEvent.Prompt("按F5保存答案至analysis.md\n按任意键继续..."));
        InputKey key = input.readKey();
        if (key == InputKey.F5) {
            saveAnalysis(question, content, output);
        }
    }

    private AiSettings resolveSettings(InputSource input, OutputSink output) {
        MiscStore.MiscConfig config = miscStore.load();
        String encryptedApiKey = config.apiKey() == null ? "" : config.apiKey().strip();
        String url = config.url() == null ? "" : config.url().strip();
        String model = config.model() == null ? "" : config.model().strip();
        if (encryptedApiKey.isEmpty() || url.isEmpty() || model.isEmpty()) {
            return promptForApiKey(input, output);
        }
        try {
            String apiKey = fernetCipher.decrypt(encryptedApiKey);
            return new AiSettings(apiKey, url, model);
        } catch (FernetCipher.FernetException e) {
            output.emit(new OutputEvent.Message(
                    OutputEvent.MessageLevel.ERROR, "api-key损坏，请重新输入！"));
            return promptForApiKey(input, output);
        }
    }

    private AiSettings promptForApiKey(InputSource input, OutputSink output) {
        output.emit(new OutputEvent.Prompt(
                "当前版本仅支持" + DEFAULT_MODEL + "，请输入您的api-key（输入后回车）："));
        String apiKey = input.readText().strip();
        String encrypted = fernetCipher.encrypt(apiKey);
        // 与原程序一致：新 Key 使用默认模型和默认地址覆盖 misc 中的三列。
        miscStore.updateServiceConfig(encrypted, DEFAULT_BASE_URL, DEFAULT_MODEL);
        return new AiSettings(apiKey, DEFAULT_BASE_URL, DEFAULT_MODEL);
    }

    private String requestAnalysis(AiSettings settings, Question question, String subjectTitle)
            throws IOException, InterruptedException {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("model", settings.model());
        ArrayNode messages = payload.putArray("messages");
        messages.addObject()
                .put("role", "system")
                .put("content", buildSystemPrompt(subjectTitle));
        messages.addObject()
                .put("role", "user")
                .put("content", buildUserPrompt(question));
        payload.put("stream", false);
        payload.put("reasoning_effort", "high");

        String baseUrl = settings.baseUrl().replaceAll("/+$", "");
        String endpointUrl = baseUrl + "/chat/completions";
        String responseBody = aiTransport.send(
                endpointUrl,
                settings.apiKey(),
                objectMapper.writeValueAsString(payload)
        );
        JsonNode root = objectMapper.readTree(responseBody);
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            throw new IOException("AI 接口响应缺少 choices");
        }
        JsonNode contentNode = choices.get(0).path("message").path("content");
        String content = contentNode.isTextual() ? contentNode.asText() : "";
        if (content.isBlank()) {
            throw new IOException("AI 接口响应缺少 message.content");
        }
        return content;
    }

    private void handleNetworkFailure(InputSource input, OutputSink output) {
        output.emit(new OutputEvent.Message(OutputEvent.MessageLevel.ERROR, NETWORK_ERROR_MESSAGE));
        output.emit(new OutputEvent.Prompt("按任意键继续..."));
        input.readKey();
    }

    private String buildSystemPrompt(String subjectTitle) {
        return "你是" + subjectTitle + "科目备考导师，当用户给出相关题目时，务必解释该题目每个选项的对错、"
                + "并给出解题思路。" + promptSource.loadOverride() + "使用Markdown格式输出，但不要输出表格。";
    }

    private String buildUserPrompt(Question question) {
        String typeLabel = "[" + question.type().label() + "]";
        return "题目：" + typeLabel + question.title() + "\n"
                + optionsTextForPrompt(question)
                + "答案：" + pythonList(question.correctAnswerContents());
    }

    /**
     * 展示与提示词使用的选项文本。单选/多选为 A–D（E 非空才包含 E），
     * 判断题为固定的 A:对 / B:错，填空题没有选项。每个选项后带换行。
     */
    private String optionsTextForPrompt(Question question) {
        QuestionType type = question.type();
        if (type == QuestionType.FILL_BLANK) {
            return "";
        }
        if (type == QuestionType.JUDGE) {
            return "A:对\nB:错\n";
        }
        StringBuilder builder = new StringBuilder();
        int count = question.hasOptionE() ? 5 : 4;
        for (int i = 1; i <= count; i++) {
            builder.append(AnswerEvaluator.letter(i))
                    .append(':')
                    .append(question.optionText(i))
                    .append('\n');
        }
        return builder.toString();
    }

    private static String pythonList(List<String> values) {
        return values.stream()
                .map(value -> "'" + value.replace("\\", "\\\\").replace("'", "\\'") + "'")
                .collect(Collectors.joining(", ", "[", "]"));
    }

    private void saveAnalysis(Question question, String content, OutputSink output) {
        String typeLabel = "[" + question.type().label() + "]";
        // 原程序格式：\n## 题目：\n[tp]题干\n{options}\n## 解析：\n{content}
        String block = "\n## 题目：\n" + typeLabel + question.title() + "\n"
                + optionsTextForPrompt(question)
                + "\n## 解析：\n" + content;
        try {
            analysisArchive.append(block);
        } catch (IOException e) {
            output.emit(new OutputEvent.Message(
                    OutputEvent.MessageLevel.ERROR, "保存解析失败：" + e.getMessage()));
        }
    }

    private record AiSettings(String apiKey, String baseUrl, String model) {
    }
}
