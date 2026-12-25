package com.example.quiz.ui.model

/**
 * 刷题页的纯展示状态。组件不计算对错、不访问数据库；
 * 选项颜色、是否显示确认按钮、答案条与详解内容全部由上游状态决定。
 */
enum class QuizMode {
    ANSWER,
    RECITE,
}

enum class QuestionKind {
    SINGLE,
    MULTIPLE,
    JUDGE,
    FILL_BLANK,
}

/** Android 运行时会话阶段；Preview 的旧数据默认停留在 QUESTION。 */
enum class QuizSessionPhase {
    QUESTION,
    SUBMITTING,
    FEEDBACK_CORRECT,
    FEEDBACK_WRONG,
    RECITE_REVEALED,
    AI_LOADING,
    AI_AWAITING_KEY,
    AI_CONTENT,
    AI_ERROR,
    WAITING_NEXT,
}

enum class OptionVisualState {
    /** 未选择 */
    NORMAL,

    /** 多选已选态（截图未出现，按主色体系推导） */
    SELECTED,

    /** 正确项 */
    CORRECT,

    /** 错选项 */
    WRONG,
}

enum class AnswerSheetStatus {
    UNANSWERED,
    CURRENT,
    CORRECT,
    WRONG,
    /** 背题模式中已查看的题号（不表示答对或答错）。 */
    REVEALED,
}

enum class QuizBottomBarLayout {
    /** 竖屏：水平分散布局 */
    DISTRIBUTED,

    /** 宽屏：图标在上、文字在下的紧凑布局，靠右 */
    COMPACT,

    /** 答题卡面板顶部：只显示水平内容，不处理导航栏 inset */
    SHEET,
}

data class QuizOptionUi(
    val id: String,
    val text: String,
    val visualState: OptionVisualState = OptionVisualState.NORMAL,
)

/** 横向拖拽时露出相邻题目的题目/选项预览（不参与作答，仅展示）。 */
data class QuizNeighborUi(
    val questionKind: QuestionKind,
    val questionTitle: String,
    val options: List<QuizOptionUi> = emptyList(),
    val fillBlankText: String = "",
)

data class QuizBottomBarUi(
    val correctCount: Int,
    val wrongCount: Int,
    val currentNumber: Int,
    val totalQuestions: Int,
    val isFavorite: Boolean = false,
)

/** 宽屏已作答时的精简答案条。 */
data class CompactAnswerUi(
    val correctLabel: String,
    val selectedLabel: String,
)

/** 竖屏已作答时的试题详解（不含考点、错误率、难度、法规参考等元信息）。 */
data class DetailedExplanationUi(
    val correctAnswerLabel: String,
    val commonWrongAnswerLabel: String?,
    val officialInterpretation: String,
)

data class AnswerSheetItemUi(
    val number: Int,
    val status: AnswerSheetStatus,
    val isNew: Boolean = false,
)

data class AnswerSheetUiState(
    val items: List<AnswerSheetItemUi>,
)

data class QuizUiState(
    val mode: QuizMode,
    val questionKind: QuestionKind,
    val questionTitle: String,
    val options: List<QuizOptionUi>,
    val bottomBar: QuizBottomBarUi,
    /** 结果反馈或背题状态下由上游设为 false，普通/多选作答时为 true。 */
    val optionsEnabled: Boolean = true,
    val showConfirmButton: Boolean = false,
    val compactAnswer: CompactAnswerUi? = null,
    val explanation: DetailedExplanationUi? = null,
    val answerSheet: AnswerSheetUiState? = null,
    val phase: QuizSessionPhase = QuizSessionPhase.QUESTION,
    val fillBlankText: String = "",
    val aiContent: String? = null,
    val errorMessage: String? = null,
    val aiActionsAvailable: Boolean = true,
    val aiSaved: Boolean = false,
    val allQuestionsDone: Boolean = false,
    /** 当前题是否已在 user_data.favorite 中（1 基题号 JSON）。 */
    val isFavorite: Boolean = false,
    /** 处于“报错→重新提交答案”流程：本题显示为可作答，提交将先弹覆盖确认。 */
    val isCorrectionMode: Boolean = false,
    val previousQuestion: QuizNeighborUi? = null,
    val nextQuestion: QuizNeighborUi? = null,
)
