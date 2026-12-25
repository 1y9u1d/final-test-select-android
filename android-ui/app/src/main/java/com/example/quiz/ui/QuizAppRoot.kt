package com.example.quiz.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.quiz.R
import com.example.quiz.presentation.AppDestination
import com.example.quiz.presentation.AppDialog
import com.example.quiz.presentation.QuizAppUiState
import com.example.quiz.presentation.QuizViewModel
import com.example.quiz.ui.components.GradientPillButton
import com.example.quiz.ui.components.OutlinedPillButton
import com.example.quiz.ui.screens.HomeScreen
import com.example.quiz.ui.screens.AboutScreen
import com.example.quiz.ui.screens.ModeSelectionScreen
import com.example.quiz.ui.screens.PracticeResultScreen
import com.example.quiz.ui.screens.QuizScreen
import com.example.quiz.ui.screens.SettingsScreen
import com.example.quiz.ui.screens.StatisticsScreen
import com.example.quiz.ui.screens.UpdateScreen
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect
import androidx.compose.ui.res.stringResource

/**
 * 真实应用的根 Composable：只观察 QuizViewModel.uiState，并通过 Intent 回调驱动 ViewModel。
 * 所有 loading / empty / error / quiz / statistics / result 状态均在运行时路径上。
 */
@Composable
fun QuizAppRoot(viewModel: QuizViewModel) {
    val state: QuizAppUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = QuizTheme.colors
    BackHandler(
        enabled = state.dialog == null && state.destination in setOf(
            AppDestination.MODE_SELECTION,
            AppDestination.QUIZ,
            AppDestination.RESULT,
            AppDestination.STATISTICS,
            AppDestination.SETTINGS,
            AppDestination.ABOUT,
            AppDestination.UPDATE,
        ),
    ) {
        when (state.destination) {
            AppDestination.MODE_SELECTION -> viewModel.backToHome()
            AppDestination.QUIZ -> viewModel.onQuizBackClick()
            AppDestination.RESULT, AppDestination.STATISTICS -> viewModel.backToModeSelection()
            AppDestination.SETTINGS -> viewModel.closeSettings()
            AppDestination.ABOUT -> viewModel.closeAbout()
            AppDestination.UPDATE -> viewModel.closeUpdate()
            else -> Unit
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        when (state.destination) {
            AppDestination.LOADING -> LoadingScreen(
                message = stringResource(R.string.loading_app),
            )
            AppDestination.ERROR -> ErrorScreen(
                message = state.errorMessage ?: stringResource(R.string.generic_error_message),
                onRetry = viewModel::retry,
            )
            AppDestination.HOME -> HomeScreen(
                subjects = state.home.subjects,
                bankVersion = state.home.version,
                hiddenSubjects = state.home.hiddenSubjects,
                onSubjectClick = viewModel::selectSubject,
                onSettingsClick = viewModel::openSettings,
                onHideSubject = viewModel::hideSubject,
                onUnhideSubject = viewModel::unhideSubject,
                onDeleteSubject = viewModel::deleteSubject,
            )
            AppDestination.MODE_SELECTION -> {
                val subject = state.selectedSubject
                if (subject == null) {
                    LoadingScreen(message = stringResource(R.string.loading_app))
                } else {
                    ModeSelectionScreen(
                        subject = subject,
                        onBackClick = viewModel::backToHome,
                        onModeClick = viewModel::onModeSelected,
                    )
                }
            }
            AppDestination.QUIZ -> {
                val quiz = state.quiz
                if (quiz == null) {
                    LoadingScreen(message = stringResource(R.string.loading_quiz))
                } else {
                    QuizScreen(
                        state = quiz,
                        onBackClick = viewModel::onQuizBackClick,
                        onOptionClick = viewModel::onOptionClick,
                        onConfirmClick = viewModel::onConfirmClick,
                        onAnswerSheetClick = viewModel::openAnswerSheet,
                        onDismissAnswerSheet = viewModel::closeAnswerSheet,
                        onQuestionClick = viewModel::onAnswerSheetQuestionClick,
                        onReportClick = viewModel::onReportClick,
                        onGenerateExplanationClick = viewModel::onGenerateExplanationClick,
                        onNextClick = viewModel::onNextClick,
                        onFillBlankChange = viewModel::onFillBlankChange,
                        onSaveAnalysisClick = viewModel::onSaveAnalysisClick,
                        runtimeMode = true,
                        onSwipePrevious = viewModel::onSwipePrevious,
                        onSwipeNext = viewModel::onSwipeNext,
                        onFinishClick = viewModel::finishSession,
                        onCancelCorrectionClick = viewModel::cancelCorrection,
                        onFavoriteClick = viewModel::onToggleFavoriteClick,
                    )
                }
            }
            AppDestination.RESULT -> {
                val result = state.result
                if (result == null) {
                    LoadingScreen(message = stringResource(R.string.loading_app))
                } else {
                    PracticeResultScreen(
                        state = result,
                        onBackClick = viewModel::backToModeSelection,
                        onSyncClick = {},
                        onReviewWrongClick = viewModel::reviewWrong,
                        onReturnToLibraryClick = viewModel::returnToLibrary,
                        showSyncButton = false,
                    )
                }
            }
            AppDestination.STATISTICS -> {
                val statistics = state.statistics
                if (statistics == null) {
                    LoadingScreen(message = stringResource(R.string.loading_app))
                } else {
                    StatisticsScreen(
                        state = statistics,
                        onBackClick = viewModel::backToModeSelection,
                    )
                }
            }
            AppDestination.SETTINGS -> {
                val settings = state.settings
                if (settings == null) {
                    LoadingScreen(message = stringResource(R.string.loading_app))
                } else {
                    SettingsScreen(
                        state = settings,
                        onBackClick = viewModel::closeSettings,
                        onImportQuestionBank = viewModel::importQuestionBank,
                        onSaveAiSettings = viewModel::saveAiSettings,
                        onFetchModels = viewModel::fetchModels,
                        onSelectModel = viewModel::selectModel,
                        onClearAllData = viewModel::clearAllData,
                        onExportUserData = viewModel::exportUserData,
                        onImportUserData = viewModel::importUserData,
                        onAboutClick = viewModel::openAbout,
                        onCheckUpdateClick = viewModel::openUpdate,
                        onSaveAnalysisArchivePath = viewModel::saveAnalysisArchivePath,
                        onRefreshAnalysisStoragePermission = viewModel::refreshAnalysisStoragePermission,
                    )
                }
            }
            AppDestination.ABOUT -> AboutScreen(onBackClick = viewModel::closeAbout)
            AppDestination.UPDATE -> {
                val update = state.update
                if (update == null) {
                    LoadingScreen(message = stringResource(R.string.update_title))
                } else {
                    UpdateScreen(
                        state = update,
                        onBackClick = viewModel::closeUpdate,
                        onCheckAgain = viewModel::checkForUpdates,
                        onInstallUpdate = viewModel::installDownloadedUpdate,
                    )
                }
            }
        }

        if (state.busy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.onPrimary)
            }
        }
    }

    when (val dialog = state.dialog) {
        is AppDialog.Message -> MessageDialog(
            dialog = dialog,
            onDismiss = viewModel::dismissDialog,
        )
        is AppDialog.ApiKey -> ApiKeyDialog(
            dialog = dialog,
            onSubmit = viewModel::onApiKeySubmit,
            onCancel = viewModel::cancelApiKey,
        )
        is AppDialog.ConfirmAnswerOverride -> AnswerOverrideDialog(
            dialog = dialog,
            onConfirm = viewModel::confirmAnswerOverride,
            onCancel = viewModel::cancelAnswerOverride,
        )
        null -> Unit
    }
}

