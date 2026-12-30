package com.moddy.moddylauncher.presentation.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.runtime.remember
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
import com.moddy.moddylauncher.presentation.components.ModdyBackground
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyPanel
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.shell.LocalWindowFrameController
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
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
    val tabShape = RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.coerceAtMost(14f).dp)
    val chrome = LocalWindowFrameController.current

    ModdyBackground(showMascotSilhouette = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (chrome.isCustomChrome) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .align(Alignment.TopCenter)
                        .background(ModdyColors.PanelBg.copy(alpha = 0.78f))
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
                                    color = ModdyColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.6.sp,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val modeIcon = when (chrome.displayMode) {
                            com.moddy.moddylauncher.presentation.shell.WindowDisplayMode.WINDOWED -> ModdyIcons.Maximize
                            com.moddy.moddylauncher.presentation.shell.WindowDisplayMode.MAXIMIZED -> ModdyIcons.RestoreWindow
                        }
                        listOf(
                            ModdyIcons.Minimize to chrome.onMinimize,
                            modeIcon to chrome.onCycleDisplayMode,
                            ModdyIcons.Close to chrome.onClose,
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
                                    tint = if (idx == 2) ModdyColors.Danger else ModdyColors.TextSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 56.dp, vertical = 40.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                        contentDescription = null,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(1.dp, ModdyColors.BorderStrong, RoundedCornerShape(3.dp)),
                    )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = tr("app.brand"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 5.sp,
                    )
                    Text(
                        text = tr("app.brand_sub"),
                        color = ModdyColors.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 5.5.sp,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            ModdyPanel(
                title = tr("auth.title"),
                subtitle = tr("auth.subtitle"),
                modifier = Modifier.width(460.dp),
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
                                .background(if (active) ModdyColors.Accent.copy(alpha = 0.22f) else ModdyColors.InputBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) ModdyColors.Accent else ModdyColors.Border,
                                    shape = tabShape,
                                )
                                .clickable { onSelectMode(mode) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = label.uppercase(),
                                color = if (active) ModdyColors.AccentBright else ModdyColors.TextMenuIdle,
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
                            val lockShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(lockShape)
                                    .background(ModdyColors.SurfaceElevated)
                                    .border(1.dp, ModdyColors.BorderStrong, lockShape)
                                    .padding(16.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = ModdyIcons.Shield,
                                        contentDescription = null,
                                        tint = ModdyColors.AccentBright,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = tr("auth.offline_locked_title"),
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = tr("auth.offline_locked_desc"),
                                    color = ModdyColors.TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                )
                                ModdyButton(
                                    text = tr("auth.go_to_official"),
                                    icon = ModdyIcons.Account,
                                    variant = ModdyButtonVariant.Primary,
                                    onClick = { onSelectMode(AuthMode.MICROSOFT) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            ModdyTextField(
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
                                color = ModdyColors.TextDim,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            )

                            Spacer(Modifier.height(18.dp))

                            ModdyButton(
                                text = tr("auth.offline_enter"),
                                icon = ModdyIcons.Play,
                                enabled = !uiState.loading,
                                onClick = onSubmitOffline,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Unobtrusive Discord community footer link aligned with the login card
            val discordShape = RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.coerceIn(6f, 12f).dp)
            val discordInteraction = remember { MutableInteractionSource() }
            val discordHovered by discordInteraction.collectIsHoveredAsState()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .width(460.dp)
                    .clip(discordShape)
                    .background(
                        if (discordHovered) ModdyColors.SurfaceHover else ModdyColors.PanelBg.copy(alpha = 0.72f),
                    )
                    .border(
                        width = 1.dp,
                        color = if (discordHovered) ModdyColors.Accent.copy(alpha = 0.65f) else ModdyColors.Border,
                        shape = discordShape,
                    )
                    .hoverable(interactionSource = discordInteraction)
                    .clickable(
                        interactionSource = discordInteraction,
                        indication = null,
                        onClick = { onOpenMicrosoftLink("https://discord.gg/fdZdz5Yfc") },
                    )
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Explore,
                    contentDescription = null,
                    tint = ModdyColors.Accent,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tr("auth.join_discord"),
                    color = if (discordHovered) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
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
    val cardShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
    when (step) {
        MicrosoftAuthStep.Idle, is MicrosoftAuthStep.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModdyBadge(text = "MICROSOFT OAUTH2", accentColor = ModdyColors.StatusReady)
                    ModdyBadge(text = tr("common.official"), accentColor = ModdyColors.Info)
                }
                Text(
                    text = tr("auth.ms_intro"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                ModdyButton(
                    text = tr("auth.ms_button"),
                    icon = ModdyIcons.Account,
                    variant = ModdyButtonVariant.Primary,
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
                    color = ModdyColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(
                    color = ModdyColors.Accent,
                    trackColor = ModdyColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    ModdyButton(text = tr("common.cancel"), variant = ModdyButtonVariant.Ghost, onClick = onCancel)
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
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Accent.copy(alpha = 0.65f), cardShape)
                    .padding(14.dp),
            ) {
                Text(
                    text = tr("auth.ms_step1").uppercase(),
                    color = ModdyColors.TextSecondary,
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
                        .background(ModdyColors.PanelBg)
                        .border(1.dp, ModdyColors.BorderStrong, cardShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = codeInfo.userCode,
                        color = ModdyColors.AccentBright,
                        fontSize = 22.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp,
                    )
                    ModdyButton(
                        text = if (codeCopied) tr("common.copied") else tr("common.copy"),
                        icon = if (codeCopied) ModdyIcons.Check else ModdyIcons.Copy,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = { onCopyCode(codeInfo.userCode) },
                    )
                }

                Text(
                    text = tr("auth.ms_step2", codeInfo.verificationUri),
                    color = ModdyColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )

                LinearProgressIndicator(
                    color = ModdyColors.Accent,
                    trackColor = ModdyColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyButton(
                        text = tr("auth.ms_open_browser"),
                        icon = ModdyIcons.Play,
                        variant = ModdyButtonVariant.Primary,
                        onClick = { onOpenLink(codeInfo.verificationUri) },
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = tr("common.cancel"),
                        variant = ModdyButtonVariant.Secondary,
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
                        .background(ModdyColors.Danger.copy(alpha = 0.14f))
                        .border(1.dp, ModdyColors.Danger.copy(alpha = 0.6f), cardShape)
                        .padding(12.dp),
                ) {
                    Text(
                        text = step.message,
                        color = ModdyColors.DangerBright,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                ModdyButton(
                    text = tr("auth.ms_button"),
                    icon = ModdyIcons.Refresh,
                    variant = ModdyButtonVariant.Primary,
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
