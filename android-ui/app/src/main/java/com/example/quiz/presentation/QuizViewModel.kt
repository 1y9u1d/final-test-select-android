package com.example.quiz.presentation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quiz.BuildConfig
import com.example.quiz.bridge.AndroidInputSource
import com.example.quiz.bridge.AndroidOutputSink
import com.example.quiz.bridge.InputKind
import com.example.quiz.bridge.SessionSignal
import com.example.quiz.core.AnswerEvaluator
import com.example.quiz.core.QuestionBankLoader
import com.example.quiz.core.QuizSessionNavigator
import com.example.quiz.data.BootstrapData
import com.example.quiz.data.AppVersionComparator
import com.example.quiz.data.GitHubReleaseInfo
import com.example.quiz.data.LoadedSubjectData
import com.example.quiz.data.QuizRepository
import com.example.quiz.data.SettingsData
import com.example.quiz.data.SubjectSummary
import com.example.quiz.domain.AnswerKey
import com.example.quiz.domain.AnswerResult
import com.example.quiz.domain.PracticeMode
import com.example.quiz.domain.Question
import com.example.quiz.domain.QuestionType
import com.example.quiz.domain.SessionSummary
import com.example.quiz.domain.Subject
import com.example.quiz.domain.UserProgress
import com.example.quiz.interaction.InputKey
import com.example.quiz.interaction.OutputEvent
import com.example.quiz.ui.model.AnswerSheetItemUi
import com.example.quiz.ui.model.AnswerSheetStatus
import com.example.quiz.ui.model.AnswerSheetUiState
import com.example.quiz.ui.model.CompactAnswerUi
import com.example.quiz.ui.model.DetailedExplanationUi
import com.example.quiz.ui.model.OptionVisualState
import com.example.quiz.ui.model.PracticeModeOption
import com.example.quiz.ui.model.PracticeResultUiState
import com.example.quiz.ui.model.QuestionKind
import com.example.quiz.ui.model.QuizBottomBarUi
import com.example.quiz.ui.model.QuizMode
import com.example.quiz.ui.model.QuizNeighborUi
import com.example.quiz.ui.model.QuizOptionUi
import com.example.quiz.ui.model.QuizSessionPhase
import com.example.quiz.ui.model.QuizUiState
import com.example.quiz.ui.model.SubjectUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Random

/**
 * Android 端状态机。
 *
 * 刷题使用纯 Java QuizSessionNavigator：题号/滑动只是移动 currentIndex，不启动/回滚
 * 原来的阻塞 QuizEngine.run；每道题只在其显式提交时调用判分和 ProgressStore.save。
 * 组题、判分、进度、统计与 AI 仍由共享 Java 核心承担。
 *
 * AI 解析仍通过共享 AiAnalysisEngine 的 InputSource/OutputSink 驱动：读取 API Key
 * 对话框、网络结果与保存解析全部回到主线程 reducer，以当前题目为键保存展示状态。
 */
