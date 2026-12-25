package com.example.quiz.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.quiz.R
import com.example.quiz.presentation.UpdatePhase
import com.example.quiz.presentation.UpdateUiState
import com.example.quiz.ui.components.GradientPillButton
import com.example.quiz.ui.components.OutlinedPillButton
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect

/** 检查更新页：查询 GitHub Releases；有新版时后台下载 APK 并自动调起系统安装器。 */
@Composable
fun UpdateScreen(
    state: UpdateUiState,
    onBackClick: () -> Unit,
    onCheckAgain: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val uriHandler = LocalUriHandler.current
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
                text = stringResource(R.string.update_title),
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
                .padding(vertical = QuizDimens.Space24),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher),
                contentDescription = null,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space12))
            Text(
                text = stringResource(R.string.update_title),
                style = QuizTextStyles.homeTitle,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.update_current_version, state.currentVersion),
                style = QuizTextStyles.body,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space24))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceMuted,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(QuizDimens.Space16),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (state.phase) {
                        UpdatePhase.IDLE, UpdatePhase.CHECKING -> {
                            CircularProgressIndicator(
                                color = colors.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space12))
                            Text(
                                text = stringResource(R.string.update_checking),
                                style = QuizTextStyles.body,
                                color = colors.textSecondary,
                            )
                        }

                        UpdatePhase.UP_TO_DATE -> {
                            Text(
                                text = stringResource(R.string.update_up_to_date_title),
                                style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space8))
                            Text(
                                text = stringResource(
                                    R.string.update_up_to_date_desc,
                                    state.currentVersion,
                                ),
                                style = QuizTextStyles.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        UpdatePhase.NO_RELEASE -> {
                            Text(
                                text = stringResource(R.string.update_no_release_title),
                                style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space8))
                            Text(
                                text = stringResource(R.string.update_no_release_desc),
                                style = QuizTextStyles.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        UpdatePhase.DOWNLOADING -> {
                            Text(
                                text = stringResource(
                                    R.string.update_available_title,
                                    state.latestVersion ?: "",
                                ),
                                style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space8))
                            val progress = state.downloadProgress
                            Text(
                                text = if (progress == null) {
                                    stringResource(R.string.update_downloading)
                                } else {
                                    stringResource(R.string.update_download_progress, progress)
                                },
                                style = QuizTextStyles.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        UpdatePhase.READY_TO_INSTALL -> {
                            Text(
                                text = stringResource(
                                    R.string.update_ready_title,
                                    state.latestVersion ?: "",
                                ),
                                style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space8))
                            Text(
                                text = state.installMessage
                                    ?: stringResource(R.string.update_ready_desc),
                                style = QuizTextStyles.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space16))
                            GradientPillButton(
                                text = stringResource(R.string.update_install_button),
                                onClick = onInstallUpdate,
                                modifier = Modifier.fillMaxWidth(),
                                fillWidth = true,
                            )
                        }

                        UpdatePhase.ERROR -> {
                            Text(
                                text = stringResource(R.string.update_error_title),
                                style = QuizTextStyles.resultTitle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.wrong,
                            )
                            Spacer(modifier = Modifier.height(QuizDimens.Space8))
                            Text(
                                text = state.error ?: "",
                                style = QuizTextStyles.body,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            if (state.releaseNotes?.isNotBlank() == true &&
                (state.phase == UpdatePhase.DOWNLOADING ||
                    state.phase == UpdatePhase.READY_TO_INSTALL ||
                    state.phase == UpdatePhase.UP_TO_DATE)
            ) {
                Spacer(modifier = Modifier.height(QuizDimens.Space16))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                ) {
                    Column(modifier = Modifier.padding(QuizDimens.Space16)) {
                        Text(
                            text = stringResource(R.string.update_release_notes),
                            style = QuizTextStyles.sectionLabel.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(QuizDimens.Space8))
                        Text(
                            text = state.releaseNotes,
                            style = QuizTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            if (state.phase == UpdatePhase.READY_TO_INSTALL) {
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                Text(
                    text = stringResource(R.string.update_download_hint),
                    style = QuizTextStyles.caption,
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center,
                )
            }

            if (!state.releaseUrl.isNullOrBlank() &&
                state.phase != UpdatePhase.CHECKING &&
                state.phase != UpdatePhase.IDLE
            ) {
                TextButton(
                    onClick = {
                        runCatching { uriHandler.openUri(state.releaseUrl!!) }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.update_view_release),
                        color = colors.primary,
                    )
                }
            }

            if (state.phase != UpdatePhase.CHECKING &&
                state.phase != UpdatePhase.IDLE &&
                state.phase != UpdatePhase.DOWNLOADING
            ) {
                Spacer(modifier = Modifier.height(QuizDimens.Space12))
                OutlinedPillButton(
                    text = stringResource(R.string.update_check_again),
                    onClick = onCheckAgain,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.phase != UpdatePhase.READY_TO_INSTALL || state.error != null,
                    height = QuizDimens.ButtonHeight,
                )
            }
        }
    }
}
