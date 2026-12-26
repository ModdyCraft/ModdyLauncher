package com.moddy.moddylauncher.presentation.splash

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.presentation.components.L4DBackground
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.navigation.Route
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.tr
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SplashScreen(
    onNavigate: (Route) -> Unit,
    viewModel: SplashViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.destination) {
        uiState.destination?.let(onNavigate)
    }

    SplashScreenContent(
        uiState = uiState,
        onInstallUpdate = viewModel::installUpdateNow,
        onSkipUpdate = viewModel::skipUpdate,
    )
}

@Composable
fun SplashScreenContent(
    uiState: SplashUiState,
    onInstallUpdate: () -> Unit = {},
    onSkipUpdate: () -> Unit = {},
) {
    val animatedProgress by animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = tween(durationMillis = 280),
        label = "splash_progress",
    )

    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    L4DBackground(showMascotSilhouette = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (windowLayout.isCompact) 24.dp else 56.dp,
                    vertical = if (windowLayout.isCompact) 36.dp else 48.dp,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "v${AppConfig.APP_VERSION}".uppercase(),
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp,
            )

            Column(
                modifier = if (windowLayout.isCompact) Modifier.fillMaxWidth() else Modifier.width(500.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = tr("app.brand"),
                            color = L4DColors.TextPrimary,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 5.sp,
                        )
                        Text(
                            text = tr("app.brand_sub"),
                            color = L4DColors.Accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 6.sp,
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Discord-style Update Card when a newer GitHub Release is detected
                uiState.availableUpdate?.let { update ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(L4DColors.PanelBg.copy(alpha = 0.90f))
                            .border(1.dp, L4DColors.Accent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                            .padding(16.dp),
                    ) {
                        Text(
                            text = tr("updates.banner_available", update.latestVersion).uppercase(),
                            color = L4DColors.AccentBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = update.releaseNotes.take(200),
                            color = L4DColors.TextMenuIdle,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                        if (!uiState.updateError.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = uiState.updateError,
                                color = L4DColors.DangerBright,
                                fontSize = 11.sp,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            L4DButton(
                                text = if (uiState.isDownloadingUpdate) tr("common.downloading") else tr("updates.install_now"),
                                icon = L4DIcons.Download,
                                variant = L4DButtonVariant.Primary,
                                enabled = !uiState.isDownloadingUpdate,
                                onClick = onInstallUpdate,
                            )
                            L4DButton(
                                text = tr("common.cancel"),
                                variant = L4DButtonVariant.Secondary,
                                enabled = !uiState.isDownloadingUpdate,
                                onClick = onSkipUpdate,
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                }

                // Sharp L4D chapter / updater progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(L4DColors.SurfaceElevated),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .background(L4DColors.Accent),
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = uiState.status.uppercase(),
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.3.sp,
                    )
                    if (uiState.detail.isNotBlank()) {
                        Text(
                            text = uiState.detail,
                            color = L4DColors.TextDim,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}
