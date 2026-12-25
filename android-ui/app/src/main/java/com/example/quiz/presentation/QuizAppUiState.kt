package com.example.quiz.presentation

import com.example.quiz.ui.model.PracticeResultUiState
import com.example.quiz.ui.model.QuizUiState
import com.example.quiz.ui.model.SubjectUi

enum class AppDestination {
    LOADING,
    HOME,
    MODE_SELECTION,
    QUIZ,
    RESULT,
    STATISTICS,
    SETTINGS,
    ABOUT,
    UPDATE,
    ERROR,
}

data class HomeUiState(
    val version: String = "",
    val subjects: List<SubjectUi> = emptyList(),
    val hiddenSubjects: List<SubjectUi> = emptyList(),
)

data class StatisticsUiState(
    val subjectTitle: String,
    val totalQuestions: Int,
    val doneCount: Int,
    val wrongCount: Int,
    val remainingCount: Int,
    val completionPercent: Double,
    val callCount: Int,
)

data class SettingsUiState(
    val bankVersion: String,
    val subjectCount: Int,
    val totalQuestions: Int,
    val importedBank: Boolean,
    val hasApiKey: Boolean,
    val serviceUrl: String,
    val model: String,
    val availableModels: List<String> = emptyList(),
    /** 插入大模型系统提示词的 hint 内容，来自 filesDir/prompt_override.txt。 */
    val promptHint: String = "",
    val analysisArchivePath: String = "",
    val hasAnalysisStoragePermission: Boolean = false,
)

enum class UpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    NO_RELEASE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR,
}

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val currentVersion: String = "",
    val latestVersion: String? = null,
    val releaseName: String? = null,
    val releaseNotes: String? = null,
    val releaseUrl: String? = null,
    val apkName: String? = null,
    val downloadProgress: Int? = null,
    val error: String? = null,
    val installMessage: String? = null,
)

sealed interface AppDialog {
    /** AI Key 输入，对应原 AiAnalysisService 的 readText API Key 提示。 */
    data class ApiKey(val prompt: String?) : AppDialog

    /** 纠错提交前确认：用户提交的答案将覆盖题库对应题目的 answer 列。 */
    data class ConfirmAnswerOverride(val answerLabel: String) : AppDialog

    /** 清除结果、统计/做题失败等一次性提示。 */
    data class Message(val title: String, val message: String) : AppDialog
}

data class QuizAppUiState(
    val destination: AppDestination = AppDestination.LOADING,
    val home: HomeUiState = HomeUiState(),
    val selectedSubject: SubjectUi? = null,
    val quiz: QuizUiState? = null,
    val result: PracticeResultUiState? = null,
    val statistics: StatisticsUiState? = null,
    val settings: SettingsUiState? = null,
    val update: UpdateUiState? = null,
    val errorMessage: String? = null,
    val dialog: AppDialog? = null,
    val busy: Boolean = false,
)
