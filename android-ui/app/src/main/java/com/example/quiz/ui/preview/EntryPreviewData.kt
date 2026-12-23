package com.example.quiz.ui.preview

import com.example.quiz.ui.model.SubjectUi

/**
 * 入口页假数据。科目名称和题量来自本地题库快照（只读），仅用于 UI 展示。
 * title 原样保留数据库中的括号写法。
 */
object EntryPreviewData {
    val subjects: List<SubjectUi> = listOf(
        SubjectUi(id = 1, title = "基本级执法资格考试", questionCount = 645),
        SubjectUi(id = 2, title = "基本级执法资格考试(学习通版)", questionCount = 1244),
        SubjectUi(id = 3, title = "全国大学生大数据分析技术技能大赛", questionCount = 146),
        SubjectUi(id = 4, title = "治安学", questionCount = 195),
        SubjectUi(id = 5, title = "网络安全监管", questionCount = 60),
        SubjectUi(id = 6, title = "马原(ai题目)", questionCount = 150),
        SubjectUi(id = 7, title = "行政法(ai题目)", questionCount = 180),
        SubjectUi(id = 8, title = "数据库原理与应用", questionCount = 44),
        SubjectUi(id = 9, title = "面向对象程序设计", questionCount = 101),
        SubjectUi(id = 10, title = "信息安全技术体系", questionCount = 74),
        SubjectUi(id = 11, title = "毛概（ai题目）", questionCount = 200),
        SubjectUi(id = 12, title = "习概", questionCount = 338),
        SubjectUi(id = 13, title = "计算机网络", questionCount = 100),
    )

    val defaultSubject: SubjectUi
        get() = subjects.first()
}
