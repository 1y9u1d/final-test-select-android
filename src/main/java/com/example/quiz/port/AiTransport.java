package com.example.quiz.port;

import java.io.IOException;

/** AI chat/completions HTTP 传输端口；纯 Java 引擎不依赖具体 HTTP 客户端。 */
public interface AiTransport {

    /**
     * 发送 JSON 请求体并返回响应体。
     * 非 2xx 响应应抛出 IOException，由纯 Java 服务映射为原网络错误提示。
     */
    String send(String endpointUrl, String apiKey, String requestBody)
            throws IOException, InterruptedException;
}
