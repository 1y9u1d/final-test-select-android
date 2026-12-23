package com.example.quiz.data

import com.example.quiz.port.AiTransport
import com.example.quiz.port.AnalysisArchive
import com.example.quiz.port.PromptSource
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Android AI HTTP 适配器。仅在会话线程调用；主线程不执行网络。
 * 请求/响应协议、超时及错误提示沿用纯 Java AiAnalysisEngine。
 */
class AndroidAiTransport : AiTransport {
    override fun send(endpointUrl: String, apiKey: String, requestBody: String): String {
        val connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 180_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            connection.outputStream.use { output ->
                output.write(requestBody.toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (status !in 200..299) {
                throw IOException("AI 接口返回 HTTP $status")
            }
            return responseBody
        } finally {
            connection.disconnect()
        }
    }
}

class PrivateAnalysisArchive(private val file: File) : AnalysisArchive {
    override fun append(markdownBlock: String) {
        file.parentFile?.mkdirs()
        file.appendText(markdownBlock, Charsets.UTF_8)
    }
}

class PrivatePromptSource(private val file: File) : PromptSource {
    override fun loadOverride(): String =
        try {
            if (file.isFile) file.readText(Charsets.UTF_8).trim() else ""
        } catch (e: IOException) {
            ""
        }
}
