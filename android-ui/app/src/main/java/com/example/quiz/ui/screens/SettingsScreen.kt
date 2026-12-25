package com.example.quiz.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.data.AnalysisArchiveSettings
import com.example.quiz.presentation.SettingsUiState
import com.example.quiz.ui.components.GradientPillButton
import com.example.quiz.ui.components.OutlinedPillButton
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 设置页：题库导入、API Key 重写、服务 URL、大模型提示词 hint、模型拉取/选择、清除所有数据。
 * 纯展示 + 回调；文件/数据库/网络与加密都在 ViewModel/Repository 完成。
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBackClick: () -> Unit,
    onImportQuestionBank: (Uri) -> Unit,
    onSaveAiSettings: (apiKeyInput: String, serviceUrlInput: String, promptHintInput: String) -> Unit,
    onFetchModels: (apiKeyInput: String, serviceUrlInput: String, promptHintInput: String) -> Unit,
    onSelectModel: (String) -> Unit,
    onClearAllData: () -> Unit,
    onExportUserData: (Uri) -> Unit,
    onImportUserData: (Uri) -> Unit,
    onAboutClick: () -> Unit,
    onCheckUpdateClick: () -> Unit,
    onSaveAnalysisArchivePath: (String) -> Unit,
    onRefreshAnalysisStoragePermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    var apiKeyInput by remember { mutableStateOf("") }
    var urlInput by rememberSaveable(state.serviceUrl) { mutableStateOf(state.serviceUrl) }
    var promptHintInput by rememberSaveable(state.promptHint) { mutableStateOf(state.promptHint) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showAnalysisPathDialog by remember { mutableStateOf(false) }
    var analysisPathInput by rememberSaveable(state.analysisArchivePath) {
        mutableStateOf(state.analysisArchivePath)
    }
    val context = LocalContext.current

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) onImportQuestionBank(uri)
    }
    val exportUserDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) onExportUserData(uri)
    }
    val importUserDataPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) pendingImportUri = uri
    }
    val storageAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        onRefreshAnalysisStoragePermission()
    }
    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onRefreshAnalysisStoragePermission()
    }
    val requestStorageAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                storageAccessLauncher.launch(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        "package:${context.packageName}".toUri(),
                    )
                )
            } catch (e: ActivityNotFoundException) {
                try {
                    storageAccessLauncher.launch(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                    )
                } catch (ignored: ActivityNotFoundException) {
                    // 无对应系统设置页时保留当前授权状态，用户可手动到系统设置授权。
                }
            }
        } else {
            legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    SystemBarsEffect(
        useDarkStatusBarIcons = !colors.isDark,
        useDarkNavigationBarIcons = !colors.isDark,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(QuizDimens.TopBarHeight)
                .padding(horizontal = QuizDimens.Space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(QuizDimens.TouchTarget),
            ) {
                Icon(
                    imageVector = QuizIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = stringResource(R.string.settings_screen_title),
                style = QuizTextStyles.resultTitle,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(thickness = QuizDimens.DividerThickness, color = colors.divider)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = QuizDimens.ScreenPadding)
                .padding(top = QuizDimens.Space20, bottom = QuizDimens.Space24),
        ) {
            SettingsSectionTitle(stringResource(R.string.settings_bank_section))
            SettingsSurface {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_bank_current),
                            style = QuizTextStyles.caption,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(QuizDimens.Space4))
                        Text(
                            text = stringResource(
                                if (state.importedBank) R.string.settings_bank_imported
                                else R.string.settings_bank_builtin
                            ),
                            style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                Text(
                    text = stringResource(
                        R.string.settings_bank_summary,
                        state.subjectCount,
                        state.totalQuestions,
                    ),
                    style = QuizTextStyles.body,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                OutlinedPillButton(
                    text = stringResource(R.string.settings_import_bank),
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    height = QuizDimens.ButtonHeight,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                Text(
                    text = stringResource(R.string.settings_import_hint),
                    style = QuizTextStyles.caption,
                    color = colors.textTertiary,
                )
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            SettingsSectionTitle(stringResource(R.string.settings_ai_section))
            SettingsSurface {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text(stringResource(R.string.settings_api_key_label)) },
                    placeholder = {
                        Text(
                            stringResource(
                                if (state.hasApiKey) R.string.settings_api_key_configured
                                else R.string.settings_api_key_not_configured
                            )
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text(stringResource(R.string.settings_service_url_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                OutlinedTextField(
                    value = promptHintInput,
                    onValueChange = { promptHintInput = it },
                    label = { Text(stringResource(R.string.settings_prompt_hint_label)) },
                    placeholder = { Text(stringResource(R.string.settings_prompt_hint_placeholder)) },
                    supportingText = { Text(stringResource(R.string.settings_prompt_hint_help)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                Text(
                    text = stringResource(R.string.settings_current_model, state.model),
                    style = QuizTextStyles.body,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space12),
                ) {
                    GradientPillButton(
                        text = stringResource(R.string.settings_save_ai),
                        onClick = { onSaveAiSettings(apiKeyInput, urlInput, promptHintInput) },
                        modifier = Modifier.weight(1f),
                        height = QuizDimens.ButtonHeight,
                    )
                    OutlinedPillButton(
                        text = stringResource(R.string.settings_fetch_models),
                        onClick = { onFetchModels(apiKeyInput, urlInput, promptHintInput) },
                        modifier = Modifier.weight(1f),
                        height = QuizDimens.ButtonHeight,
                    )
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space20))
                Text(
                    text = stringResource(R.string.settings_models_title),
                    style = QuizTextStyles.sectionLabel,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space4))
                if (state.availableModels.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_models_hint),
                        style = QuizTextStyles.caption,
                        color = colors.textTertiary,
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = colors.surface,
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            state.availableModels.forEach { model ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.RadioButton) { onSelectModel(model) }
                                        .padding(horizontal = QuizDimens.Space8, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.model == model,
                                        onClick = null,
                                    )
                                    Text(
                                        text = model,
                                        style = QuizTextStyles.body,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            SettingsSectionTitle(stringResource(R.string.settings_analysis_section))
            SettingsSurface {
                Text(
                    text = stringResource(R.string.settings_analysis_path_label),
                    style = QuizTextStyles.caption,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space4))
                Text(
                    text = state.analysisArchivePath,
                    style = QuizTextStyles.body,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                Text(
                    text = stringResource(R.string.settings_analysis_path_hint),
                    style = QuizTextStyles.caption,
                    color = colors.textTertiary,
                )
                if (!state.hasAnalysisStoragePermission) {
                    Spacer(modifier = Modifier.height(QuizDimens.Space8))
                    Text(
                        text = stringResource(R.string.settings_analysis_grant_hint),
                        style = QuizTextStyles.caption,
                        color = colors.wrong,
                    )
                    Spacer(modifier = Modifier.height(QuizDimens.Space8))
                    OutlinedPillButton(
                        text = stringResource(R.string.settings_analysis_grant),
                        onClick = requestStorageAccess,
                        modifier = Modifier.fillMaxWidth(),
                        height = QuizDimens.ButtonHeight,
                    )
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                OutlinedPillButton(
                    text = stringResource(R.string.settings_analysis_change_path),
                    onClick = { showAnalysisPathDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    height = QuizDimens.ButtonHeight,
                )
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            SettingsSectionTitle(stringResource(R.string.settings_data_section))
            SettingsSurface {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(QuizDimens.Space12),
                ) {
                    OutlinedPillButton(
                        text = stringResource(R.string.settings_export_user_data),
                        onClick = {
                            exportUserDataLauncher.launch(
                                "quiz-user-data-" +
                                    SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) +
                                    ".json"
                            )
                        },
                        modifier = Modifier.weight(1f),
                        height = QuizDimens.ButtonHeight,
                    )
                    OutlinedPillButton(
                        text = stringResource(R.string.settings_import_user_data),
                        onClick = {
                            importUserDataPicker.launch(
                                arrayOf("application/json", "text/plain", "*/*")
                            )
                        },
                        modifier = Modifier.weight(1f),
                        height = QuizDimens.ButtonHeight,
                    )
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                Text(
                    text = stringResource(R.string.settings_user_data_hint),
                    style = QuizTextStyles.caption,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                HorizontalDivider(
                    thickness = QuizDimens.DividerThickness,
                    color = colors.divider,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                ClearAllButton(onClick = { showClearConfirm = true })
                Spacer(modifier = Modifier.height(QuizDimens.Space8))
                Text(
                    text = stringResource(R.string.settings_clear_hint),
                    style = QuizTextStyles.caption,
                    color = colors.textTertiary,
                )
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space20))
            SettingsSectionTitle(stringResource(R.string.settings_about_section))
            SettingsSurface {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onAboutClick)
                        .padding(vertical = QuizDimens.Space4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher),
                        contentDescription = null,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(9.dp)),
                    )
                    Spacer(modifier = Modifier.width(QuizDimens.Space12))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_about_row_title),
                            style = QuizTextStyles.body,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_about_row_desc),
                            style = QuizTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                    Icon(
                        imageVector = QuizIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                HorizontalDivider(
                    thickness = QuizDimens.DividerThickness,
                    color = colors.divider,
                )
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onCheckUpdateClick)
                        .padding(vertical = QuizDimens.Space4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_check_update_title),
                            style = QuizTextStyles.body,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_check_update_desc),
                            style = QuizTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                    Icon(
                        imageVector = QuizIcons.Sync,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.settings_clear_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllData()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.settings_clear_confirm_ok),
                        color = colors.wrong,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(stringResource(R.string.settings_import_user_confirm_title)) },
            text = { Text(stringResource(R.string.settings_import_user_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImportUri = null
                        onImportUserData(uri)
                    },
                ) {
                    Text(stringResource(R.string.settings_import_user_confirm_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }

    if (showAnalysisPathDialog) {
        AlertDialog(
            onDismissRequest = { showAnalysisPathDialog = false },
            title = { Text(stringResource(R.string.settings_analysis_path_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_analysis_path_dialog_hint))
                    Spacer(modifier = Modifier.height(QuizDimens.Space12))
                    OutlinedTextField(
                        value = analysisPathInput,
                        onValueChange = { analysisPathInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = { analysisPathInput = AnalysisArchiveSettings.DEFAULT_PATH },
                    ) {
                        Text(stringResource(R.string.settings_analysis_path_restore_default))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAnalysisPathDialog = false
                        onSaveAnalysisArchivePath(analysisPathInput)
                    },
                ) {
                    Text(stringResource(R.string.settings_analysis_path_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAnalysisPathDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
        color = QuizTheme.colors.textPrimary,
        modifier = Modifier.padding(bottom = QuizDimens.Space10),
    )
}

@Composable
private fun SettingsSurface(content: @Composable () -> Unit) {
    val colors = QuizTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceMuted,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(QuizDimens.Space16),
        ) {
            content()
        }
    }
}

@Composable
private fun ClearAllButton(onClick: () -> Unit) {
    val colors = QuizTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(QuizDimens.ButtonHeight)
            .clip(RoundedCornerShape(50))
            .background(colors.wrongContainer)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.settings_clear_all),
            style = QuizTextStyles.button,
            color = colors.onWrongContainer,
        )
    }
}
