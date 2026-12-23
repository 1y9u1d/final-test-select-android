package com.example.quiz.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 本地 ImageVector 图标。只还原截图用到的细线/实心符号，不引入图标库和位图资源。
 */
object QuizIcons {
    val Back: ImageVector = stroked(
        name = "QuizBack",
        pathData = "M15,5 L8.5,12 L15,19",
        strokeWidth = 1.6f,
    )

    val Settings: ImageVector = filled(
        name = "QuizSettings",
        // Material Icons Outlined “settings”：比实心版本更接近截图里的细线齿轮。
        pathData = "M19.43,12.98c0.04,-0.32 0.07,-0.64 0.07,-0.98 0,-0.34 -0.03,-0.66 -0.07,-0.98" +
            "l2.11,-1.65c0.19,-0.15 0.24,-0.42 0.12,-0.64l-2,-3.46c-0.09,-0.16 -0.26,-0.25 -0.44,-0.25" +
            "c-0.06,0 -0.12,0.01 -0.17,0.03l-2.49,1c-0.52,-0.4 -1.08,-0.73 -1.69,-0.98l-0.38,-2.65" +
            "C14.46,2.18 14.25,2 14,2h-4c-0.25,0 -0.46,0.18 -0.49,0.42l-0.38,2.65" +
            "c-0.61,0.25 -1.17,0.59 -1.69,0.98l-2.49,-1c-0.06,-0.02 -0.12,-0.03 -0.18,-0.03" +
            "c-0.17,0 -0.34,0.09 -0.43,0.25l-2,3.46c-0.13,0.22 -0.07,0.49 0.12,0.64l2.11,1.65" +
            "c-0.04,0.32 -0.07,0.65 -0.07,0.98 0,0.33 0.03,0.66 0.07,0.98l-2.11,1.65" +
            "c-0.19,0.15 -0.24,0.42 -0.12,0.64l2,3.46c0.09,0.16 0.26,0.25 0.44,0.25" +
            "c0.06,0 0.12,-0.01 0.17,-0.03l2.49,-1c0.52,0.4 1.08,0.73 1.69,0.98l0.38,2.65" +
            "c0.03,0.24 0.24,0.42 0.49,0.42h4c0.25,0 0.46,-0.18 0.49,-0.42l0.38,-2.65" +
            "c0.61,-0.25 1.17,-0.59 1.69,-0.98l2.49,1c0.06,0.02 0.12,0.03 0.18,0.03" +
            "c0.17,0 0.34,-0.09 0.43,-0.25l2,-3.46c0.12,-0.22 0.07,-0.49 -0.12,-0.64l-2.11,-1.65z" +
            "M17.45,11.27c0.04,0.31 0.05,0.52 0.05,0.73 0,0.21 -0.02,0.43 -0.05,0.73l-0.14,1.13" +
            "l0.89,0.7 1.08,0.84 -0.7,1.21 -1.27,-0.51 -1.04,-0.42 -0.9,0.68" +
            "c-0.43,0.32 -0.84,0.56 -1.25,0.73l-1.06,0.43 -0.16,1.13 -0.2,1.35h-1.4l-0.19,-1.35" +
            "-0.16,-1.13 -1.06,-0.43c-0.43,-0.18 -0.83,-0.41 -1.23,-0.71l-0.91,-0.7 -1.06,0.43" +
            "-1.27,0.51 -0.7,-1.21 1.08,-0.84 0.89,-0.7 -0.14,-1.13" +
            "c-0.03,-0.31 -0.05,-0.54 -0.05,-0.74s0.02,-0.43 0.05,-0.73l0.14,-1.13 -0.89,-0.7" +
            "-1.08,-0.84 0.7,-1.21 1.27,0.51 1.04,0.42 0.9,-0.68" +
            "c0.43,-0.32 0.84,-0.56 1.25,-0.73l1.06,-0.43 0.16,-1.13 0.2,-1.35h1.39l0.19,1.35" +
            "0.16,1.13 1.06,0.43c0.43,0.18 0.83,0.41 1.23,0.71l0.91,0.7 1.06,-0.43 1.27,-0.51" +
            "l0.7,1.21 -1.07,0.85 -0.89,0.7 0.14,1.13zM12,8c-2.21,0 -4,1.79 -4,4 0,2.21 1.79,4 4,4" +
            "c2.21,0 4,-1.79 4,-4 0,-2.21 -1.79,-4 -4,-4zM12,14c-1.1,0 -2,-0.9 -2,-2 0,-1.1 0.9,-2 2,-2" +
            "c1.1,0 2,0.9 2,2 0,1.1 -0.9,2 -2,2z",
    )

    val Check: ImageVector = filled(
        name = "QuizCheck",
        pathData = "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z",
    )

