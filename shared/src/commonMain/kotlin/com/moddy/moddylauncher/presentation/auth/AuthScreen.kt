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
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.L4DColors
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
    L4DBackground(showMascotSilhouette = true) {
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
                        .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = "MODDY",
                        color = L4DColors.TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 5.sp,
                    )
                    Text(
                        text = "LAUNCHER",
                        color = L4DColors.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 5.5.sp,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            L4DPanel(
                title = "Iniciar sesion",
                subtitle = "Cuenta oficial de Microsoft / Minecraft o modo sin conexion.",
                modifier = Modifier.width(460.dp),
            ) {
                // Mode Switcher: Cuenta Oficial | Sin Conexion
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AuthMode.entries.forEach { mode ->
                        val active = mode == uiState.mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) L4DColors.Accent else L4DColors.Border,
                                    shape = RoundedCornerShape(3.dp),
                                )
                                .clickable { onSelectMode(mode) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = mode.title.uppercase(),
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
                        L4DTextField(
                            value = uiState.username,
                            onValueChange = onUsernameChange,
                            label = "Nombre de jugador",
                            placeholder = "Ej. Steve_01",
                            errorText = uiState.error,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onSubmitOffline() }),
                        )

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Ideal para mundos en solitario o servidores LAN/no-premium. Podras agregar cuentas oficiales despues en Perfil.",
                            color = L4DColors.TextDim,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )

                        Spacer(Modifier.height(18.dp))

                        L4DButton(
                            text = "Entrar sin conexion",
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

@Composable
fun MicrosoftAuthSection(
    step: MicrosoftAuthStep,
    codeCopied: Boolean,
    onStart: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onCancel: () -> Unit,
) {
    when (step) {
        MicrosoftAuthStep.Idle, is MicrosoftAuthStep.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DBadge(text = "MICROSOFT OAUTH2", accentColor = L4DColors.StatusReady)
                    L4DBadge(text = "SERVIDORES OFICIALES", accentColor = L4DColors.Info)
                }
                Text(
                    text = "Conecta tu cuenta oficial de Minecraft Java Edition para acceder a servidores premium, skins oficiales y Realms con renovacion automatica de sesion.",
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                L4DButton(
                    text = "Iniciar sesion con Microsoft",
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
                MicrosoftAuthStep.RequestingCode -> "Generando codigo seguro con Microsoft..."
                MicrosoftAuthStep.AuthenticatingXbox -> "Autenticando con Xbox Live y XSTS..."
                MicrosoftAuthStep.FetchingMinecraftProfile -> "Verificando licencia y perfil de Minecraft Java..."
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
                    L4DButton(text = "Cancelar", variant = L4DButtonVariant.Ghost, onClick = onCancel)
                }
            }
        }

        is MicrosoftAuthStep.WaitingForUser -> {
            val codeInfo = step.codeInfo
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Accent.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                    .padding(14.dp),
            ) {
                Text(
                    text = "1. COPIA ESTE CODIGO E INGRESALO EN MICROSOFT",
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
                        .clip(RoundedCornerShape(3.dp))
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(3.dp))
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
                        text = if (codeCopied) "Copiado" else "Copiar",
                        icon = if (codeCopied) L4DIcons.Check else L4DIcons.Copy,
                        variant = L4DButtonVariant.Secondary,
                        onClick = { onCopyCode(codeInfo.userCode) },
                    )
                }

                Text(
                    text = "2. Abre ${codeInfo.verificationUri} en tu navegador y autoriza ModdyLauncher. Esperando confirmacion...",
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
                        text = "Abrir navegador",
                        icon = L4DIcons.Play,
                        variant = L4DButtonVariant.Primary,
                        onClick = { onOpenLink(codeInfo.verificationUri) },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = "Cancelar",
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
                        .clip(RoundedCornerShape(3.dp))
                        .background(L4DColors.Danger.copy(alpha = 0.14f))
                        .border(1.dp, L4DColors.Danger.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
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
                    text = "Reintentar con Microsoft",
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Primary,
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
