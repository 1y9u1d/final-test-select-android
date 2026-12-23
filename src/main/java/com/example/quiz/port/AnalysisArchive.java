package com.example.quiz.port;

import java.io.IOException;

/** AI 解析 Markdown 的追加存储端口（Console 为本地文件，Android 为 filesDir）。 */
public interface AnalysisArchive {

    void append(String markdownBlock) throws IOException;
}
