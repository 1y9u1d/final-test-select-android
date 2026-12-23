package com.example.quiz.data

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.LinkedHashSet

/**
 * OpenAI 兼容的 GET {baseUrl}/models 客户端。
 * 读取 data[].id（也容忍 models[] 的字符串/对象形式），只负责网络与解析，
 * 模型选择/保存由 QuizRepository + ViewModel 完成。
 */
class ModelCatalogClient(private val objectMapper: ObjectMapper) {

    fun listModels(baseUrl: String, apiKey: String): List<String> {
        val base = baseUrl.trim().trimEnd('/')
        val endpoint = "$base/models"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            if (apiKey.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
        }
        try {
            val status = connection.responseCode
            val body = readBody(if (status in 200..299) connection.inputStream else connection.errorStream)
            if (status !in 200..299) {
                val detail = body.trim().take(200)
                throw IOException(
                    "拉取模型失败：HTTP $status" + if (detail.isNotEmpty()) "：$detail" else ""
                )
            }
            val models = parseModels(body)
            if (models.isEmpty()) {
                throw IOException("服务未返回可用模型")
            }
            return models
        } finally {
            connection.disconnect()
        }
    }

    private fun parseModels(body: String): List<String> {
        val root = try {
            objectMapper.readTree(body)
        } catch (e: Exception) {
            throw IOException("模型列表响应不是有效 JSON", e)
        }
        val result = LinkedHashSet<String>()
        collectModelIds(root.path("data"), result)
        collectModelIds(root.path("models"), result)
        return result.toList()
    }

    private fun collectModelIds(node: JsonNode, out: MutableSet<String>) {
        if (!node.isArray) return
        for (item in node) {
            val id = when {
                item.isTextual -> item.asText()
                item.isObject -> item.path("id").asText("").ifBlank { item.path("name").asText("") }
                else -> ""
            }
            if (id.isNotBlank()) out.add(id.trim())
        }
    }

    private fun readBody(stream: InputStream?): String {
        if (stream == null) return ""
        return stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
    }
}