    val Close: ImageVector = filled(
        name = "QuizClose",
        pathData = "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 " +
            "12,13.41 17.59,19 19,17.59 13.41,12z",
    )

    val Grid: ImageVector = filled(
        name = "QuizGrid",
        pathData = "M3,3v8h8V3H3zM9,9H5V5h4V9zM3,13v8h8v-8H3zM9,19H5v-4h4V19z" +
            "M13,3v8h8V3H13zM19,9h-4V5h4V9zM13,13v8h8v-8H13zM19,19h-4v-4h4V19z",
    )

    val Sync: ImageVector = filled(
        name = "QuizSync",
        pathData = "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6 0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46" +
            "C19.54,15.03 20,13.57 20,12c0,-4.42 -3.58,-8 -8,-8zM12,18c-3.31,0 -6,-2.69 -6,-6 " +
            "0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4 -4,-4v3z",
    )

    val Warning: ImageVector = filled(
        name = "QuizWarning",
        pathData = "M12,5.99L19.53,19H4.47L12,5.99M12,3C11.45,3 10.95,3.3 10.68,3.78L2.09,18.55" +
            "C1.54,19.5 2.23,20.7 3.33,20.7H20.67C21.77,20.7 22.46,19.5 21.91,18.55L13.32,3.78" +
            "C13.05,3.3 12.55,3 12,3ZM13,16H11V18H13V16ZM13,10H11V14H13V10Z",
    )

    val EmptyInbox: ImageVector = filled(
        name = "QuizEmptyInbox",
        pathData = "M19,3H4.99C3.89,3 3.01,3.9 3.01,5L3,19c0,1.1 0.89,2 1.99,2H19" +
            "c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM19,15h-4c0,1.66 -1.35,3 -3,3" +
            "s-3,-1.34 -3,-3H4.99V5H19v10z",
    )

    // 首页与功能选择页新增图标（没有截图参考，沿用 24dp 细线/实心体系）。
    val Book: ImageVector = stroked(
        name = "QuizBook",
        pathData = "M12,6.5C10,5.1 7.4,4.5 4,4.5v14c3.4,0 6,0.6 8,2 2,-1.4 4.6,-2 8,-2v-14" +
            "c-3.4,0 -6,0.6 -8,2z M12,6.5v14",
        strokeWidth = 1.6f,
    )

    val ChevronRight: ImageVector = stroked(
        name = "QuizChevronRight",
        pathData = "M9,5 L16,12 L9,19",
        strokeWidth = 1.8f,
    )

    val Order: ImageVector = stroked(
        name = "QuizOrder",
        pathData = "M4,6h12 M4,12h12 M4,18h8 M17,15l3,3 -3,3",
        strokeWidth = 1.8f,
    )

    val Shuffle: ImageVector = filled(
        name = "QuizShuffle",
        pathData = "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20" +
            " 17.96,7.46 20,9.5V4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z",
    )

    val WrongBook: ImageVector = stroked(
        name = "QuizWrongBook",
        pathData = "M7,3h10v18l-5,-3.5 -5,3.5z M10,8l4,4 M14,8l-4,4",
        strokeWidth = 1.7f,
    )

    val Exam: ImageVector = stroked(
        name = "QuizExam",
        pathData = "M12,5a8,8 0 1 0 0,16a8,8 0 1 0 0,-16 M12,9v4l3,2 M9,2h6 M12,2v3",
        strokeWidth = 1.7f,
    )

    val Delete: ImageVector = stroked(
        name = "QuizDelete",
        pathData = "M4,7h16 M9,7V4h6v3 M6.5,7l1,13h9l1,-13 M10,11v5 M14,11v5",
        strokeWidth = 1.7f,
    )

    val Chart: ImageVector = stroked(
        name = "QuizChart",
        pathData = "M4,20V4 M4,20h16 M8,20v-6 M12,20V8 M16,20v-9 M20,20V5",
        strokeWidth = 1.8f,
    )

    // 截图底部“收藏”为空心星；收藏后使用同形状实心星区分状态。
    val StarOutline: ImageVector = stroked(
        name = "QuizStarOutline",
        pathData = "M12,2.8 L14.9,8.6 21.2,9.5 16.6,14 17.7,20.3 12,17.3 " +
            "6.3,20.3 7.4,14 2.8,9.5 9.1,8.6 Z",
        strokeWidth = 1.6f,
    )

    val StarFilled: ImageVector = filled(
        name = "QuizStarFilled",
        pathData = "M12,2.8 L14.9,8.6 21.2,9.5 16.6,14 17.7,20.3 12,17.3 " +
            "6.3,20.3 7.4,14 2.8,9.5 9.1,8.6 Z",
    )

    private fun filled(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = SolidColor(Color.Black),
        ).build()

    private fun stroked(
        name: String,
        pathData: String,
        strokeWidth: Float,
    ): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