class QuizViewModel(private val repository: QuizRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizAppUiState())
    val uiState: StateFlow<QuizAppUiState> = _uiState.asStateFlow()

    private var bootstrap: BootstrapData? = null
    private var selectedSubject: Subject? = null
    private var loadedData: LoadedSubjectData? = null
    private var currentProgress: UserProgress? = null
    private var retryAction: (() -> Unit)? = null
    private var downloadedUpdateApk: File? = null

    private var session: QuizSessionNavigator? = null
    private var currentIndex = 0
    private var answerSheetOpen = false
    private var sessionSubmitting = false
    private var navigationInProgress = false
    private var sessionGeneration = 0L
    private val draftSelected = mutableMapOf<Int, MutableSet<String>>()
    private val draftFillText = mutableMapOf<Int, String>()
    private val currentFavorites = mutableSetOf<Int>()
    private var favoriteToggleInProgress = false
    private var correctingIndex: Int? = null
    private var pendingAnswerOverride: PendingAnswerOverride? = null
    private val answerEvaluator = AnswerEvaluator()

    private data class PendingAnswerOverride(
        val index: Int,
        val correctedQuestion: Question,
        val result: AnswerResult,
    )

    private enum class AiStatus { LOADING, AWAITING_KEY, CONTENT, ERROR }

    private data class AiEntry(
        val id: Long,
        val index: Int,
        val input: AndroidInputSource,
        var status: AiStatus = AiStatus.LOADING,
        var content: String? = null,
        var error: String? = null,
        var prompt: String? = null,
        var actionsAvailable: Boolean = true,
        var saved: Boolean = false,
        var jobActive: Boolean = true,
    )

    private data class AiSignal(
        val id: Long,
        val index: Int,
        val signal: SessionSignal,
    )

    private var nextAiId = 1L
    private val aiStates = mutableMapOf<Int, AiEntry>()
    private var aiAwaitingKeyIndex: Int? = null
    private val aiSignalChannel = Channel<AiSignal>(Channel.UNLIMITED)

    init {
        loadHome()
        viewModelScope.launch {
            for (incoming in aiSignalChannel) {
                handleAiSignal(incoming)
            }
        }
    }

    // ---------------------------------------------------------------------
    // Home / subject / mode navigation
    // ---------------------------------------------------------------------

    private fun loadHome(notice: String? = null) {
        viewModelScope.launch {
            retryAction = null
            disposeSessionAndAi()
            selectedSubject = null
            loadedData = null
            currentProgress = null
            bootstrap = null
            currentFavorites.clear()
            _uiState.value = QuizAppUiState(destination = AppDestination.LOADING)
            try {
                val data = withContext(Dispatchers.IO) { repository.loadBootstrap() }
                bootstrap = data
                val hiddenIds = data.hiddenSubjectIds
                _uiState.value = QuizAppUiState(
                    destination = AppDestination.HOME,
                    home = HomeUiState(
                        version = data.systemVersion,
                        subjects = data.subjects
                            .filterNot { it.subject.id() in hiddenIds }
                            .map { it.toUi() },
                        hiddenSubjects = data.subjects
                            .filter { it.subject.id() in hiddenIds }
                            .map { it.toUi() },
                    ),
                    dialog = notice?.let { AppDialog.Message("提示", it) },
                )
            } catch (t: Throwable) {
                showFatal("题库加载失败", t) { loadHome() }
            }
        }
    }

    fun retry() {
        val action = retryAction
        retryAction = null
        if (action != null) action() else loadHome()
    }

    fun selectSubject(subjectUi: SubjectUi) {
        val summary: SubjectSummary? = bootstrap?.subjects?.firstOrNull {
            it.subject.id() == subjectUi.id
        }
        if (summary == null) {
            showMessage("无法进入科目", "未找到所选科目")
            return
        }
        viewModelScope.launch {
            val home = _uiState.value.home
            selectedSubject = null
            loadedData = null
            currentProgress = null
            currentFavorites.clear()
            _uiState.value = QuizAppUiState(
                destination = AppDestination.LOADING,
                home = home,
                selectedSubject = subjectUi,
            )
            try {
                val data = withContext(Dispatchers.IO) { repository.loadSubject(summary.subject) }
                selectedSubject = summary.subject
                loadedData = data
                currentProgress = data.progress
                currentFavorites.clear()
                currentFavorites.addAll(data.favorites)
                retryAction = null
                _uiState.value = QuizAppUiState(
                    destination = AppDestination.MODE_SELECTION,
                    home = home,
                    selectedSubject = subjectUi,
                )
            } catch (t: Throwable) {
                showFatal("加载科目失败", t) { selectSubject(subjectUi) }
            }
        }
    }

    fun backToHome() {
        disposeSessionAndAi()
        selectedSubject = null
        loadedData = null
        currentProgress = null
        currentFavorites.clear()
        _uiState.update {
            it.copy(
                destination = AppDestination.HOME,
                selectedSubject = null,
                quiz = null,
                result = null,
                statistics = null,
                settings = null,
                dialog = null,
                errorMessage = null,
                busy = false,
            )
        }
    }

    fun backToModeSelection() {
        disposeSessionAndAi()
        _uiState.update {
            it.copy(
                destination = AppDestination.MODE_SELECTION,
                quiz = null,
                result = null,
                statistics = null,
                settings = null,
                dialog = null,
                errorMessage = null,
                busy = false,
            )
        }
    }

    fun onModeSelected(option: PracticeModeOption) {
        if (option == PracticeModeOption.FAVORITE) {
            startSession(PracticeMode.WRONG_REVIEW, favoriteReview = true)
            return
        }
        val mode = option.toPracticeMode()
        when (mode) {
            PracticeMode.CLEAR -> clearCurrentSubject()
            PracticeMode.STATISTICS -> loadStatistics()
            else -> startSession(mode)
        }
    }

    /** 首页长按菜单：隐藏题库仅影响首页列表，不改题库文件/进度/收藏。 */
    fun hideSubject(subjectUi: SubjectUi) {
        if (_uiState.value.destination != AppDestination.HOME) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.setSubjectHidden(subjectUi.id, true) }
                loadHome("已隐藏题库：${subjectUi.title}")
            } catch (t: Throwable) {
                _uiState.update { it.copy(dialog = AppDialog.Message("隐藏题库失败", readable(t))) }
            }
        }
    }

    fun unhideSubject(subjectUi: SubjectUi) {
        if (_uiState.value.destination != AppDestination.HOME) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.setSubjectHidden(subjectUi.id, false) }
                loadHome("已取消隐藏：${subjectUi.title}")
            } catch (t: Throwable) {
                _uiState.update { it.copy(dialog = AppDialog.Message("取消隐藏失败", readable(t))) }
            }
        }
    }

    /** 首页长按菜单：删除当前题库副本中的科目表、表头及该科目进度/收藏。 */
    fun deleteSubject(subjectUi: SubjectUi) {
        if (_uiState.value.destination != AppDestination.HOME) return
        val summary = bootstrap?.subjects?.firstOrNull { it.subject.id() == subjectUi.id }
        if (summary == null) {
            showMessage("无法删除", "未找到所选题库")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                withContext(Dispatchers.IO) { repository.deleteSubject(summary.subject) }
                loadHome("已删除题库：${subjectUi.title}")
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("删除题库失败", readable(t)))
                }
            }
        }
    }

    private fun clearCurrentSubject() {
        val progress = currentProgress ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                withContext(Dispatchers.IO) { repository.clearProgress(progress) }
                _uiState.update {
                    it.copy(
                        busy = false,
                        dialog = AppDialog.Message("提示", "已清除"),
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("清除失败", readable(t)))
                }
            }
        }
    }

    private fun loadStatistics() {
        val subject = selectedSubject ?: return
        val loaded = loadedData ?: return
        val progress = currentProgress ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val (stats, callCount) = withContext(Dispatchers.IO) {
                    repository.statistics(subject, loaded.loaded.questions().size, progress) to
                        repository.callCount()
                }
                _uiState.update {
                    it.copy(
                        destination = AppDestination.STATISTICS,
                        statistics = StatisticsUiState(
                            subjectTitle = subject.title(),
                            totalQuestions = stats.totalQuestions(),
                            doneCount = stats.doneCount(),
                            wrongCount = stats.wrongCount(),
                            remainingCount = stats.remainingCount(),
                            completionPercent = stats.completionPercent(),
                            callCount = callCount,
                        ),
                        busy = false,
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("读取统计失败", readable(t)))
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------

    fun openSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val data = withContext(Dispatchers.IO) { repository.loadSettingsData() }
                _uiState.update {
                    it.copy(
                        destination = AppDestination.SETTINGS,
                        settings = data.toUi(),
                        busy = false,
                        dialog = null,
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("读取设置失败", readable(t)))
                }
            }
        }
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                destination = AppDestination.HOME,
                settings = null,
                dialog = null,
                busy = false,
            )
        }
    }

    fun saveAiSettings(apiKeyInput: String, serviceUrlInput: String, promptHintInput: String) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val data = withContext(Dispatchers.IO) {
                    repository.saveAiSettings(apiKeyInput, serviceUrlInput, promptHintInput)
                }
                _uiState.update {
                    it.copy(
                        busy = false,
                        settings = data.toUi(),
                        dialog = AppDialog.Message("提示", "AI 配置已保存"),
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("保存失败", readable(t)))
                }
            }
        }
    }

    /** 更改 AI 解析 Markdown 的保存位置。成功后会先尝试创建目录并校验写入。 */
    fun saveAnalysisArchivePath(pathInput: String) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val data = withContext(Dispatchers.IO) {
                    repository.saveAnalysisArchivePath(pathInput)
                }
                _uiState.update {
                    it.copy(
                        busy = false,
                        settings = data.toUi(it.settings?.availableModels.orEmpty()),
                        dialog = AppDialog.Message("提示", "解析保存位置已更新"),
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("保存解析位置失败", readable(t)))
                }
            }
        }
    }

    /** 从系统“所有文件访问”授权页返回后刷新设置页的权限状态。 */
    fun refreshAnalysisStoragePermission() {
        if (_uiState.value.destination != AppDestination.SETTINGS) return
        viewModelScope.launch {
            val hasAccess = withContext(Dispatchers.IO) { repository.hasAnalysisStorageAccess() }
            _uiState.update {
                it.copy(settings = it.settings?.copy(hasAnalysisStoragePermission = hasAccess))
            }
        }
    }

    /**
     * 拉取可用模型：先保存当前输入的 API Key/URL/提示词（留空 key 则保留原值），再 GET {url}/models。
     */
    fun fetchModels(apiKeyInput: String, serviceUrlInput: String, promptHintInput: String) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val (data, models) = withContext(Dispatchers.IO) {
                    val saved = repository.saveAiSettings(apiKeyInput, serviceUrlInput, promptHintInput)
                    saved to repository.fetchAvailableModels()
                }
                _uiState.update {
                    it.copy(
                        busy = false,
                        settings = data.toUi(models),
                        dialog = null,
                    )
                }
            } catch (t: Throwable) {
                val refreshed = withContext(Dispatchers.IO) {
                    runCatching { repository.loadSettingsData() }.getOrNull()
                }
                _uiState.update {
                    it.copy(
                        busy = false,
                        settings = refreshed?.toUi(it.settings?.availableModels.orEmpty()) ?: it.settings,
                        dialog = AppDialog.Message("拉取模型失败", readable(t)),
                    )
                }
            }
        }
    }

    fun selectModel(model: String) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val data = withContext(Dispatchers.IO) { repository.selectModel(model) }
                _uiState.update {
                    it.copy(
                        busy = false,
                        settings = data.toUi(it.settings?.availableModels.orEmpty()),
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("选择模型失败", readable(t)))
                }
            }
        }
    }

    /**
     * 导入题库：成功会替换活动题库并清除学习进度，然后回到首页；
     * API 配置保留。校验失败或选取文件无效时原题库和进度不变。
     */
    fun importQuestionBank(uri: Uri) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val summary = withContext(Dispatchers.IO) { repository.importQuestionBank(uri) }
                loadHome("已导入题库：${summary.subjectCount} 个科目，共 ${summary.questionCount} 道题")
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("导入题库失败", readable(t)))
                }
            }
        }
    }

    /**
     * 清除所有用户数据、AI 配置、导入的题库和解析文件，并恢复内置题库。
     * 设置页会先弹出确认对话框，ViewModel 只执行确认后的动作。
     */
    fun clearAllData() {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                withContext(Dispatchers.IO) { repository.clearAllData() }
                loadHome("已清除所有数据，已恢复内置题库")
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("清除失败", readable(t)))
                }
            }
        }
    }

    /** 设置页“导出用户数据”：把当前学习进度/错题/收藏/隐藏题库写到用户选择的 JSON 文档。 */
    fun exportUserData(uri: Uri) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val summary = withContext(Dispatchers.IO) { repository.exportUserData(uri) }
                _uiState.update {
                    it.copy(
                        busy = false,
                        dialog = AppDialog.Message(
                            "导出成功",
                            "已导出 ${summary.subjectCount} 个科目的学习记录和 ${summary.hiddenCount} 个隐藏题库。" +
                                "备份不包含 API Key、URL 等 AI 配置。"
                        ),
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("导出用户数据失败", readable(t)))
                }
            }
        }
    }

    /** 设置页“导入用户数据”：解析校验后覆盖学习数据并回首页；AI 配置保留。 */
    fun importUserData(uri: Uri) {
        if (_uiState.value.destination != AppDestination.SETTINGS || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            try {
                val summary = withContext(Dispatchers.IO) { repository.importUserData(uri) }
                loadHome("已导入用户数据：${summary.subjectCount} 个科目记录")
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(busy = false, dialog = AppDialog.Message("导入用户数据失败", readable(t)))
                }
            }
        }
    }

    /** 从设置页进入关于页；设置状态保留，返回设置不重新读取输入框。 */
    fun openAbout() {
        if (_uiState.value.destination != AppDestination.SETTINGS) return
        _uiState.update { it.copy(destination = AppDestination.ABOUT) }
    }

    fun closeAbout() {
        if (_uiState.value.destination != AppDestination.ABOUT) return
        _uiState.update { it.copy(destination = AppDestination.SETTINGS) }
    }

    // ---------------------------------------------------------------------
    // GitHub Releases update check
    // ---------------------------------------------------------------------

    fun openUpdate() {
        if (_uiState.value.destination != AppDestination.SETTINGS) return
        _uiState.update { it.copy(destination = AppDestination.UPDATE) }
        val phase = _uiState.value.update?.phase
        when (phase) {
            UpdatePhase.CHECKING, UpdatePhase.DOWNLOADING -> Unit
            UpdatePhase.READY_TO_INSTALL -> if (downloadedUpdateApk?.isFile != true) checkForUpdates()
            else -> checkForUpdates()
        }
    }

    fun closeUpdate() {
        if (_uiState.value.destination != AppDestination.UPDATE) return
        _uiState.update { it.copy(destination = AppDestination.SETTINGS) }
    }

    /** 检查 GitHub Releases 的 latest，比较版本；有新版则立即在后台下载并尝试调起系统安装器。 */
    fun checkForUpdates() {
        if (_uiState.value.destination != AppDestination.UPDATE) return
        val phase = _uiState.value.update?.phase
        if (phase == UpdatePhase.CHECKING || phase == UpdatePhase.DOWNLOADING) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    update = UpdateUiState(
                        phase = UpdatePhase.CHECKING,
                        currentVersion = BuildConfig.VERSION_NAME,
                    )
                )
            }
            try {
                val release = withContext(Dispatchers.IO) { repository.fetchLatestRelease() }
                if (release == null) {
                    _uiState.update {
                        it.copy(
                            update = UpdateUiState(
                                phase = UpdatePhase.NO_RELEASE,
                                currentVersion = BuildConfig.VERSION_NAME,
                            )
                        )
                    }
                    return@launch
                }
                if (!AppVersionComparator.isNewer(release.tagName, BuildConfig.VERSION_NAME)) {
                    _uiState.update {
                        it.copy(
                            update = UpdateUiState(
                                phase = UpdatePhase.UP_TO_DATE,
                                currentVersion = BuildConfig.VERSION_NAME,
                                latestVersion = release.tagName,
                                releaseName = release.name,
                                releaseNotes = release.notes,
                                releaseUrl = release.htmlUrl,
                            )
                        )
                    }
                    return@launch
                }
                if (release.apkUrl == null) {
                    _uiState.update {
                        it.copy(
                            update = UpdateUiState(
                                phase = UpdatePhase.ERROR,
                                currentVersion = BuildConfig.VERSION_NAME,
                                latestVersion = release.tagName,
                                releaseName = release.name,
                                releaseNotes = release.notes,
                                releaseUrl = release.htmlUrl,
                                error = "最新 Release 未附带 APK 安装包",
                            )
                        )
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        update = UpdateUiState(
                            phase = UpdatePhase.DOWNLOADING,
                            currentVersion = BuildConfig.VERSION_NAME,
                            latestVersion = release.tagName,
                            releaseName = release.name,
                            releaseNotes = release.notes,
                            releaseUrl = release.htmlUrl,
                            apkName = release.apkName,
                            downloadProgress = 0,
                        )
                    )
                }
                val file = withContext(Dispatchers.IO) {
                    repository.downloadUpdateApk(release) { progress ->
                        _uiState.update { state ->
                            val current = state.update
                            if (current?.phase == UpdatePhase.DOWNLOADING) {
                                state.copy(
                                    update = current.copy(downloadProgress = progress),
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
                downloadedUpdateApk = file
                _uiState.update {
                    it.copy(
                        update = it.update?.copy(
                            phase = UpdatePhase.READY_TO_INSTALL,
                            downloadProgress = 100,
                            installMessage = "更新包已下载，正在调起系统安装器…",
                        )
                    )
                }
                if (_uiState.value.destination == AppDestination.UPDATE) {
                    tryAutoInstallDownloadedUpdate()
                }
            } catch (t: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        update = state.update?.copy(
                            phase = UpdatePhase.ERROR,
                            error = readable(t),
                        ) ?: UpdateUiState(
                            phase = UpdatePhase.ERROR,
                            currentVersion = BuildConfig.VERSION_NAME,
                            error = readable(t),
                        )
                    )
                }
            }
        }
    }

    /** “安装更新”按钮：重新尝试调起系统安装器；未授权时进入系统“安装未知应用”页。 */
    fun installDownloadedUpdate() {
        if (_uiState.value.destination != AppDestination.UPDATE) return
        if (downloadedUpdateApk?.isFile != true) {
            checkForUpdates()
            return
        }
        tryAutoInstallDownloadedUpdate()
    }

    private fun tryAutoInstallDownloadedUpdate() {
        val apk = downloadedUpdateApk?.takeIf { it.isFile } ?: return
        if (!repository.canRequestInstallPackages()) {
            val opened = repository.openInstallPermissionSettings()
            _uiState.update {
                it.copy(
                    update = it.update?.copy(
                        phase = UpdatePhase.READY_TO_INSTALL,
                        installMessage = if (opened) {
                            "更新已下载。请允许“安装未知应用”，返回后点击“安装更新”。"
                        } else {
                            "更新已下载，但无法打开安装授权页；请在系统设置中允许安装未知应用后点击“安装更新”。"
                        },
                    )
                )
            }
            return
        }
        try {
            repository.startUpdateInstaller(apk)
            _uiState.update {
                it.copy(
                    update = it.update?.copy(
                        phase = UpdatePhase.READY_TO_INSTALL,
                        installMessage = "已调起系统安装器，请按系统提示确认安装。",
                    )
                )
            }
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(
                    update = it.update?.copy(
                        phase = UpdatePhase.READY_TO_INSTALL,
                        installMessage = "无法打开系统安装器：${readable(t)}。可点击“安装更新”重试。",
                    )
                )
            }
        }
    }

    // ---------------------------------------------------------------------
    // Navigable quiz session
    // ---------------------------------------------------------------------

    private fun startSession(mode: PracticeMode, favoriteReview: Boolean = false) {
        val subject = selectedSubject ?: return
        val loaded = loadedData ?: return
        val progress = currentProgress ?: return
        if (!mode.isQuizMode()) return
        if (loaded.loaded.questions().isEmpty()) {
            showMessage("无法开始", "当前科目没有可用题目")
            return
        }

        disposeSessionAndAi()
        _uiState.update {
            it.copy(
                destination = AppDestination.QUIZ,
                quiz = null,
                result = null,
                statistics = null,
                settings = null,
                dialog = null,
                errorMessage = null,
                busy = false,
            )
        }
        val generation = sessionGeneration
        val favoriteNumbers = currentFavorites.sorted()
        viewModelScope.launch {
            try {
                val nav = withContext(Dispatchers.IO) {
                    val candidate = if (favoriteReview) {
                        repository.newFavoriteNavigator(
                            subject, loaded.loaded.questions(), progress, favoriteNumbers, Random()
                        )
                    } else {
                        repository.newNavigator(
                            mode, subject, loaded.loaded.questions(), progress, Random()
                        )
                    }
                    if (candidate.isRecite() && candidate.size() > 0) candidate.visit(0)
                    candidate
                }
                if (generation != sessionGeneration) return@launch
                session = nav
                currentIndex = 0
                answerSheetOpen = false
                if (nav.size() == 0) {
                    finishSession()
                    return@launch
                }
                publishCurrentQuestion()
                if (nav.warnings().isNotEmpty()) {
                    _uiState.update {
                        it.copy(dialog = AppDialog.Message("提示", nav.warnings().joinToString("\n")))
                    }
                }
            } catch (t: Throwable) {
                if (generation == sessionGeneration) {
                    disposeSessionAndAi()
                    _uiState.update {
                        it.copy(
                            destination = AppDestination.MODE_SELECTION,
                            quiz = null,
                            dialog = AppDialog.Message("开始练习失败", readable(t)),
                        )
                    }
                }
            }
        }
    }

    private fun disposeSessionAndAi() {
        sessionGeneration++
        abortAllAi()
        session = null
        currentIndex = 0
        answerSheetOpen = false
        sessionSubmitting = false
        navigationInProgress = false
        draftSelected.clear()
        draftFillText.clear()
        favoriteToggleInProgress = false
        correctingIndex = null
        pendingAnswerOverride = null
    }

    private fun abortAllAi() {
        for (entry in aiStates.values) {
            if (entry.jobActive) {
                runCatching { entry.input.abort() }
            }
        }
        aiStates.clear()
        aiAwaitingKeyIndex = null
    }

    /**
     * 结束当前会话并生成结算。顶部返回、系统返回和“完成”都走这里；
     * 已提交的答案都已保存；未提交草稿不会计入。AI 任务会被中止但从结果页隔离。
     */
    fun finishSession() {
        val nav = session ?: return
        if (sessionSubmitting || navigationInProgress) return
        val summary = nav.summary()
        val result = buildResult(nav, summary) ?: return
        disposeSessionAndAi()
        _uiState.update {
            it.copy(
                destination = AppDestination.RESULT,
                quiz = null,
                result = result,
                statistics = null,
                settings = null,
                dialog = null,
                errorMessage = null,
                busy = false,
            )
        }
    }

    private fun buildResult(
        nav: QuizSessionNavigator,
        summary: SessionSummary,
    ): PracticeResultUiState? {
        val subject = selectedSubject ?: return null
        val loaded = loadedData ?: return null
        val progress = currentProgress ?: return null
        val totalWrong = summary.singleJudgeWrong() + summary.multipleWrong() + summary.fillBlankWrong()
        val answered = nav.answeredCount()
        val stats = repository.statistics(subject, loaded.loaded.questions().size, progress)
        val correctRate = if (answered > 0) {
            ((answered - totalWrong).coerceAtLeast(0) * 100) / answered
        } else {
            0
        }
        val attemptedUnique = progress.doneSet().union(progress.wrongSet()).size
        val errorRate = if (attemptedUnique > 0) {
            progress.wrongSet().size * 100 / attemptedUnique
        } else {
            0
        }
        return PracticeResultUiState(
            correctRatePercent = correctRate,
            elapsedText = formatElapsed(summary.elapsedSeconds()),
            wrongCount = totalWrong,
            answeredCount = answered,
            practicedCount = stats.doneCount(),
            totalBankCount = stats.totalQuestions(),
            errorRatePercent = errorRate,
            score = summary.score(),
            singleJudgeWrong = summary.singleJudgeWrong(),
            multipleWrong = summary.multipleWrong(),
            fillBlankWrong = summary.fillBlankWrong(),
            fullScore = summary.fullScore(),
            passed = summary.passed(),
            isExam = summary.isExam(),
            modeLabel = if (nav.isFavoriteReview()) "收藏题库" else summary.mode().label(),
            totalQuestions = summary.totalQuestions(),
        )
    }

    // ---------------------------------------------------------------------
    // Navigation: answer sheet jump / horizontal swipe
    // ---------------------------------------------------------------------

    fun onSwipePrevious() = navigateBy(-1)

    fun onSwipeNext() = navigateBy(1)

    private fun navigateBy(delta: Int) {
        val nav = session ?: return
        navigateTo(currentIndex + delta)
    }

    /**
     * 将当前展示游标移动到 target。普通模式下不写库，不改变任何题的结果；
     * 背题模式首次浏览 target 时会将其加入 wrong 并立即保存（这是原背题语义）。
     */
    private fun navigateTo(target: Int) {
        val nav = session ?: return
        if (target < 0 || target >= nav.size() || target == currentIndex) return
        if (correctingIndex != null) return
        if (sessionSubmitting || navigationInProgress) return
        if (!prepareNavigationLeaveCurrent()) return

        if (!nav.isRecite()) {
            currentIndex = target
            publishCurrentQuestion()
            return
        }

        navigationInProgress = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { nav.visit(target) }
                if (session === nav) {
                    currentIndex = target
                    navigationInProgress = false
                    publishCurrentQuestion()
                } else {
                    navigationInProgress = false
                }
            } catch (t: Throwable) {
                if (session === nav) {
                    navigationInProgress = false
                    _uiState.update {
                        it.copy(dialog = AppDialog.Message("切换题目失败", readable(t)))
                    }
                } else {
                    navigationInProgress = false
                }
            }
        }
    }

    /**
     * 离开当前题前的 AI 收尾：
     * - 生成中/等待 API Key：禁止切换，避免流式输入归属混淆；
     * - 已经显示 AI 内容但未点保存/继续：视为“继续”，保留内容为只读；
     * - 显示 AI 错误：等同“继续”，收起错误态。
     * 其它时刻一律允许，且不会改动答案/得分状态。
     */
    private fun prepareNavigationLeaveCurrent(): Boolean {
        if (sessionSubmitting || navigationInProgress) return false
        val entry = aiStates[currentIndex] ?: return true
        when (entry.status) {
            AiStatus.LOADING, AiStatus.AWAITING_KEY -> return false
            AiStatus.CONTENT -> {
                if (entry.actionsAvailable) {
                    entry.actionsAvailable = false
                    if (entry.jobActive) entry.input.submitKey(InputKey.OTHER)
                }
                return true
            }
            AiStatus.ERROR -> {
                if (entry.jobActive) entry.input.submitKey(InputKey.OTHER)
                aiStates.remove(currentIndex)
                if (aiAwaitingKeyIndex == currentIndex) aiAwaitingKeyIndex = null
                return true
            }
        }
    }

    fun openAnswerSheet() {
        val nav = session ?: return
        if (nav.size() == 0) return
        if (correctingIndex != null) return
        answerSheetOpen = true
        publishCurrentQuestion()
    }

    fun closeAnswerSheet() {
        if (!answerSheetOpen) return
        answerSheetOpen = false
        publishCurrentQuestion()
    }

    /**
     * 答题卡点击题号：直接跳到该会话 index，题号=index+1。
     * 任何已作答状态和未提交草稿都保留，只改变展示游标。
     */
    fun onAnswerSheetQuestionClick(number: Int) {
        val nav = session ?: return
        val target = number - 1
        if (target < 0 || target >= nav.size()) {
            closeAnswerSheet()
            return
        }
        answerSheetOpen = false
        publishCurrentQuestion()
        if (target != currentIndex) {
            navigateTo(target)
        }
    }

    // ---------------------------------------------------------------------
    // Answering and feedback
    // ---------------------------------------------------------------------

    fun onOptionClick(optionId: String) {
        val nav = session ?: return
        val quiz = _uiState.value.quiz ?: return
        if (quiz.phase != QuizSessionPhase.QUESTION || !quiz.optionsEnabled) return
        if (sessionSubmitting || navigationInProgress) return
        val index = currentIndex
        when (nav.questionAt(index).type()) {
            QuestionType.MULTIPLE -> {
                val selected = draftSelected.getOrPut(index) { linkedSetOf() }
                if (!selected.add(optionId)) selected.remove(optionId)
                publishCurrentQuestion()
            }
            QuestionType.SINGLE, QuestionType.JUDGE -> {
                val key = runCatching { InputKey.valueOf(optionId) }.getOrNull() ?: return
                draftSelected[index] = linkedSetOf(optionId)
                if (correctingIndex == index) {
                    requestSingleOrJudgeOverride(nav, index, key)
                } else {
                    submitCurrentAnswer { nav.submitSingleOrJudge(index, key) }
                }
            }
            QuestionType.FILL_BLANK -> Unit
        }
    }

    fun onFillBlankChange(text: String) {
        val nav = session ?: return
        val quiz = _uiState.value.quiz ?: return
        if (quiz.phase != QuizSessionPhase.QUESTION || quiz.questionKind != QuestionKind.FILL_BLANK) return
        if (sessionSubmitting || navigationInProgress) return
        draftFillText[currentIndex] = text
        publishCurrentQuestion()
    }

    fun onConfirmClick() {
        val nav = session ?: return
        val quiz = _uiState.value.quiz ?: return
        if (quiz.phase != QuizSessionPhase.QUESTION || !quiz.showConfirmButton) return
        if (sessionSubmitting || navigationInProgress) return
        val index = currentIndex
        when (nav.questionAt(index).type()) {
            QuestionType.MULTIPLE -> {
                val selected = draftSelected[index].orEmpty()
                val answerText = (1..nav.questionAt(index).visibleOptionCount())
                    .map { letter(it) }
                    .filter { it in selected }
                    .joinToString("")
                if (correctingIndex == index) {
                    requestMultipleOverride(nav, index, answerText)
                } else {
                    submitCurrentAnswer { nav.submitMultiple(index, answerText) }
                }
            }
            QuestionType.FILL_BLANK -> {
                val answerText = draftFillText[index].orEmpty()
                if (correctingIndex == index) {
                    requestFillBlankOverride(nav, index, answerText)
                } else {
                    submitCurrentAnswer { nav.submitFillBlank(index, answerText) }
                }
            }
            else -> Unit
        }
    }

    private fun submitCurrentAnswer(evaluate: () -> AnswerResult) {
        val nav = session ?: return
        if (sessionSubmitting || navigationInProgress) return
        sessionSubmitting = true
        publishCurrentQuestion()
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { evaluate() }
                if (session === nav) {
                    sessionSubmitting = false
                    // 答对后不停留，立即进入下一题（最后一题则直接结算）。
                    if (result.correct()) afterAnswerNext() else publishCurrentQuestion()
                }
            } catch (t: Throwable) {
                if (session === nav) {
                    sessionSubmitting = false
                    publishCurrentQuestion()
                    _uiState.update {
                        it.copy(dialog = AppDialog.Message("保存答案失败", readable(t)))
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Answer correction: 报错 → 重新提交 → 确认覆盖题库 answer
    // ---------------------------------------------------------------------

    /**
     * 答对/答错反馈上的“报错”进入纠错答题界面：本题临时恢复为可作答状态，
     * 清空该题草稿，但原结果/进度/题库均尚未被修改。
     */
    fun onReportClick() {
        val nav = session ?: return
        val quiz = _uiState.value.quiz ?: return
        if (quiz.phase != QuizSessionPhase.FEEDBACK_CORRECT &&
            quiz.phase != QuizSessionPhase.FEEDBACK_WRONG
        ) return
        if (nav.isRecite() || sessionSubmitting || navigationInProgress) return
        val index = currentIndex
        if (nav.resultAt(index) == null) return
        draftSelected.remove(index)
        draftFillText.remove(index)
        pendingAnswerOverride = null
        correctingIndex = index
        publishCurrentQuestion()
    }

    private fun requestSingleOrJudgeOverride(nav: QuizSessionNavigator, index: Int, key: InputKey) {
        val question = nav.questionAt(index)
        if (key.optionIndex() == 0) return
        val corrected = question.withAnswerKey(AnswerKey.Single(key.optionIndex()))
        val result = answerEvaluator.evaluateSingleOrJudge(corrected, nav.subject(), key)
        offerAnswerOverride(index, corrected, result)
    }

    private fun requestMultipleOverride(nav: QuizSessionNavigator, index: Int, answerText: String) {
        val question = nav.questionAt(index)
        val selected = (1..question.visibleOptionCount()).filter { letter(it) in answerText }
        if (selected.isEmpty()) {
            showMessage("提示", "请至少选择一个选项")
            return
        }
        val corrected = question.withAnswerKey(AnswerKey.Multiple(selected))
        val result = answerEvaluator.evaluateMultiple(corrected, nav.subject(), answerText)
        offerAnswerOverride(index, corrected, result)
    }

    private fun requestFillBlankOverride(nav: QuizSessionNavigator, index: Int, rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            showMessage("提示", "请输入纠错后的答案")
            return
        }
        val corrected = nav.questionAt(index).withAnswerKey(AnswerKey.FillBlank(listOf(trimmed)))
        val result = answerEvaluator.evaluateFillBlank(corrected, nav.subject(), trimmed)
        offerAnswerOverride(index, corrected, result)
    }

    private fun offerAnswerOverride(
        index: Int,
        correctedQuestion: Question,
        result: AnswerResult,
    ) {
        if (correctingIndex != index) return
        pendingAnswerOverride = PendingAnswerOverride(index, correctedQuestion, result)
        _uiState.update {
            it.copy(dialog = AppDialog.ConfirmAnswerOverride(result.correctAnswer()))
        }
    }

    /** 取消覆盖确认：不写题库，停留在纠错答题界面，可重新选择。 */
    fun cancelAnswerOverride() {
        pendingAnswerOverride = null
        _uiState.update { it.copy(dialog = null) }
        if (session != null) publishCurrentQuestion()
    }

    /** 确认覆盖：先持久化题库 answer，再更新当前会话的题目答案与本题结果。 */
    fun confirmAnswerOverride() {
        val pending = pendingAnswerOverride ?: return
        val nav = session ?: return
        val subject = selectedSubject ?: return
        if (pending.index != currentIndex || correctingIndex != pending.index) return
        if (sessionSubmitting || navigationInProgress) return
        if (_uiState.value.dialog !is AppDialog.ConfirmAnswerOverride) return

        pendingAnswerOverride = null
        _uiState.update { it.copy(dialog = null) }
        sessionSubmitting = true
        publishCurrentQuestion()
        viewModelScope.launch {
            try {
                val updatedQuestion = withContext(Dispatchers.IO) {
                    val updated = repository.updateQuestionAnswer(
                        subject, pending.correctedQuestion, pending.correctedQuestion.answerKey()
                    )
                    nav.applyQuestionCorrection(pending.index, updated, pending.result)
                    updated
                }
                if (session !== nav) return@launch
                sessionSubmitting = false
                correctingIndex = null
                pendingAnswerOverride = null
                draftSelected.remove(pending.index)
                draftFillText.remove(pending.index)
                replaceLoadedQuestion(updatedQuestion)
                _uiState.update {
                    it.copy(
                        dialog = AppDialog.Message(
                            "题库答案已更新",
                            "已将本题题库答案覆盖为：${pending.result.correctAnswer()}"
                        )
                    )
                }
                publishCurrentQuestion()
            } catch (t: Throwable) {
                if (session === nav) {
                    sessionSubmitting = false
                    pendingAnswerOverride = pending
                    _uiState.update {
                        it.copy(dialog = AppDialog.Message("更新题库答案失败", readable(t)))
                    }
                    publishCurrentQuestion()
                }
            }
        }
    }

    /** 取消纠错，回到进入前的答对/答错反馈；不修改题库。 */
    fun cancelCorrection() {
        val index = correctingIndex ?: return
        if (sessionSubmitting) return
        correctingIndex = null
        pendingAnswerOverride = null
        draftSelected.remove(index)
        draftFillText.remove(index)
        _uiState.update { it.copy(dialog = null) }
        publishCurrentQuestion()
    }

    /** 顶部返回/系统返回：纠错中先取消纠错，否则正常结算会话。 */
    fun onQuizBackClick() {
        if (correctingIndex != null) cancelCorrection() else finishSession()
    }

    private fun replaceLoadedQuestion(updated: Question) {
        val current = loadedData ?: return
        val questions = current.loaded.questions().toMutableList()
        if (updated.position() !in questions.indices) return
        questions[updated.position()] = updated
        loadedData = current.copy(
            loaded = QuestionBankLoader.LoadedSubject(current.loaded.subject(), questions)
        )
    }

    fun onGenerateExplanationClick() {
        val nav = session ?: return
        val quiz = _uiState.value.quiz ?: return
        if (quiz.phase != QuizSessionPhase.FEEDBACK_WRONG &&
            quiz.phase != QuizSessionPhase.FEEDBACK_CORRECT &&
            quiz.phase != QuizSessionPhase.RECITE_REVEALED
        ) return
        val index = currentIndex
        if (aiStates[index] != null) return
        if (nav.resultAt(index) == null && !nav.isRecite()) return

        val id = nextAiId++
        lateinit var entry: AiEntry
        val input = AndroidInputSource { kind ->
            aiSignalChannel.trySend(
                AiSignal(id, index, SessionSignal.Awaiting(kind))
            )
        }
        entry = AiEntry(id = id, index = index, input = input)
        aiStates[index] = entry
        publishCurrentQuestion()

        val output = AndroidOutputSink { event ->
            aiSignalChannel.trySend(AiSignal(id, index, SessionSignal.Event(event)))
        }
        val question = nav.questionAt(index)
        val subjectTitle = nav.subject().title()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.analyzeAi(question, subjectTitle, input, output)
                aiSignalChannel.trySend(AiSignal(id, index, SessionSignal.Finished(null, null)))
            } catch (t: Throwable) {
                aiSignalChannel.trySend(AiSignal(id, index, SessionSignal.Finished(null, t)))
            }
        }
    }

    /**
     * 底栏“收藏”按钮：当前题的 1 基题号写入/移出 user_data.favorite（JSON 整数数组）。
     * 只切换收藏状态，不影响答题结果、得分或错题进度。
     */
    fun onToggleFavoriteClick() {
        val nav = session ?: return
        val subject = selectedSubject ?: return
        if (favoriteToggleInProgress || sessionSubmitting || navigationInProgress) return
        val position = nav.positionAt(currentIndex)
        favoriteToggleInProgress = true
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    repository.toggleFavorite(subject.id(), position)
                }
                if (session === nav) {
                    currentFavorites.clear()
                    currentFavorites.addAll(updated)
                    loadedData = loadedData?.copy(favorites = updated)
                    publishCurrentQuestion()
                }
            } catch (t: Throwable) {
                if (session === nav) {
                    _uiState.update {
                        it.copy(dialog = AppDialog.Message("更新收藏失败", readable(t)))
                    }
                }
            } finally {
                favoriteToggleInProgress = false
            }
        }
    }

    fun onNextClick() {
        val quiz = _uiState.value.quiz ?: return
        val index = currentIndex
        when (quiz.phase) {
            QuizSessionPhase.FEEDBACK_CORRECT,
            QuizSessionPhase.FEEDBACK_WRONG,
            QuizSessionPhase.RECITE_REVEALED -> afterAnswerNext()
            QuizSessionPhase.AI_CONTENT -> {
                val entry = aiStates[index]
                if (entry != null && entry.actionsAvailable) {
                    entry.actionsAvailable = false
                    if (entry.jobActive) entry.input.submitKey(InputKey.OTHER)
                }
                afterAnswerNext()
            }
            QuizSessionPhase.AI_ERROR -> {
                val entry = aiStates.remove(index)
                if (entry != null && entry.jobActive) entry.input.submitKey(InputKey.OTHER)
                if (aiAwaitingKeyIndex == index) aiAwaitingKeyIndex = null
                afterAnswerNext()
            }
            else -> Unit
        }
    }

    private fun afterAnswerNext() {
        val nav = session ?: return
        if (nav.allDone()) {
            finishSession()
            return
        }
        val next = currentIndex + 1
        if (next < nav.size()) {
            navigateTo(next)
            return
        }
        val firstPending = (0 until nav.size()).firstOrNull { !nav.isCompleteAt(it) }
        if (firstPending != null) navigateTo(firstPending)
    }

    fun onSaveAnalysisClick() {
        val entry = aiStates[currentIndex] ?: return
        if (entry.status != AiStatus.CONTENT || !entry.actionsAvailable) return
        entry.actionsAvailable = false
        entry.saved = true
        entry.input.submitKey(InputKey.F5)
        // 与旧流程一致：F5 后直接进入下一题（内容与已保存标记仍在旧题状态里）。
        afterAnswerNext()
    }

    fun onApiKeySubmit(apiKey: String) {
        val index = aiAwaitingKeyIndex ?: return
        val entry = aiStates[index] ?: return
        if (entry.status != AiStatus.AWAITING_KEY) return
        _uiState.update { it.copy(dialog = null) }
        aiAwaitingKeyIndex = null
        entry.status = AiStatus.LOADING
        entry.prompt = null
        entry.error = null
        entry.input.submitText(apiKey)
        republishIfCurrent(entry)
    }

    fun cancelApiKey() {
        val index = aiAwaitingKeyIndex ?: return
        val entry = aiStates.remove(index) ?: return
        aiAwaitingKeyIndex = null
        _uiState.update { it.copy(dialog = null) }
        if (entry.jobActive) entry.input.abort()
        if (currentIndex == index && session != null) publishCurrentQuestion()
    }

    // ---------------------------------------------------------------------
    // Result navigation / dialogs
    // ---------------------------------------------------------------------

    fun reviewWrong() {
        startSession(PracticeMode.WRONG_REVIEW)
    }

    fun returnToLibrary() {
        backToHome()
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialog = null) }
    }

    override fun onCleared() {
        abortAllAi()
    }

    // ---------------------------------------------------------------------
    // AI signal reducer (AI runs still use shared AiAnalysisEngine ports)
    // ---------------------------------------------------------------------

    private fun handleAiSignal(incoming: AiSignal) {
        val entry = aiStates[incoming.index] ?: return
        if (entry.id != incoming.id) return
        when (val signal = incoming.signal) {
            is SessionSignal.Event -> handleAiEvent(entry, signal.event)
            is SessionSignal.Awaiting -> handleAiAwaiting(entry, signal.kind)
            is SessionSignal.Finished -> handleAiFinished(entry, signal.error)
        }
    }

    private fun handleAiEvent(entry: AiEntry, event: OutputEvent) {
        when (event) {
            is OutputEvent.Message -> {
                if (event.level() == OutputEvent.MessageLevel.ERROR) {
                    entry.status = AiStatus.ERROR
                    entry.error = event.text()
                }
            }
            is OutputEvent.AiContent -> {
                entry.status = AiStatus.CONTENT
                entry.content = event.content()
                entry.error = null
                entry.actionsAvailable = true
                entry.saved = false
            }
            is OutputEvent.Prompt -> entry.prompt = event.text()
            else -> Unit
        }
        republishIfCurrent(entry)
    }

    private fun handleAiAwaiting(entry: AiEntry, kind: InputKind) {
        if (kind == InputKind.TEXT) {
            entry.status = AiStatus.AWAITING_KEY
            aiAwaitingKeyIndex = entry.index
            _uiState.update { it.copy(dialog = AppDialog.ApiKey(entry.prompt)) }
            republishIfCurrent(entry)
        }
    }

    private fun handleAiFinished(entry: AiEntry, error: Throwable?) {
        entry.jobActive = false
        if (error != null) {
            entry.status = AiStatus.ERROR
            if (entry.error.isNullOrBlank()) entry.error = readable(error)
            entry.actionsAvailable = false
        }
        if (aiAwaitingKeyIndex == entry.index) {
            aiAwaitingKeyIndex = null
            if (_uiState.value.dialog is AppDialog.ApiKey) {
                _uiState.update { it.copy(dialog = null) }
            }
        }
        republishIfCurrent(entry)
    }

    private fun republishIfCurrent(entry: AiEntry) {
        if (entry.index == currentIndex &&
            session != null &&
            _uiState.value.destination == AppDestination.QUIZ
        ) {
            publishCurrentQuestion()
        }
    }

    // ---------------------------------------------------------------------
    // State mapping
    // ---------------------------------------------------------------------

    private fun publishCurrentQuestion() {
        val next = buildQuizState() ?: return
        _uiState.update { it.copy(quiz = next) }
    }

    private fun buildQuizState(): QuizUiState? {
        val nav = session ?: return null
        if (nav.size() == 0) return null
        val index = currentIndex
        val question = nav.questionAt(index)
        val result = nav.resultAt(index)
        val ai = aiStates[index]
        val isCorrecting = correctingIndex == index
        val kind = question.type().toUiKind()
        val selectedIds = draftSelected[index].orEmpty()
        val optionCount = question.visibleOptionCount()
        val options = (1..optionCount).map { i ->
            val id = letter(i)
            val state = when {
                result != null && !isCorrecting -> optionState(question, result, id)
                id in selectedIds -> OptionVisualState.SELECTED
                else -> OptionVisualState.NORMAL
            }
            QuizOptionUi(id = id, text = question.optionText(i), visualState = state)
        }
        val isRecite = nav.isRecite()
        val phase = when {
            isCorrecting -> if (sessionSubmitting) QuizSessionPhase.SUBMITTING
                else QuizSessionPhase.QUESTION
            ai != null -> when (ai.status) {
                AiStatus.LOADING -> QuizSessionPhase.AI_LOADING
                AiStatus.AWAITING_KEY -> QuizSessionPhase.AI_AWAITING_KEY
                AiStatus.CONTENT -> QuizSessionPhase.AI_CONTENT
                AiStatus.ERROR -> QuizSessionPhase.AI_ERROR
            }
            isRecite -> QuizSessionPhase.RECITE_REVEALED
            result != null -> if (result.correct()) QuizSessionPhase.FEEDBACK_CORRECT
            else QuizSessionPhase.FEEDBACK_WRONG
            sessionSubmitting -> QuizSessionPhase.SUBMITTING
            else -> QuizSessionPhase.QUESTION
        }
        val explanation = when {
            isCorrecting -> null
            result != null -> DetailedExplanationUi(
                correctAnswerLabel = result.correctAnswer(),
                commonWrongAnswerLabel = null,
                officialInterpretation = "",
            )
            isRecite -> DetailedExplanationUi(
                correctAnswerLabel = nav.revealedAnswerAt(index).orEmpty(),
                commonWrongAnswerLabel = null,
                officialInterpretation = "",
            )
            else -> null
        }
        val compact = if (!isCorrecting && result != null && !isRecite &&
            question.type() != QuestionType.FILL_BLANK
        ) {
            CompactAnswerUi(
                correctLabel = result.correctAnswer(),
                selectedLabel = result.userAnswer().ifBlank { "[无效]" },
            )
        } else {
            null
        }
        val favoriteNumber = nav.positionAt(index) + 1
        val isFavorite = favoriteNumber in currentFavorites
        val quiz = QuizUiState(
            mode = if (isRecite) QuizMode.RECITE else QuizMode.ANSWER,
            questionKind = kind,
            questionTitle = question.title(),
            options = options,
            bottomBar = QuizBottomBarUi(
                correctCount = nav.correctAnswerCount(),
                wrongCount = nav.wrongAnswerCount(),
                currentNumber = index + 1,
                totalQuestions = nav.size(),
                isFavorite = isFavorite,
            ),
            optionsEnabled = phase == QuizSessionPhase.QUESTION && !isRecite,
            showConfirmButton = phase == QuizSessionPhase.QUESTION &&
                !isRecite && (kind == QuestionKind.MULTIPLE || kind == QuestionKind.FILL_BLANK),
            compactAnswer = compact,
            explanation = explanation,
            answerSheet = null,
            phase = phase,
            fillBlankText = draftFillText[index].orEmpty(),
            aiContent = ai?.content,
            errorMessage = ai?.error,
            aiActionsAvailable = ai?.actionsAvailable ?: true,
            aiSaved = ai?.saved ?: false,
            allQuestionsDone = nav.allDone(),
            isFavorite = isFavorite,
            isCorrectionMode = isCorrecting,
            previousQuestion = buildNeighborUi(nav, index - 1),
            nextQuestion = buildNeighborUi(nav, index + 1),
        )
        return if (answerSheetOpen) quiz.copy(answerSheet = answerSheetSnapshot(nav)) else quiz
    }

    private fun buildNeighborUi(nav: QuizSessionNavigator, index: Int): QuizNeighborUi? {
        if (index < 0 || index >= nav.size()) return null
        val question = nav.questionAt(index)
        val kind = question.type().toUiKind()
        val options = (1..question.visibleOptionCount()).map { i ->
            QuizOptionUi(
                id = letter(i),
                text = question.optionText(i),
                visualState = OptionVisualState.NORMAL,
            )
        }
        return QuizNeighborUi(
            questionKind = kind,
            questionTitle = question.title(),
            options = options,
            fillBlankText = draftFillText[index].orEmpty(),
        )
    }

    private fun answerSheetSnapshot(nav: QuizSessionNavigator): AnswerSheetUiState =
        AnswerSheetUiState(
            items = (0 until nav.size()).map { i ->
                val result = nav.resultAt(i)
                val status = when {
                    result != null && result.correct() -> AnswerSheetStatus.CORRECT
                    result != null -> AnswerSheetStatus.WRONG
                    i == currentIndex -> AnswerSheetStatus.CURRENT
                    nav.isRecite() && nav.isRevealed(i) -> AnswerSheetStatus.REVEALED
                    else -> AnswerSheetStatus.UNANSWERED
                }
                AnswerSheetItemUi(number = i + 1, status = status, isNew = false)
            },
        )

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private fun showFatal(prefix: String, t: Throwable, retry: () -> Unit) {
        retryAction = retry
        _uiState.value = _uiState.value.copy(
            destination = AppDestination.ERROR,
            errorMessage = readable(t).let { "$prefix：$it" },
            quiz = null,
            result = null,
            statistics = null,
            settings = null,
            dialog = null,
            busy = false,
        )
    }

    private fun showMessage(title: String, message: String) {
        _uiState.update { it.copy(dialog = AppDialog.Message(title, message)) }
    }

    private fun readable(t: Throwable): String =
        t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName

    private fun SubjectSummary.toUi(): SubjectUi =
        SubjectUi(subject.id(), subject.title(), questionCount)

    private fun SettingsData.toUi(models: List<String> = emptyList()): SettingsUiState =
        SettingsUiState(
            bankVersion = bankVersion.ifBlank { "未知" },
            subjectCount = subjectCount,
            totalQuestions = totalQuestions,
            importedBank = importedBank,
            hasApiKey = hasApiKey,
            serviceUrl = serviceUrl,
            model = model,
            availableModels = models,
            promptHint = promptHint,
            analysisArchivePath = analysisArchivePath,
            hasAnalysisStoragePermission = hasAnalysisStoragePermission,
        )

    private fun PracticeModeOption.toPracticeMode(): PracticeMode = when (this) {
        PracticeModeOption.SEQUENTIAL -> PracticeMode.SEQUENTIAL
        PracticeModeOption.RANDOM -> PracticeMode.RANDOM
        PracticeModeOption.WRONG_REVIEW -> PracticeMode.WRONG_REVIEW
        PracticeModeOption.FAVORITE -> error("收藏题库使用专用会话入口")
        PracticeModeOption.EXAM -> PracticeMode.EXAM
        PracticeModeOption.RECITE -> PracticeMode.RECITE
        PracticeModeOption.CLEAR_DATA -> PracticeMode.CLEAR
        PracticeModeOption.STATISTICS -> PracticeMode.STATISTICS
    }

    private fun QuestionType.toUiKind(): QuestionKind = when (this) {
        QuestionType.SINGLE -> QuestionKind.SINGLE
        QuestionType.MULTIPLE -> QuestionKind.MULTIPLE
        QuestionType.JUDGE -> QuestionKind.JUDGE
        QuestionType.FILL_BLANK -> QuestionKind.FILL_BLANK
    }

    private fun letter(index: Int): String = ('A' + index - 1).toString()

    private fun lettersOf(text: String): Set<String> =
        text.filter { it in 'A'..'E' }.map { it.toString() }.toSet()

    private fun optionState(question: Question, result: AnswerResult, optionId: String): OptionVisualState {
        return when (question.type()) {
            QuestionType.SINGLE, QuestionType.JUDGE -> {
                val correct = result.correctAnswer().trim()
                val selected = result.userAnswer().trim()
                when {
                    optionId == correct -> OptionVisualState.CORRECT
                    optionId == selected -> OptionVisualState.WRONG
                    else -> OptionVisualState.NORMAL
                }
            }
            QuestionType.MULTIPLE -> {
                val correct = lettersOf(result.correctAnswer())
                val selected = lettersOf(result.userAnswer())
                when {
                    optionId in correct -> OptionVisualState.CORRECT
                    optionId in selected -> OptionVisualState.WRONG
                    else -> OptionVisualState.NORMAL
                }
            }
            QuestionType.FILL_BLANK -> OptionVisualState.NORMAL
        }
    }

    private fun formatElapsed(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0)
        return "%02d:%02d".format(safe / 60, safe % 60)
    }

    companion object {
        fun factory(repository: QuizRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(QuizViewModel::class.java)) {
                        "QuizViewModel 不能创建 ${modelClass.name}"
                    }
                    return QuizViewModel(repository) as T
                }
            }
    }
}
