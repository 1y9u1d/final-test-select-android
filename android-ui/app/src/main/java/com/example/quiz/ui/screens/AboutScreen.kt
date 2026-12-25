package com.example.quiz.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.quiz.BuildConfig
import com.example.quiz.R
import com.example.quiz.ui.components.QuizIcons
import com.example.quiz.ui.theme.QuizDimens
import com.example.quiz.ui.theme.QuizTextStyles
import com.example.quiz.ui.theme.QuizTheme
import com.example.quiz.ui.theme.SystemBarsEffect

/**
 * 关于页：应用图标、版本号、简介、可点击的官方网站链接与赞赏码占位框。
 */
@Composable
fun AboutScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = QuizTheme.colors
    val uriHandler = LocalUriHandler.current
    val website = stringResource(R.string.about_website_placeholder)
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
                text = stringResource(R.string.about_title),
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
                .padding(top = QuizDimens.Space24, bottom = QuizDimens.Space24),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(QuizDimens.Space8))
            Image(
                painter = painterResource(R.drawable.ic_launcher),
                contentDescription = stringResource(R.string.about_app_icon_desc),
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space12))
            Text(
                text = stringResource(R.string.about_app_name),
                style = QuizTextStyles.homeTitle,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space4))
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = QuizTextStyles.body,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(QuizDimens.Space8))
            Text(
                text = stringResource(R.string.about_app_description),
                style = QuizTextStyles.caption,
                color = colors.textTertiary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(QuizDimens.Space24))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceMuted,
            ) {
                Column(modifier = Modifier.padding(QuizDimens.Space16)) {
                    Text(
                        text = stringResource(R.string.about_website_label),
                        style = QuizTextStyles.sectionLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(QuizDimens.Space8))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, colors.divider, RoundedCornerShape(8.dp))
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                runCatching { uriHandler.openUri(website) }
                            }
                            .padding(horizontal = QuizDimens.Space12, vertical = QuizDimens.Space10),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = website,
                            style = QuizTextStyles.body,
                            color = colors.primary,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = QuizIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(QuizDimens.Space16))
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
                    verticalArrangement = Arrangement.spacedBy(QuizDimens.Space8),
                ) {
                    Text(
                        text = stringResource(R.string.about_donation_title),
                        style = QuizTextStyles.sectionLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                    )
                    Box(
                        modifier = Modifier
                            .size(176.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.divider, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.about_donation_placeholder),
                            style = QuizTextStyles.body,
                            color = colors.textTertiary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.about_donation_help),
                        style = QuizTextStyles.caption,
                        color = colors.textTertiary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
