package com.example.quiz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.ui.components.EmptyState
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.components.ResultHeroBackground
import com.example.quiz.ui.components.SubjectListItem
import com.example.quiz.ui.model.SubjectUi
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect

/**
 * 首页：题库选择。
 *
 * 复用结果页的蓝青渐变头图 + 圆角列表面板，展示科目名称与题量。
 * 纯展示 Screen：不读取题库，不决定选中科目；点击列表项回调 [onSubjectClick]，
 * 长按题库弹出菜单，可隐藏/取消隐藏或删除。
 */
@Composable
fun HomeScreen(
    subjects: List<SubjectUi>,
    bankVersion: String,
    onSubjectClick: (SubjectUi) -> Unit,
    modifier: Modifier = Modifier,
    onSettingsClick: () -> Unit = {},
    hiddenSubjects: List<SubjectUi> = emptyList(),
    onHideSubject: (SubjectUi) -> Unit = {},
    onUnhideSubject: (SubjectUi) -> Unit = {},
    onDeleteSubject: (SubjectUi) -> Unit = {},
) {
    val colors = QuizTheme.colors
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var menuSubjectId by remember { mutableStateOf<Int?>(null) }
    var pendingDelete by remember { mutableStateOf<SubjectUi?>(null) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val expanded = maxWidth >= 600.dp
        val horizontalPadding = if (expanded) {
            QuizDimens.ListPanelPaddingWide
        } else {
            QuizDimens.ListPanelPadding
        }
        // 浅色用浅灰底 + 白卡片；深色用页面底色 + 较亮卡片，保证卡片层级清楚。
        val panelColor = if (colors.isDark) colors.background else colors.surfaceMuted

        SystemBarsEffect(
            useDarkStatusBarIcons = false,
            useDarkNavigationBarIcons = !colors.isDark,
        )

        ResultHeroBackground(
            modifier = Modifier
                .fillMaxWidth()
                .height(QuizDimens.HomeHeroHeight),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            HomeHeader(
                subjectCount = subjects.size,
                bankVersion = bankVersion,
                expanded = expanded,
                onSettingsClick = onSettingsClick,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(
                    topStart = QuizDimens.ListPanelCorner,
                    topEnd = QuizDimens.ListPanelCorner,
                ),
                color = panelColor,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    if (subjects.isEmpty() && hiddenSubjects.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                title = stringResource(R.string.home_empty_title),
                                description = stringResource(R.string.home_empty_description),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = QuizDimens.ListContentMaxWidth)
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .navigationBarsPadding(),
                            contentPadding = PaddingValues(
                                horizontal = horizontalPadding,
                                vertical = QuizDimens.ListPanelPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(QuizDimens.ListItemSpacing),
                        ) {
                            item(key = "long_press_hint") {
                                Text(
                                    text = stringResource(R.string.home_long_press_hint),
                                    style = QuizTextStyles.caption,
                                    color = colors.textTertiary,
                                    modifier = Modifier.padding(horizontal = QuizDimens.Space4),
                                )
                            }
                            items(
                                items = subjects,
                                key = { subject -> "subject-${subject.id}" },
                            ) { subject ->
                                HomeSubjectRow(
                                    subject = subject,
                                    hidden = false,
                                    menuOpen = menuSubjectId == subject.id,
                                    onMenuOpen = { menuSubjectId = subject.id },
                                    onMenuDismiss = {
                                        if (menuSubjectId == subject.id) menuSubjectId = null
                                    },
                                    onClick = { onSubjectClick(subject) },
                                    onHide = {
                                        menuSubjectId = null
                                        onHideSubject(subject)
                                    },
                                    onUnhide = {},
                                    onDelete = {
                                        menuSubjectId = null
                                        pendingDelete = subject
                                    },
                                )
                            }
                            if (hiddenSubjects.isNotEmpty()) {
                                item(key = "hidden_toggle") {
                                    TextButton(
                                        onClick = { showHidden = !showHidden },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = if (showHidden) {
                                                stringResource(R.string.home_hidden_toggle_collapse)
                                            } else {
                                                stringResource(
                                                    R.string.home_hidden_toggle, hiddenSubjects.size
                                                )
                                            },
                                            color = colors.primary,
                                        )
                                    }
                                }
                                if (showHidden) {
                                    items(
                                        items = hiddenSubjects,
                                        key = { subject -> "hidden-${subject.id}" },
                                    ) { subject ->
                                        HomeSubjectRow(
                                            subject = subject,
                                            hidden = true,
                                            menuOpen = menuSubjectId == subject.id,
                                            onMenuOpen = { menuSubjectId = subject.id },
                                            onMenuDismiss = {
                                                if (menuSubjectId == subject.id) menuSubjectId = null
                                            },
                                            onClick = { onSubjectClick(subject) },
                                            onHide = {},
                                            onUnhide = {
                                                menuSubjectId = null
                                                onUnhideSubject(subject)
                                            },
                                            onDelete = {
                                                menuSubjectId = null
                                                pendingDelete = subject
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.subject_delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.subject_delete_confirm_message, target.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteSubject(target)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.subject_delete_confirm_ok),
                        color = colors.wrong,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}

@Composable
private fun HomeSubjectRow(
    subject: SubjectUi,
    hidden: Boolean,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onClick: () -> Unit,
    onHide: () -> Unit,
    onUnhide: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = QuizTheme.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        SubjectListItem(
            subject = subject,
            onClick = onClick,
            onLongClick = onMenuOpen,
            hidden = hidden,
        )
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = onMenuDismiss,
        ) {
            if (hidden) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.subject_menu_unhide)) },
                    onClick = onUnhide,
                )
            } else {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.subject_menu_hide)) },
                    onClick = onHide,
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.subject_menu_delete),
                        color = colors.wrong,
                    )
                },
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun HomeHeader(
    subjectCount: Int,
    bankVersion: String,
    expanded: Boolean,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = QuizDimens.ListContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = if (expanded) QuizDimens.Space24 else QuizDimens.Space20)
                .padding(
                    top = QuizDimens.HomeHeaderTopPadding,
                    bottom = QuizDimens.HomeHeaderBottomPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_title),
                    style = QuizTextStyles.homeTitle,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space6))
                Text(
                    text = stringResource(R.string.home_subject_count, subjectCount),
                    style = QuizTextStyles.pageSubtitle,
                    color = Color.White.copy(alpha = 0.88f),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space4))
                Text(
                    text = stringResource(
                        R.string.home_bank_version_label,
                        bankVersion.ifBlank { stringResource(R.string.home_bank_version_unknown) },
                    ),
                    style = QuizTextStyles.caption,
                    color = Color.White.copy(alpha = 0.76f),
                )
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(QuizDimens.TouchTarget),
            ) {
                Icon(
                    imageVector = QuizIcons.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
