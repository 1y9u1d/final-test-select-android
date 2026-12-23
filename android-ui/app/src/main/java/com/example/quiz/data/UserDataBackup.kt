package com.example.quiz.data

import com.example.quiz.data.local.UserDataEntity
import com.example.quiz.persistence.DataAccessException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.time.Instant

/** 用户数据导出/导入的摘要（用于成功提示）。 */
data class UserDataTransferSummary(
    val subjectCount: Int,
    val hiddenCount: Int,
)

internal data class UserDataBackupData(
    val subjects: List<UserDataBackupSubject>,
    val hiddenSubjectIds: Set<Int>,
    val deletedSubjectIds: Set<Int>,
)

internal data class UserDataBackupSubject(
    val subjectId: Int,
    val done: List<Int>,
    val wrong: List<Int>,
    val favorite: List<Int>,
)

/**
 * 用户学习数据 JSON（v1）：只包含 user_data 的 done/wrong/favorite 与隐藏题库 ID，
 * 不出向导出的 API Key、URL、模型或提示词。schemaVersion/appVersion/exportedAt 仅用于说明。
 */
internal class UserDataBackupCodec(private val mapper: ObjectMapper) {
    fun encode(
        rows: List<UserDataEntity>,
        hiddenSubjectIds: Set<Int>,
        deletedSubjectIds: Set<Int>,
        appVersion: String,
    ): String {
        val root: ObjectNode = mapper.createObjectNode()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("appVersion", appVersion)
        root.put("exportedAt", Instant.now().toString())
        root.set<ArrayNode>("hiddenSubjectIds", intArray(hiddenSubjectIds.sorted()))
        root.set<ArrayNode>("deletedSubjectIds", intArray(deletedSubjectIds.sorted()))
        val subjects = root.putArray("subjects")
        for (row in rows.sortedBy { it.subjectId }) {
            if (row.subjectId < 1 || row.subjectId > Int.MAX_VALUE) {
                throw DataAccessException("user_data 存在无效 subject_id：${row.subjectId}")
            }
            val node = subjects.addObject()
            node.put("subjectId", row.subjectId.toInt())
            node.set<ArrayNode>("done", intArray(parseIntList(row.done, "done", minValue = 0, row.subjectId)))
            node.set<ArrayNode>("wrong", intArray(parseIntList(row.wrong, "wrong", minValue = 1, row.subjectId)))
            node.set<ArrayNode>(
                "favorite",
                intArray(parseIntList(row.favorite, "favorite", minValue = 1, row.subjectId)),
            )
        }
        return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root)
    }

    fun decode(json: String): UserDataBackupData {
        if (json.length > MAX_BACKUP_CHARS) {
            throw DataAccessException("用户数据文件过大，已拒绝导入")
        }
        val root = try {
            mapper.readTree(json)
        } catch (e: Exception) {
            throw DataAccessException("用户数据文件不是有效的 JSON：${e.message}", e)
        }
        if (root == null || !root.isObject) {
            throw DataAccessException("用户数据文件结构无效：根节点必须是对象")
        }
        val schema = root.get("schemaVersion")
        if (schema == null || !schema.isIntegralNumber || schema.intValue() != SCHEMA_VERSION) {
            throw DataAccessException("不支持的用户数据备份版本")
        }
        val subjectsNode = root.get("subjects")
        if (subjectsNode == null || !subjectsNode.isArray) {
            throw DataAccessException("用户数据文件缺少 subjects 数组")
        }
        val seenIds = HashSet<Int>()
        val subjects = ArrayList<UserDataBackupSubject>()
        for (node in subjectsNode) {
            if (!node.isObject) throw DataAccessException("subjects 中存在非对象项")
            val idNode = node.get("subjectId")
            if (idNode == null || !idNode.isIntegralNumber || !idNode.canConvertToInt()) {
                throw DataAccessException("subjects 中存在无效 subjectId")
            }
            val subjectId = idNode.intValue()
            if (subjectId <= 0) throw DataAccessException("subjectId 必须为正整数：$subjectId")
            if (!seenIds.add(subjectId)) throw DataAccessException("subjects 中存在重复 subjectId：$subjectId")
            subjects.add(
                UserDataBackupSubject(
                    subjectId = subjectId,
                    done = intListField(node, "done", "subjectId=$subjectId", minValue = 0),
                    wrong = intListField(node, "wrong", "subjectId=$subjectId", minValue = 1),
                    favorite = intListField(
                        node, "favorite", "subjectId=$subjectId", minValue = 1, optional = true
                    ),
                )
            )
        }
        val hiddenNode = root.get("hiddenSubjectIds")
        val hidden = if (hiddenNode == null) {
            emptySet()
        } else {
            decodeIntArray(hiddenNode, "hiddenSubjectIds", minValue = 1).toSet()
        }
        val deletedNode = root.get("deletedSubjectIds")
        val deleted = if (deletedNode == null) {
            emptySet()
        } else {
            decodeIntArray(deletedNode, "deletedSubjectIds", minValue = 1).toSet()
        }
        return UserDataBackupData(subjects, hidden, deleted)
    }

    private fun parseIntList(
        json: String?,
        field: String,
        minValue: Int,
        subjectId: Long,
    ): List<Int> {
        if (json == null) {
            throw DataAccessException("user_data.$field 为空值，subject_id=$subjectId")
        }
        val node = try {
            mapper.readTree(json)
        } catch (e: Exception) {
            throw DataAccessException("user_data.$field 不是合法 JSON 数组，subject_id=$subjectId", e)
        }
        return decodeIntArray(node, "user_data.$field (subject_id=$subjectId)", minValue)
    }

    private fun intListField(
        obj: JsonNode,
        field: String,
        context: String,
        minValue: Int,
        optional: Boolean = false,
    ): List<Int> {
        val node = obj.get(field)
        if (node == null && optional) return emptyList()
        if (node == null) throw DataAccessException("用户数据缺少 $field 字段（$context）")
        return decodeIntArray(node, "$field ($context)", minValue)
    }

    private fun decodeIntArray(node: JsonNode?, field: String, minValue: Int): List<Int> {
        if (node == null || !node.isArray) {
            throw DataAccessException("$field 必须是 JSON 整数数组")
        }
        val values = LinkedHashSet<Int>()
        for (item in node) {
            if (!item.isIntegralNumber || !item.canConvertToInt()) {
                throw DataAccessException("$field 只能包含整数题号")
            }
            val value = item.intValue()
            if (value < minValue) {
                throw DataAccessException("$field 中的题号越界：$value")
            }
            if (!values.add(value)) {
                throw DataAccessException("$field 中存在重复题号：$value")
            }
        }
        return values.toList()
    }

    private fun intArray(values: List<Int>): ArrayNode =
        mapper.createArrayNode().also { array -> values.forEach { array.add(it) } }

    private companion object {
        const val SCHEMA_VERSION = 1
        const val MAX_BACKUP_CHARS = 5_000_000
    }
}
