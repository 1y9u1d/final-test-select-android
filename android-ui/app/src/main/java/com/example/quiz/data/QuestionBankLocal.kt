package com.example.quiz.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.core.database.sqlite.transaction
import com.example.quiz.core.QuestionBankLoader
import com.example.quiz.persistence.DataAccessException
import com.example.quiz.port.QuestionBankGateway
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Random

/**
 * 把打包在 assets/databases/question_bank.db 的只读题库安装到 App 私有目录
 * noBackupFilesDir/question_bank.db。SHA-256 标记用于首次拷贝与更新检测。
 */
internal class QuestionBankAssetInstaller(private val context: Context) {
    private val assetPath = "databases/question_bank.db"
    private val targetDir: File = context.noBackupFilesDir
    private val targetFile: File = File(targetDir, "question_bank.db")
    private val markerFile: File = File(targetDir, "question_bank.sha256")
    private val importedPrefix = "imported:"

    fun isImported(): Boolean = runCatching {
        targetFile.isFile && markerFile.isFile &&
            markerFile.readText().trim().startsWith(importedPrefix)
    }.getOrDefault(false)

    fun installIfNeeded(): File {
        try {
            // 用户导入的题库保持在私有目录中，覆盖内置资产，直到“清除所有数据”。
            if (isImported()) {
                return targetFile
            }
            val digest = sha256Asset()
            if (targetFile.isFile && markerFile.isFile &&
                markerFile.readText().trim() == digest
            ) {
                return targetFile
            }
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                throw DataAccessException("无法创建题库私有目录：${targetDir.absolutePath}")
            }
            val temp = File(targetDir, "question_bank.db.tmp")
            context.assets.open(assetPath).use { input ->
                temp.outputStream().use { output -> input.copyTo(output, bufferSize = 16 * 1024) }
            }
            SQLiteDatabase.openDatabase(
                temp.absolutePath, null, SQLiteDatabase.OPEN_READONLY
            ).use { db ->
                db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                    if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                        throw DataAccessException("题库资产校验失败：PRAGMA quick_check 未通过")
                    }
                }
            }
            if (targetFile.exists() && !targetFile.delete()) {
                throw DataAccessException("无法替换旧题库副本")
            }
            if (!temp.renameTo(targetFile)) {
                temp.delete()
                throw DataAccessException("无法安装题库副本")
            }
            markerFile.writeText(digest)
            return targetFile
        } catch (e: DataAccessException) {
            throw e
        } catch (e: Exception) {
            throw DataAccessException("题库初始化失败：${e.message}", e)
        }
    }

    private fun sha256Asset(): String {
        return context.assets.open(assetPath).use { input -> sha256(input) }
    }

    private fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun tempImportFile(): File {
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw DataAccessException("无法创建题库私有目录：${targetDir.absolutePath}")
        }
        return File(targetDir, "question_bank.import.tmp")
    }

    /** 校验成功后调用：替换活动题库，并把 marker 写成 imported:<sha256>，防止启动时被资产覆盖。 */
    fun acceptImported(validatedFile: File) {
        val digest = validatedFile.inputStream().use { sha256(it) }
        if (targetFile.exists() && !targetFile.delete()) {
            throw DataAccessException("无法替换旧题库副本")
        }
        if (!validatedFile.renameTo(targetFile)) {
            throw DataAccessException("无法安装导入的题库")
        }
        markerFile.writeText(importedPrefix + digest)
    }

    /** 删除导入题库和 marker，下一次 getGateway 会从 assets 重新安装内置题库。 */
    fun resetToBundled() {
        if (targetFile.exists() && !targetFile.delete()) {
            throw DataAccessException("无法移除已导入的题库")
        }
        if (markerFile.exists() && !markerFile.delete()) {
            throw DataAccessException("无法重置题库来源标记")
        }
        File(targetDir, "question_bank.import.tmp").delete()
    }
}

/**
 * 动态科目表的 Android SQLite 实现，查询语义与 JDBC QuestionBankRepository 一致。
 * 除读取外，v3.5 增加写 answer（纠错）和删除题库（删表并取消 table_headers 行）的方法；
 * 所有写操作只作用于 App 私有目录的题库副本，不改打包资产。
 */
class QuestionBankGatewayImpl(private val database: SQLiteDatabase) : QuestionBankGateway {

    override fun findSystemVersion(): String {
        return try {
            database.rawQuery("SELECT system_version FROM metadata", null).use { cursor ->
                if (!cursor.moveToFirst()) throw DataAccessException("metadata 表中没有版本记录")
                cursor.getString(0) ?: ""
            }
        } catch (e: SQLiteException) {
            throw DataAccessException("读取题库版本失败：${e.message}", e)
        }
    }

