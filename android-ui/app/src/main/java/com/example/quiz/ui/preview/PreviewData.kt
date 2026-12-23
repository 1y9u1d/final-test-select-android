package com.example.quiz.ui.preview

import com.example.quiz.ui.model.AnswerSheetItemUi
import com.example.quiz.ui.model.AnswerSheetStatus
import com.example.quiz.ui.model.AnswerSheetUiState
import com.example.quiz.ui.model.CompactAnswerUi
import com.example.quiz.ui.model.DetailedExplanationUi
import com.example.quiz.ui.model.OptionVisualState
import com.example.quiz.ui.model.PracticeResultUiState
import com.example.quiz.ui.model.QuestionKind
import com.example.quiz.ui.model.QuizBottomBarUi
import com.example.quiz.ui.model.QuizMode
import com.example.quiz.ui.model.QuizOptionUi
import com.example.quiz.ui.model.QuizUiState

/**
 * Preview 专用假数据，题干/选项/数值取自用户提供的截图。
 * 不参与业务逻辑，不包含正确率或答题计算。
 */
object QuizPreviewData {

    private fun option(
        id: String,
        text: String,
        state: OptionVisualState = OptionVisualState.NORMAL,
    ) = QuizOptionUi(id = id, text = text, visualState = state)

    /** 图1/图2：竖屏单选未作答。 */
    fun singleUnanswered(): QuizUiState = QuizUiState(
        mode = QuizMode.ANSWER,
        questionKind = QuestionKind.SINGLE,
        questionTitle = "已取得小型汽车准驾车型资格多少年以上，可以申请增加中型客车准驾车型？",
        options = listOf(
            option("A", "1"),
            option("B", "2"),
            option("C", "3"),
            option("D", "5"),
        ),
        bottomBar = QuizBottomBarUi(
            correctCount = 0,
            wrongCount = 0,
            currentNumber = 1,
            totalQuestions = 2182,
        ),
    )

    /** 图3：竖屏单选答错并展示详解。 */
    fun singleWrongDetailed(): QuizUiState = QuizUiState(
        mode = QuizMode.ANSWER,
        questionKind = QuestionKind.SINGLE,
        questionTitle = "驾驶报废机动车上路行驶的驾驶人，除按规定罚款外，还要受到哪种处理？",
        options = listOf(
            option("A", "撤销驾驶许可"),
            option("B", "收缴驾驶证"),
            option("C", "强制恢复车况", OptionVisualState.WRONG),
            option("D", "吊销驾驶证", OptionVisualState.CORRECT),
        ),
        bottomBar = QuizBottomBarUi(
            correctCount = 0,
            wrongCount = 1,
            currentNumber = 17,
            totalQuestions = 2182,
        ),
        optionsEnabled = false,
        compactAnswer = CompactAnswerUi(
            correctLabel = "D",
            selectedLabel = "C",
        ),
        explanation = DetailedExplanationUi(
            correctAnswerLabel = "D",
            commonWrongAnswerLabel = "A",
            officialInterpretation = "本题主要考察机动车强制报废相关规定。驾驶报废的机动车上路非常危险，" +
                "除了按规定罚款，还要吊销其驾驶证。因此选择“吊销驾驶证”。",
        ),
    )

    /** 图4：答题卡打开；底层是第20题判断题。 */
    fun answerSheetOpen(): QuizUiState = QuizUiState(
        mode = QuizMode.ANSWER,
        questionKind = QuestionKind.JUDGE,
        questionTitle = "不得驾驶具有安全隐患的机动车上道路行驶。",
        options = listOf(
            option("A", "正确"),
            option("B", "错误"),
        ),
        bottomBar = QuizBottomBarUi(
            correctCount = 2,
            wrongCount = 1,
            currentNumber = 20,
            totalQuestions = 2182,
        ),
        answerSheet = AnswerSheetUiState(items = sheetItems()),
    )

    /** 图5：横屏单选答错紧凑反馈。 */
    fun wideSingleWrong(): QuizUiState = QuizUiState(
        mode = QuizMode.ANSWER,
        questionKind = QuestionKind.SINGLE,
        questionTitle = "申请人在道路上学习驾驶时，未按照公安机关交通管理部门指定的路线、时间进行的，" +
            "由公安机关交通管理部门对教练员或随车指导人员处多少元罚款？",
        options = listOf(
            option("A", "20元以上200元以下", OptionVisualState.CORRECT),
            option("B", "200元以上500元以下", OptionVisualState.WRONG),
            option("C", "1000元以上2000元以下"),
            option("D", "200元以上1000元以下"),
        ),
        bottomBar = QuizBottomBarUi(
            correctCount = 5,
            wrongCount = 2,
            currentNumber = 54,
            totalQuestions = 1836,
        ),
        optionsEnabled = false,
        compactAnswer = CompactAnswerUi(
            correctLabel = "A",
            selectedLabel = "B",
        ),
    )

    /** 图6：多选未作答，0 题已选但确认按钮完整高亮。 */
    fun multiUnanswered(): QuizUiState = QuizUiState(
        mode = QuizMode.ANSWER,
        questionKind = QuestionKind.MULTIPLE,
        questionTitle = "驾驶机动车通过学校时要注意什么？",
        options = listOf(
            option("A", "观察标志标线"),
            option("B", "减速慢行"),
            option("C", "不要鸣喇叭"),
            option("D", "快速通过"),
        ),
        bottomBar = QuizBottomBarUi(
            correctCount = 0,
            wrongCount = 0,
            currentNumber = 134,
            totalQuestions = 1509,
        ),
        showConfirmButton = true,
    )

    /** 图8：横屏深色判断题（竖屏 Preview 也可复用该状态检验深色主题）。 */
    fun judgeUnanswered(): QuizUiState = QuizUiState(
        mode = QuizMode.ANSWER,
        questionKind = QuestionKind.JUDGE,
        questionTitle = "驾驶机动车经过居民区时，应持续鸣喇叭提醒行人和非机动车让行。",
        options = listOf(
            option("A", "正确"),
            option("B", "错误"),
        ),
        bottomBar = QuizBottomBarUi(
            correctCount = 1,
            wrongCount = 1,
            currentNumber = 160,
            totalQuestions = 1509,
        ),
    )

    /** 图7：练习结果。 */
    fun result(): PracticeResultUiState = PracticeResultUiState(
        correctRatePercent = 50,
        elapsedText = "00:31",
        wrongCount = 1,
        answeredCount = 2,
        practicedCount = 2,
        totalBankCount = 1509,
        errorRatePercent = 50,
    )

    private fun sheetItems(): List<AnswerSheetItemUi> {
        val specialStatuses = mapOf(
            17 to AnswerSheetStatus.WRONG,
            18 to AnswerSheetStatus.CORRECT,
            19 to AnswerSheetStatus.CORRECT,
            20 to AnswerSheetStatus.CURRENT,
        )
        val newQuestionNumbers = setOf(13, 15, 16, 23, 25, 27, 34, 35, 36)
        return (1..36).map { number ->
            AnswerSheetItemUi(
                number = number,
                status = specialStatuses[number] ?: AnswerSheetStatus.UNANSWERED,
                isNew = number in newQuestionNumbers,
            )
        }
    }
}
