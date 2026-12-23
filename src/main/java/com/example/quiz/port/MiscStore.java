package com.example.quiz.port;

/** misc 表的纯 Java 端口：AI 服务配置与累计调用次数。 */
public interface MiscStore {

    MiscConfig load();

    void updateServiceConfig(String encryptedApiKey, String url, String model);

    void incrementCallCount();

    record MiscConfig(int callCount, String apiKey, String url, String model) {
    }
}