    override fun findHeaders(): List<QuestionBankGateway.HeaderRow> {
        val rows = ArrayList<QuestionBankGateway.HeaderRow>()
        try {
            database.rawQuery(
                "SELECT id, title, test_count, score_val FROM table_headers ORDER BY id", null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    rows.add(
                        QuestionBankGateway.HeaderRow(
                            cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                            cursor.getString(cursor.getColumnIndexOrThrow("title")),
                            cursor.getString(cursor.getColumnIndexOrThrow("test_count")),
                            cursor.getString(cursor.getColumnIndexOrThrow("score_val")),
                        )
                    )
                }
            }
            return rows
        } catch (e: SQLiteException) {
            throw DataAccessException("读取科目表头失败：${e.message}", e)
        }
    }

    override fun findQuestions(subjectTitle: String): List<QuestionBankGateway.QuestionRow> {
        if (subjectTitle.isBlank()) {
            throw DataAccessException("科目名称为空，无法读取题目表")
        }
        if (!tableExists(subjectTitle)) {
            throw DataAccessException("科目题目表不存在：$subjectTitle")
        }
        val quoted = quoteIdentifier(subjectTitle)
        val rows = ArrayList<QuestionBankGateway.QuestionRow>()
        try {
            database.rawQuery(
                "SELECT \"index\", chapter, type, title, a, b, c, d, e, answer " +
                    "FROM $quoted ORDER BY \"index\"",
                null,
            ).use { cursor ->
                var position = 0
                while (cursor.moveToNext()) {
                    rows.add(
                        QuestionBankGateway.QuestionRow(
                            position++,
                            cursor.getInt(cursor.getColumnIndexOrThrow("index")),
                            cursor.getStringOrEmpty("chapter"),
                            cursor.getInt(cursor.getColumnIndexOrThrow("type")),
                            cursor.getStringOrEmpty("title"),
                            cursor.getStringOrEmpty("a"),
                            cursor.getStringOrEmpty("b"),
                            cursor.getStringOrEmpty("c"),
                            cursor.getStringOrEmpty("d"),
                            cursor.getStringOrEmpty("e"),
                            cursor.getStringOrEmpty("answer"),
                        )
                    )
                }
            }
            return rows
        } catch (e: SQLiteException) {
            throw DataAccessException("读取科目题目失败：$subjectTitle：${e.message}", e)
        }
    }

    override fun countQuestions(subjectTitle: String): Int {
        if (subjectTitle.isBlank()) {
            throw DataAccessException("科目名称为空，无法统计题量")
        }
        if (!tableExists(subjectTitle)) {
            throw DataAccessException("科目题目表不存在：$subjectTitle")
        }
        try {
            database.rawQuery(
                "SELECT COUNT(*) FROM ${quoteIdentifier(subjectTitle)}", null
            ).use { cursor ->
                if (!cursor.moveToFirst()) throw DataAccessException("无法统计科目题量：$subjectTitle")
                return cursor.getInt(0)
            }
        } catch (e: SQLiteException) {
            throw DataAccessException("统计科目题量失败：$subjectTitle：${e.message}", e)
        }
    }

    private fun tableExists(name: String): Boolean {
        try {
            database.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(name),
            ).use { cursor ->
                return cursor.moveToFirst()
            }
        } catch (e: SQLiteException) {
            throw DataAccessException("检查题目表是否存在失败：$name", e)
        }
    }

    private fun Cursor.getStringOrEmpty(columnName: String): String =
        getString(getColumnIndexOrThrow(columnName)) ?: ""

    private fun quoteIdentifier(identifier: String): String =
        "\"" + identifier.replace("\"", "\"\"") + "\""

    fun close() {
        database.close()
    }

    /** 把指定题目（按原始 index 定位）的 answer 列改为 rawAnswer；成功返回受影响行数（应为 1）。 */
    fun updateAnswer(subjectTitle: String, rawIndex: Int, rawAnswer: String): Int {
        if (subjectTitle.isBlank()) {
            throw DataAccessException("科目名称为空，无法更新题库答案")
        }
        if (!tableExists(subjectTitle)) {
            throw DataAccessException("科目题目表不存在：$subjectTitle")
        }
        val quoted = quoteIdentifier(subjectTitle)
        try {
            val statement = database.compileStatement(
                "UPDATE $quoted SET answer = ? WHERE \"index\" = ?"
            )
            statement.use { stmt ->
                stmt.bindString(1, rawAnswer)
                stmt.bindLong(2, rawIndex.toLong())
                val changed = stmt.executeUpdateDelete()
                if (changed != 1) {
                    throw DataAccessException(
                        "未找到要纠错的题目：$subjectTitle index=$rawIndex（受影响 $changed 行）"
                    )
                }
                return changed
            }
        } catch (e: DataAccessException) {
            throw e
        } catch (e: SQLiteException) {
            throw DataAccessException("更新题库答案失败：${e.message}", e)
        }
    }

    /** 删除该科目题目表及 table_headers 行；返回是否确实删除了表头记录。 */
    fun deleteSubject(subjectId: Int, subjectTitle: String): Boolean {
        if (subjectTitle.isBlank()) {
            throw DataAccessException("科目名称为空，无法删除题库")
        }
        val quoted = quoteIdentifier(subjectTitle)
        try {
            val changed = database.transaction {
                execSQL("DELETE FROM $quoted")
                val statement = compileStatement("DELETE FROM table_headers WHERE id = ?")
                val changedRows = statement.use { stmt ->
                    stmt.bindLong(1, subjectId.toLong())
                    stmt.executeUpdateDelete()
                }
                execSQL("DROP TABLE IF EXISTS $quoted")
                changedRows
            }
            return changed > 0
        } catch (e: SQLiteException) {
            throw DataAccessException("删除题库失败：$subjectTitle：${e.message}", e)
        }
    }
}

