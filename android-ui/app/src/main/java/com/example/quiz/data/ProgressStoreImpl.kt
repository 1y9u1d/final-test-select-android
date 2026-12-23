package com.example.quiz.data

import com.example.quiz.data.local.UserDataDao
import com.example.quiz.data.local.UserDataEntity
import com.example.quiz.domain.UserProgress
import com.example.quiz.persistence.DataAccessException
import com.example.quiz.port.ProgressStore
import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper

/**
 * Android 用户进度适配器：把 UserProgress 按原 JSON 文本格式写入 Room。
 * 方法为阻塞式（Room 同步 DAO），只允许由 IO / 会话线程调用。
 */
class ProgressStoreImpl(
    private val dao: UserDataDao,
    private val objectMapper: ObjectMapper,
) : ProgressStore {
    private val integerListType = object : TypeReference<List<Int>>() {}

    override fun loadOrCreate(subjectId: Int): UserProgress {
        try {
            val entity = ensureRow(subjectId)
            return UserProgress(
                subjectId,
                parseIntegerList(entity.done, "done", subjectId),
                parseIntegerList(entity.wrong, "wrong", subjectId),
            )
        } catch (e: DataAccessException) {
            throw e
        } catch (e: RuntimeException) {
            throw DataAccessException("读取科目进度失败，subject_id=$subjectId：${e.message}", e)
        }
    }

    override fun save(progress: UserProgress) {
        val doneJson = toIntegerListJson(progress.doneForSerialization())
        val wrongJson = toIntegerListJson(progress.wrongForSerialization())
        try {
            dao.update(progress.subjectId(), doneJson, wrongJson)
        } catch (e: RuntimeException) {
            throw DataAccessException("保存科目进度失败，subject_id=${progress.subjectId()}：${e.message}", e)
        }
    }

    override fun clear(subjectId: Int) {
        try {
            dao.clear(subjectId)
        } catch (e: RuntimeException) {
            throw DataAccessException("清除科目进度失败，subject_id=$subjectId：${e.message}", e)
        }
    }

    /** favorite 与 wrong 一样存储 1 基题号 JSON 数组；不存在 user_data 行时先建立默认行。 */
    fun loadFavorites(subjectId: Int): Set<Int> {
        try {
            val entity = ensureRow(subjectId)
            return parseIntegerList(entity.favorite, "favorite", subjectId).toCollection(LinkedHashSet())
        } catch (e: DataAccessException) {
            throw e
        } catch (e: RuntimeException) {
            throw DataAccessException("读取收藏题号失败，subject_id=$subjectId：${e.message}", e)
        }
    }

    fun toggleFavorite(subjectId: Int, favoriteNumber: Int): Set<Int> {
        if (favoriteNumber < 1) {
            throw DataAccessException("收藏题号必须为正整数：$favoriteNumber")
        }
        try {
            val entity = ensureRow(subjectId)
            val values = parseIntegerList(entity.favorite, "favorite", subjectId)
                .toCollection(LinkedHashSet())
            if (!values.add(favoriteNumber)) {
                values.remove(favoriteNumber)
            }
            val json = toIntegerListJson(values.sorted())
            if (dao.updateFavorite(subjectId, json) != 1) {
                throw DataAccessException("保存收藏题号失败，subject_id=$subjectId")
            }
            return jsonToSet(json, subjectId)
        } catch (e: DataAccessException) {
            throw e
        } catch (e: RuntimeException) {
            throw DataAccessException("保存收藏题号失败，subject_id=$subjectId：${e.message}", e)
        }
    }

    private fun ensureRow(subjectId: Int): UserDataEntity {
        var entity = dao.find(subjectId)
        if (entity == null) {
            dao.insert(UserDataEntity(subjectId.toLong(), "[]", "[]"))
            entity = dao.find(subjectId)
        }
        if (entity == null) {
            throw DataAccessException("初始化科目进度失败，subject_id=$subjectId")
        }
        return entity
    }

    private fun jsonToSet(json: String, subjectId: Int): Set<Int> =
        parseIntegerList(json, "favorite", subjectId).toCollection(LinkedHashSet())

    private fun parseIntegerList(json: String?, field: String, subjectId: Int): List<Int> {
        if (json == null) {
            throw DataAccessException("user_data.$field 为空值，subject_id=$subjectId")
        }
        try {
            val values: List<Int>? = objectMapper.readValue(json, integerListType)
            return values ?: throw DataAccessException(
                "user_data.$field 不是 JSON 数组，subject_id=$subjectId"
            )
        } catch (e: JsonProcessingException) {
            throw DataAccessException(
                "user_data.$field 不是合法的整数 JSON 数组，subject_id=$subjectId：$json",
                e,
            )
        }
    }

    private fun toIntegerListJson(values: List<Int>): String =
        values.joinToString(prefix = "[", postfix = "]", separator = ", ")
}
