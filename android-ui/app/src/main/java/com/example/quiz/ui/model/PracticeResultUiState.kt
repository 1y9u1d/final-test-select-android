package com.example.quiz.ui.model

/**
 * 练习结果页的纯展示数据。数值仅用于展示，不在 UI 层进行计算。
 */
data class PracticeResultUiState(
    val correctRatePercent: Int,
    val elapsedText: String,
    val wrongCount: Int,
    val answeredCount: Int,
    val practicedCount: Int,
    val totalBankCount: Int,
    val errorRatePercent: Int,
    /** 以下字段来自 Java SessionSummary；旧 Preview 数据可以不传。 */
    val score: Int? = null,
    val singleJudgeWrong: Int = 0,
    val multipleWrong: Int = 0,
    val fillBlankWrong: Int = 0,
    val fullScore: Int? = null,
    val passed: Boolean? = null,
    val isExam: Boolean = false,
    val modeLabel: String? = null,
    val totalQuestions: Int = 0,
)
