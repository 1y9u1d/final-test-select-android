package com.example.quiz.ui.model

/**
 * 首页 / 功能选择页的纯展示数据。
 * questionCount 只用于列表展示，读取题库和统计题量由后续业务层负责。
 */
data class SubjectUi(
    val id: Int,
    val title: String,
    val questionCount: Int,
)

/**
 * 科目选择后提供的刷题入口。是否执行清除、是否二次确认都由后续业务/交互决定。
 */
enum class PracticeModeOption {
    SEQUENTIAL,
    RANDOM,
    WRONG_REVIEW,
    FAVORITE,
    EXAM,
    RECITE,
    CLEAR_DATA,
    STATISTICS,
}
