package com.example.quiz.data

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.example.quiz.BuildConfig
import com.example.quiz.core.AiAnalysisEngine
import com.example.quiz.core.AiAnalysisService
import com.example.quiz.core.AnswerBankCodec
import com.example.quiz.core.FernetCipher
import com.example.quiz.core.QuestionBankLoader
import com.example.quiz.core.QuizSessionNavigator
import com.example.quiz.core.StatisticsService
import com.example.quiz.data.local.MiscEntity
import com.example.quiz.data.local.QuizUserDatabase
import com.example.quiz.data.local.UserDataEntity
import com.example.quiz.domain.AnswerKey
import com.example.quiz.domain.PracticeMode
import com.example.quiz.domain.Question
import com.example.quiz.domain.Subject
import com.example.quiz.domain.SubjectStatistics
import com.example.quiz.domain.UserProgress
import com.example.quiz.interaction.InputSource
import com.example.quiz.interaction.OutputSink
import com.example.quiz.persistence.DataAccessException
import com.example.quiz.port.MiscStore
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import java.net.URI
import java.util.Random

data class SubjectSummary(
    val subject: Subject,
    val questionCount: Int,
)

data class BootstrapData(
    val systemVersion: String,
    val subjects: List<SubjectSummary>,
    val hiddenSubjectIds: Set<Int> = emptySet(),
)

data class LoadedSubjectData(
    val loaded: QuestionBankLoader.LoadedSubject,
    val progress: UserProgress,
    val statistics: SubjectStatistics,
    val favorites: Set<Int> = emptySet(),
)

data class SettingsData(
    val bankVersion: String,
    val subjectCount: Int,
    val totalQuestions: Int,
    val importedBank: Boolean,
    val hasApiKey: Boolean,
    val serviceUrl: String,
    val model: String,
    val promptHint: String,
)

/**
 * Android 数据门面：题库只读/导入题库、Room 进度/misc、设置与 AI 使用同一组纯 Java 核心类。
 * 所有可能读写文件、数据库或网络的同步方法都应由 IO 调度器调用。
 */
