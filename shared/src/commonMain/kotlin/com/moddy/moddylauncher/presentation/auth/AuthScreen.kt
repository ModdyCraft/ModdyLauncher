package com.moddy.moddylauncher.presentation.auth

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.presentation.components.L4DBackground
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.epic.LocalWindowFrameController
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    AuthScreenContent(
        uiState = uiState,
        onSelectMode = viewModel::selectMode,
        onUsernameChange = viewModel::onUsernameChange,
        onSubmitOffline = { viewModel.submitOffline(onAuthenticated) },
        onStartMicrosoft = { viewModel.startMicrosoftLogin(onAuthenticated) },
        onCopyCode = viewModel::copyDeviceCode,
        onOpenMicrosoftLink = { url -> openUrlInSystemBrowser(url) },
        onCancelMicrosoft = viewModel::cancelMicrosoftLogin,
    )
}

@Composable
fun AuthScreenContent(
    uiState: AuthUiState,
    onSelectMode: (AuthMode) -> Unit,
    onUsernameChange: (String) -> Unit,
    onSubmitOffline: () -> Unit,
    onStartMicrosoft: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenMicrosoftLink: (String) -> Unit,
    onCancelMicrosoft: () -> Unit,
) {
    val tabShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(14f).dp)
    val chrome = LocalWindowFrameController.current

    L4DBackground(showMascotSilhouette = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (chrome.isCustomChrome) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .align(Alignment.TopCenter)
                        .background(L4DColors.PanelBg.copy(alpha = 0.78f))
                        .padding(horizontal = 12.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        chrome.draggableArea {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                            ) {
                                Text(
                                    text = tr("app.brand"),
                                    color = L4DColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.6.sp,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val modeIcon = when (chrome.displayMode) {
                            com.moddy.moddylauncher.presentation.components.epic.WindowDisplayMode.WINDOWED -> L4DIcons.Maximize
                            com.moddy.moddylauncher.presentation.components.epic.WindowDisplayMode.MAXIMIZED -> L4DIcons.RestoreWindow
                        }
                        listOf(
                            L4DIcons.Minimize to chrome.onMinimize,
                            modeIcon to chrome.onCycleDisplayMode,
                            L4DIcons.Close to chrome.onClose,
                        ).forEachIndexed { idx, (icon, action) ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(onClick = action)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (idx == 2) L4DColors.Danger else L4DColors.TextSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
            val hPad = if (windowLayout.isCompact) 20.dp else 56.dp
            val vPad = if (windowLayout.isCompact) 24.dp else 40.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (windowLayout.isCompact) {
                            Modifier.padding(top = 24.dp, bottom = 16.dp)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = hPad, vertical = vPad),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                        contentDescription = null,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(3.dp)),
                    )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = tr("app.brand"),
                        color = L4DColors.TextPrimary,
                        fontSize = if (windowLayout.isCompact) 26.sp else 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = if (windowLayout.isCompact) 3.sp else 5.sp,
                    )
                    Text(
                        text = tr("app.brand_sub"),
                        color = L4DColors.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = if (windowLayout.isCompact) 3.5.sp else 5.5.sp,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            L4DPanel(
                title = tr("auth.title"),
                subtitle = tr("auth.subtitle"),
                modifier = if (windowLayout.isCompact) Modifier.fillMaxWidth() else Modifier.width(460.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AuthMode.entries.forEach { mode ->
                        val active = mode == uiState.mode
                        val label = if (mode == AuthMode.MICROSOFT) tr("auth.tab_official") else tr("auth.tab_offline")
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(tabShape)
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) L4DColors.Accent else L4DColors.Border,
                                    shape = tabShape,
                                )
                                .clickable { onSelectMode(mode) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = label.uppercase(),
                                color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                letterSpacing = 1.1.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                when (uiState.mode) {
                    AuthMode.MICROSOFT -> MicrosoftAuthSection(
                        step = uiState.msStep,
                        codeCopied = uiState.codeCopied,
                        onStart = onStartMicrosoft,
                        onCopyCode = onCopyCode,
                        onOpenLink = onOpenMicrosoftLink,
                        onCancel = onCancelMicrosoft,
                    )

                    AuthMode.OFFLINE -> {
                        if (!uiState.offlineUnlocked) {
                            val lockShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(lockShape)
                                    .background(L4DColors.SurfaceElevated)
                                    .border(1.dp, L4DColors.BorderStrong, lockShape)
                                    .padding(16.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = L4DIcons.Shield,
                                        contentDescription = null,
                                        tint = L4DColors.AccentBright,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = tr("auth.offline_locked_title"),
                                        color = L4DColors.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = tr("auth.offline_locked_desc"),
                                    color = L4DColors.TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                )
                                L4DButton(
                                    text = tr("auth.go_to_official"),
                                    icon = L4DIcons.Account,
                                    variant = L4DButtonVariant.Primary,
                                    onClick = { onSelectMode(AuthMode.MICROSOFT) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            L4DTextField(
                                value = uiState.username,
                                onValueChange = onUsernameChange,
                                label = tr("auth.offline_label"),
                                placeholder = tr("auth.offline_placeholder"),
                                errorText = uiState.error,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { onSubmitOffline() }),
                            )

                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = tr("auth.offline_hint"),
                                color = L4DColors.TextDim,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            )

                            Spacer(Modifier.height(18.dp))

                            L4DButton(
                                text = tr("auth.offline_enter"),
                                icon = L4DIcons.Play,
                                enabled = !uiState.loading,
                                onClick = onSubmitOffline,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun MicrosoftAuthSection(
    step: MicrosoftAuthStep,
    codeCopied: Boolean,
    onStart: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    when (step) {
        MicrosoftAuthStep.Idle, is MicrosoftAuthStep.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DBadge(text = "MICROSOFT OAUTH2", accentColor = L4DColors.StatusReady)
                    L4DBadge(text = tr("common.official"), accentColor = L4DColors.Info)
                }
                Text(
                    text = tr("auth.ms_intro"),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                L4DButton(
                    text = tr("auth.ms_button"),
                    icon = L4DIcons.Account,
                    variant = L4DButtonVariant.Primary,
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MicrosoftAuthStep.RequestingCode,
        MicrosoftAuthStep.AuthenticatingXbox,
        MicrosoftAuthStep.FetchingMinecraftProfile -> {
            val statusText = when (step) {
                MicrosoftAuthStep.RequestingCode -> tr("auth.ms_requesting")
                MicrosoftAuthStep.AuthenticatingXbox,
                MicrosoftAuthStep.FetchingMinecraftProfile -> tr("auth.ms_exchanging")
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = statusText,
                    color = L4DColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(
                    color = L4DColors.Accent,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    L4DButton(text = tr("common.cancel"), variant = L4DButtonVariant.Ghost, onClick = onCancel)
                }
            }
        }

        is MicrosoftAuthStep.WaitingForUser -> {
            val codeInfo = step.codeInfo
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Accent.copy(alpha = 0.65f), cardShape)
                    .padding(14.dp),
            ) {
                Text(
                    text = tr("auth.ms_step1").uppercase(),
                    color = L4DColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.BorderStrong, cardShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = codeInfo.userCode,
                        color = L4DColors.AccentBright,
                        fontSize = 22.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp,
                    )
                    L4DButton(
                        text = if (codeCopied) tr("common.copied") else tr("common.copy"),
                        icon = if (codeCopied) L4DIcons.Check else L4DIcons.Copy,
                        variant = L4DButtonVariant.Secondary,
                        onClick = { onCopyCode(codeInfo.userCode) },
                    )
                }

                Text(
                    text = tr("auth.ms_step2", codeInfo.verificationUri),
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )

                LinearProgressIndicator(
                    color = L4DColors.Accent,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("auth.ms_open_browser"),
                        icon = L4DIcons.Play,
                        variant = L4DButtonVariant.Primary,
                        onClick = { onOpenLink(codeInfo.verificationUri) },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("common.cancel"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = onCancel,
                    )
                }
            }
        }

        is MicrosoftAuthStep.Error -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(L4DColors.Danger.copy(alpha = 0.14f))
                        .border(1.dp, L4DColors.Danger.copy(alpha = 0.6f), cardShape)
                        .padding(12.dp),
                ) {
                    Text(
                        text = step.message,
                        color = L4DColors.DangerBright,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                L4DButton(
                    text = tr("auth.ms_button"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Primary,
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