data class ImportSummary(
    val systemVersion: String,
    val subjectCount: Int,
    val questionCount: Int,
)

/** 进程内单例的题库 Gateway；首次访问会在 IO 线程触发资产安装和可写副本打开。 */
class QuestionBankLocalProvider(context: Context) {
    private val appContext = context.applicationContext
    private val installer = QuestionBankAssetInstaller(appContext)
    private var gateway: QuestionBankGatewayImpl? = null

    @Synchronized
    fun getGateway(): QuestionBankGateway {
        gateway?.let { return it }
        val file = installer.installIfNeeded()
        val db = SQLiteDatabase.openDatabase(
            file.absolutePath, null, SQLiteDatabase.OPEN_READWRITE
        )
        return QuestionBankGatewayImpl(db).also { gateway = it }
    }

    @Synchronized
    fun isImported(): Boolean = installer.isImported()

    @Synchronized
    fun updateAnswer(subjectTitle: String, rawIndex: Int, rawAnswer: String) {
        val gatewayImpl = getGateway() as QuestionBankGatewayImpl
        gatewayImpl.updateAnswer(subjectTitle, rawIndex, rawAnswer)
    }

    @Synchronized
    fun deleteSubject(subjectId: Int, subjectTitle: String): Boolean {
        val gatewayImpl = getGateway() as QuestionBankGatewayImpl
        return gatewayImpl.deleteSubject(subjectId, subjectTitle)
    }

    /**
     * 校验并切换用户导入的 database.db（InputStream 由调用方打开和关闭）。
     * 校验覆盖 quick_check、表头、科目加载与所有题目的解析；失败时保留原题库。
     */
    @Synchronized
    fun importDatabase(input: InputStream): ImportSummary {
        val temp = installer.tempImportFile()
        try {
            temp.outputStream().use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
            val summary = validateImportedBank(temp)
            gateway?.close()
            gateway = null
            installer.acceptImported(temp)
            return summary
        } catch (e: DataAccessException) {
            temp.delete()
            throw e
        } catch (e: SQLiteException) {
            temp.delete()
            throw DataAccessException("导入文件不是有效的 SQLite 题库（database.db）", e)
        } catch (e: Exception) {
            temp.delete()
            throw DataAccessException("题库导入失败：${e.message ?: e.javaClass.simpleName}", e)
        }
    }

    private fun validateImportedBank(file: File): ImportSummary {
        return SQLiteDatabase.openDatabase(
            file.absolutePath, null, SQLiteDatabase.OPEN_READONLY
        ).use { db ->
            db.rawQuery("PRAGMA quick_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    throw DataAccessException("导入文件不是有效的 SQLite 题库")
                }
            }
            val gatewayImpl = QuestionBankGatewayImpl(db)
            val loader = QuestionBankLoader(gatewayImpl, ObjectMapper())
            val version = loader.loadSystemVersion()
            val subjects = loader.loadSubjects()
            if (subjects.isEmpty()) {
                throw DataAccessException("导入题库中没有科目")
            }
            var totalQuestions = 0
            for (subject in subjects) {
                val loaded = loader.load(subject, Random())
                if (loaded.questions().isEmpty()) {
                    throw DataAccessException("导入题库的科目为空：${subject.title()}")
                }
                totalQuestions += loaded.questions().size
            }
            ImportSummary(version, subjects.size, totalQuestions)
        }
    }

    /** 清掉导入覆盖，恢复打包资产题库；也会关闭旧只读连接。 */
    @Synchronized
    fun resetToBundled() {
        gateway?.close()
        gateway = null
        installer.resetToBundled()
    }
}