class QuizRepository(
    private val appContext: Context,
    private val questionBankProvider: QuestionBankLocalProvider,
    private val objectMapper: ObjectMapper,
    private val progressStore: ProgressStoreImpl,
    private val miscStore: MiscStore,
    private val aiAnalysisService: AiAnalysisService,
    private val userDatabase: QuizUserDatabase,
    private val fernetCipher: FernetCipher,
    private val modelCatalog: ModelCatalogClient,
) {
    private val loader: QuestionBankLoader
        get() = QuestionBankLoader(questionBankProvider.getGateway(), objectMapper)

    private val statisticsService = StatisticsService()

    fun loadBootstrap(): BootstrapData {
        val currentLoader = loader
        val gateway = questionBankProvider.getGateway()
        val version = currentLoader.loadSystemVersion()
        val deleted = deletedSubjectIds()
        val subjects = currentLoader.loadSubjects().mapNotNull { subject ->
            if (subject.id() in deleted) return@mapNotNull null
            try {
                SubjectSummary(subject, gateway.countQuestions(subject.title()))
            } catch (e: DataAccessException) {
                // 旧版物理删表若留下不完整表头，不再让整个首页进入加载失败；
                // 跳过无法读取题量的表项，其余题库仍可使用。
                null
            }
        }
        return BootstrapData(version, subjects, hiddenSubjectIds())
    }

    fun loadSubject(subject: Subject): LoadedSubjectData {
        val loaded = loader.load(subject, Random())
        val progress = progressStore.loadOrCreate(subject.id())
        val statistics = statisticsService.compute(subject, loaded.questions().size, progress)
        return LoadedSubjectData(loaded, progress, statistics, progressStore.loadFavorites(subject.id()))
    }

    fun statistics(subject: Subject, totalQuestions: Int, progress: UserProgress): SubjectStatistics =
        statisticsService.compute(subject, totalQuestions, progress)

    fun clearProgress(progress: UserProgress) {
        progress.clear()
        progressStore.clear(progress.subjectId())
    }

    fun callCount(): Int = miscStore.load().callCount

    // ---------------------------------------------------------------------
    // User data export / import
    // ---------------------------------------------------------------------

    /**
     * 导出学习数据 JSON：user_data 的 done/wrong/favorite（各科目一行）和隐藏题库 ID。
     * 不导出 API Key、URL、模型、提示词等 AI 配置；导入时也不会覆盖这些配置。
     */
    fun exportUserData(uri: Uri): UserDataTransferSummary {
        val rows = userDatabase.userDataDao().findAll()
        val hidden = hiddenSubjectIds()
        val deleted = deletedSubjectIds()
        val codec = UserDataBackupCodec(objectMapper)
        val json = try {
            codec.encode(rows, hidden, deleted, BuildConfig.VERSION_NAME)
        } catch (e: DataAccessException) {
            throw e
        } catch (e: Exception) {
            throw DataAccessException("生成用户数据文件失败：${e.message}", e)
        }
        try {
            val output = appContext.contentResolver.openOutputStream(uri, "wt")
                ?: throw DataAccessException("无法打开导出目标文件")
            output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        } catch (e: DataAccessException) {
            throw e
        } catch (e: Exception) {
            throw DataAccessException("写入用户数据文件失败：${e.message}", e)
        }
        return UserDataTransferSummary(rows.size, hidden.size)
    }

    /**
     * 导入并覆盖学习数据（done/wrong/favorite/hidden）；misc 中的 AI 配置保持不变。
     * 会移除 v3.5 的“删除题库”标记，使被删除但仍在题库中的科目随备份恢复。
     */
    fun importUserData(uri: Uri): UserDataTransferSummary {
        val json = try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw DataAccessException("无法打开用户数据文件")
            input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: DataAccessException) {
            throw e
        } catch (e: Exception) {
            throw DataAccessException("读取用户数据文件失败：${e.message}", e)
        }
        val payload = UserDataBackupCodec(objectMapper).decode(json)
        try {
            userDatabase.runInTransaction {
                val dao = userDatabase.userDataDao()
                dao.clearAll()
                for (subject in payload.subjects) {
                    dao.insert(
                        UserDataEntity(
                            subject.subjectId.toLong(),
                            objectMapper.writeValueAsString(subject.done),
                            objectMapper.writeValueAsString(subject.wrong),
                            objectMapper.writeValueAsString(subject.favorite),
                        )
                    )
                }
            }
        } catch (e: DataAccessException) {
            throw e
        } catch (e: Exception) {
            throw DataAccessException("导入用户数据失败：${e.message}", e)
        }
        hiddenPrefs.edit(commit = true) {
            putStringSet(KEY_HIDDEN_SUBJECTS, payload.hiddenSubjectIds.map { it.toString() }.toSet())
            putStringSet(KEY_DELETED_SUBJECTS, payload.deletedSubjectIds.map { it.toString() }.toSet())
        }
        return UserDataTransferSummary(payload.subjects.size, payload.hiddenSubjectIds.size)
    }

    fun newNavigator(
        mode: PracticeMode,
        subject: Subject,
        questions: List<Question>,
        progress: UserProgress,
        random: Random,
    ): QuizSessionNavigator =
        QuizSessionNavigator(mode, subject, questions, progress, progressStore, random)

    /** 收藏题库：收藏题号为 user_data.favorite 中的 1 基位置，队列由收藏顺序/升序列表生成。 */
    fun newFavoriteNavigator(
        subject: Subject,
        questions: List<Question>,
        progress: UserProgress,
        favoriteNumbers: List<Int>,
        random: Random,
    ): QuizSessionNavigator =
        QuizSessionNavigator.favoriteReview(
            subject, questions, progress, progressStore, favoriteNumbers, random
        )

    fun toggleFavorite(subjectId: Int, position: Int): Set<Int> =
        progressStore.toggleFavorite(subjectId, position + 1)

    /** 新可导航会话不再经由 QuizEngine.run；仍直接调用同一 AiAnalysisEngine。 */
    fun analyzeAi(question: Question, subjectTitle: String, input: InputSource, output: OutputSink) {
        aiAnalysisService.analyze(question, subjectTitle, input, output)
    }

    /**
     * 把用户提交的正确选项写回题库对应题目的 answer 列（单/判：原始选项序号；
     * 多选：原始选项序号 JSON 数组；填空：可接受答案字符串 JSON 数组），
     * 并用保留当前选项乱序来源映射的 Question 返回给会话继续判分。
     */
    fun updateQuestionAnswer(subject: Subject, question: Question, correctedKey: AnswerKey): Question {
        val rawAnswer = try {
            AnswerBankCodec.encodeRawAnswer(question, correctedKey)
        } catch (e: Exception) {
            throw DataAccessException("生成题库答案失败：${e.message}", e)
        }
        questionBankProvider.updateAnswer(subject.title(), question.rawIndex(), rawAnswer)
        return question.withAnswerKey(correctedKey)
    }

    // ---------------------------------------------------------------------
    // Home visibility / subject removal
    // ---------------------------------------------------------------------

    private val hiddenPrefs by lazy {
        appContext.getSharedPreferences("quiz_home_visibility", Context.MODE_PRIVATE)
    }

    fun hiddenSubjectIds(): Set<Int> =
        hiddenPrefs.getStringSet(KEY_HIDDEN_SUBJECTS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    fun setSubjectHidden(subjectId: Int, hidden: Boolean) {
        val current = hiddenSubjectIds().toMutableSet()
        if (hidden) current.add(subjectId) else current.remove(subjectId)
        hiddenPrefs.edit { putStringSet(KEY_HIDDEN_SUBJECTS, current.map { it.toString() }.toSet()) }
    }

    private fun clearHiddenSubjects() {
        hiddenPrefs.edit {
            remove(KEY_HIDDEN_SUBJECTS)
            remove(KEY_DELETED_SUBJECTS)
        }
    }

    fun deletedSubjectIds(): Set<Int> =
        hiddenPrefs.getStringSet(KEY_DELETED_SUBJECTS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    private fun setSubjectDeleted(subjectId: Int, deleted: Boolean) {
        val current = deletedSubjectIds().toMutableSet()
        if (deleted) current.add(subjectId) else current.remove(subjectId)
        hiddenPrefs.edit(commit = true) {
            putStringSet(KEY_DELETED_SUBJECTS, current.map { it.toString() }.toSet())
        }
    }

    /**
     * 删除科目：写入永久删除偏好并清除该科目的学习进度/收藏。
     * 不物理 DROP 题库表，避免本地 SQLite 副本留下缺表/表头不一致后首页“加载失败”。
     */
    fun deleteSubject(subject: Subject) {
        setSubjectDeleted(subject.id(), true)
        userDatabase.userDataDao().delete(subject.id())
        setSubjectHidden(subject.id(), false)
    }

    // ---------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------

    fun loadSettingsData(): SettingsData {
        val config = miscStore.load()
        val bootstrap = loadBootstrap()
        return SettingsData(
            bankVersion = bootstrap.systemVersion,
            subjectCount = bootstrap.subjects.size,
            totalQuestions = bootstrap.subjects.sumOf { it.questionCount },
            importedBank = questionBankProvider.isImported(),
            hasApiKey = config.apiKey().isNotBlank(),
            serviceUrl = config.url().ifBlank { AiAnalysisEngine.DEFAULT_BASE_URL },
            model = config.model().ifBlank { AiAnalysisEngine.DEFAULT_MODEL },
            promptHint = readPromptHint(),
        )
    }

    /**
     * API Key 输入非空时重写（Fernet 加密）；留空时保持现有 key。
     * URL 必须是有效的 http/https 地址。模型保留当前值（默认 deepseek-v4-flash）。
     */
    fun saveAiSettings(
        apiKeyInput: String,
        serviceUrlInput: String,
        promptHintInput: String,
    ): SettingsData {
        val config = miscStore.load()
        val url = normalizeServiceUrl(serviceUrlInput)
        val encryptedApiKey = if (apiKeyInput.isNotBlank()) {
            fernetCipher.encrypt(apiKeyInput.trim())
        } else {
            config.apiKey()
        }
        val model = config.model().ifBlank { AiAnalysisEngine.DEFAULT_MODEL }
        miscStore.updateServiceConfig(encryptedApiKey, url, model)
        savePromptHint(promptHintInput)
        return loadSettingsData()
    }

    private fun promptOverrideFile(): File = File(appContext.filesDir, "prompt_override.txt")

    /**
     * AiAnalysisEngine 的 PromptSource 读取/裁剪同一文件内容，并插入在
     * “并给出解题思路。”与“使用Markdown格式输出”之间。
     */
    private fun readPromptHint(): String =
        runCatching {
            val file = promptOverrideFile()
            if (file.isFile) file.readText(Charsets.UTF_8).trim() else ""
        }.getOrDefault("")

    private fun savePromptHint(value: String) {
        try {
            promptOverrideFile().writeText(value.trim(), Charsets.UTF_8)
        } catch (e: Exception) {
            throw DataAccessException("保存大模型提示词失败：${e.message ?: e.javaClass.simpleName}", e)
        }
    }

    fun fetchAvailableModels(): List<String> {
        val config = miscStore.load()
        val apiKey = if (config.apiKey().isBlank()) {
            ""
        } else {
            try {
                fernetCipher.decrypt(config.apiKey())
            } catch (e: FernetCipher.FernetException) {
                throw DataAccessException("API Key 无法解密，请在设置中重新填写", e)
            }
        }
        val url = config.url().ifBlank { AiAnalysisEngine.DEFAULT_BASE_URL }
        return try {
            modelCatalog.listModels(url, apiKey)
        } catch (e: Exception) {
            throw DataAccessException(e.message ?: "拉取可用模型失败", e)
        }
    }

    fun selectModel(model: String): SettingsData {
        val selected = model.trim()
        if (selected.isEmpty()) {
            throw DataAccessException("模型名称不能为空")
        }
        val config = miscStore.load()
        miscStore.updateServiceConfig(config.apiKey(), config.url(), selected)
        return loadSettingsData()
    }

    private fun normalizeServiceUrl(raw: String): String {
        val url = raw.trim().trimEnd('/')
        if (url.isEmpty()) {
            throw DataAccessException("服务 URL 不能为空")
        }
        val parsed = try {
            URI(url)
        } catch (e: Exception) {
            throw DataAccessException("服务 URL 格式无效：$url", e)
        }
        val scheme = parsed.scheme?.lowercase()
        if ((scheme != "http" && scheme != "https") || parsed.host.isNullOrBlank()) {
            throw DataAccessException("服务 URL 必须是有效的 http/https 地址：$url")
        }
        return url
    }

    // ---------------------------------------------------------------------
    // Question bank import / reset
    // ---------------------------------------------------------------------

    /**
     * 导入题库会替换活动题库并清除所有科目的学习进度（避免旧位置指向新题库的错误题目）；
     * AI 配置（API Key / URL / model）保留。校验失败时原题库和进度均不变。
     */
    fun importQuestionBank(uri: Uri): ImportSummary {
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw DataAccessException("无法打开所选题库文件")
        val summary = input.use { questionBankProvider.importDatabase(it) }
        userDatabase.userDataDao().clearAll()
        clearHiddenSubjects()
        return summary
    }

    /** 清除所有数据和设置，恢复全新空用户库与内置题库。不删除应用安装包或日志。 */
    fun clearAllData() {
        userDatabase.clearAllTables()
        userDatabase.miscDao().insert(MiscEntity(1, 0, "", "", ""))
        questionBankProvider.resetToBundled()
        File(appContext.filesDir, "analysis.md").delete()
        promptOverrideFile().delete()
        clearHiddenSubjects()
    }

    private companion object {
        const val KEY_HIDDEN_SUBJECTS = "hidden_subject_ids"
        const val KEY_DELETED_SUBJECTS = "deleted_subject_ids"
    }
}