@Composable
private fun LoadingScreen(message: String) {
    val colors = QuizTheme.colors
    SystemBarsEffect(
        useDarkStatusBarIcons = !colors.isDark,
        useDarkNavigationBarIcons = !colors.isDark,
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = colors.primary)
        Spacer(modifier = Modifier.height(QuizDimens.Space16))
        Text(
            text = message,
            style = QuizTextStyles.body,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun ErrorScreen(
    message: String,
    onRetry: () -> Unit,
) {
    val colors = QuizTheme.colors
    SystemBarsEffect(
        useDarkStatusBarIcons = !colors.isDark,
        useDarkNavigationBarIcons = !colors.isDark,
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(QuizDimens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.error_title),
            style = QuizTextStyles.resultTitle,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(QuizDimens.Space12))
        Text(
            text = message,
            style = QuizTextStyles.body,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 520.dp),
        )
        Spacer(modifier = Modifier.height(QuizDimens.Space24))
        GradientPillButton(
            text = stringResource(R.string.retry),
            onClick = onRetry,
            modifier = Modifier.widthIn(min = 180.dp),
        )
    }
}

@Composable
private fun MessageDialog(
    dialog: AppDialog.Message,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialog.title) },
        text = { Text(dialog.message) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_ack))
            }
        },
    )
}

@Composable
private fun ApiKeyDialog(
    dialog: AppDialog.ApiKey,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var apiKey by remember(dialog) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.api_key_dialog_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = dialog.prompt?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.api_key_default_prompt),
                    style = QuizTextStyles.body,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(stringResource(R.string.api_key_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                Text(
                    text = stringResource(R.string.api_key_privacy),
                    style = QuizTextStyles.caption,
                    color = QuizTheme.colors.textSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(apiKey) }) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    )
}

@Composable
private fun AnswerOverrideDialog(
    dialog: AppDialog.ConfirmAnswerOverride,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.confirm_override_title)) },
        text = {
            Text(stringResource(R.string.confirm_override_message, dialog.answerLabel))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.confirm_override_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    )
}
