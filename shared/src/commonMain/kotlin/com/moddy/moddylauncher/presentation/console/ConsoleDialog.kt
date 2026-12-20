package com.moddy.moddylauncher.presentation.console

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.ModdyL4DTheme
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ConsoleDialog(
    instanceId: Int,
    onCloseRequest: () -> Unit,
    viewModel: ConsoleViewModel = koinViewModel(),
) {
    val observeSettings: ObserveSettingsUseCase = koinInject()
    val settings by observeSettings().collectAsState()

    DisposableEffect(Unit) {
        onDispose { viewModel.stopGame() }
    }

    LaunchedEffect(instanceId) {
        viewModel.launchGame(instanceId)
    }

    val uiState by viewModel.uiState.collectAsState()

    DialogWindow(
        onCloseRequest = {
            viewModel.stopGame()
            onCloseRequest()
        },
        title = "ModdyLauncher — Consola",
        state = rememberDialogState(
            size = DpSize(width = 920.dp, height = 560.dp),
        ),
    ) {
        ModdyL4DTheme(appTheme = settings.theme) {
            ConsoleContent(
                uiState = uiState,
                onStop = viewModel::stopGame,
                onClose = {
                    viewModel.stopGame()
                    onCloseRequest()
                },
            )
        }
    }
}

@Composable
fun ConsoleContent(
    uiState: ConsoleUiState,
    onStop: () -> Unit,
    onClose: () -> Unit,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.lines.size) {
        if (uiState.lines.isNotEmpty()) {
            listState.scrollToItem(uiState.lines.lastIndex)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = L4DColors.Background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Source Engine Developer Console Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(L4DColors.PanelBg)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = L4DIcons.Terminal,
                        contentDescription = null,
                        tint = L4DColors.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = uiState.instanceName.ifBlank { "CONSOLA DE DESARROLLO" }.uppercase(),
                            color = L4DColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (uiState.isRunning) L4DColors.StatusReady else L4DColors.TextDim),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = buildString {
                                    if (uiState.version.isNotBlank()) append("Minecraft ${uiState.version}  •  ")
                                    append(if (uiState.isRunning) "EN EJECUCION" else "DETENIDO")
                                },
                                color = L4DColors.TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (uiState.isRunning) {
                        L4DButton(
                            text = "Detener",
                            variant = L4DButtonVariant.Danger,
                            onClick = onStop,
                        )
                    }
                    L4DButton(
                        text = "Cerrar",
                        variant = L4DButtonVariant.Secondary,
                        onClick = onClose,
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)

            // Log output area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp)),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(
                        items = uiState.lines,
                        key = { it.id },
                    ) { line ->
                        val color = when (line.severity) {
                            LogSeverity.Error -> L4DColors.DangerBright
                            LogSeverity.System -> L4DColors.AccentBright
                            LogSeverity.Download -> L4DColors.Info
                            LogSeverity.Success -> L4DColors.StatusReady
                            LogSeverity.Normal -> L4DColors.TextPrimary.copy(alpha = 0.88f)
                        }
                        Text(
                            text = line.text,
                            color = color,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
