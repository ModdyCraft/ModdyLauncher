package com.moddy.moddylauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DSegmentedChoice
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.paletteFor
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsPanel(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsPanelContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onSelectTheme = viewModel::setTheme,
        onSelectRam = viewModel::setDefaultRam,
        onJvmArgsChange = viewModel::setDefaultJvmArgs,
        onJavaExecChange = viewModel::setDefaultJavaExec,
        onWidthChange = viewModel::setDefaultWidth,
        onHeightChange = viewModel::setDefaultHeight,
        onToggleFullWindow = viewModel::toggleDefaultFullWindow,
        onToggleSnapshots = viewModel::toggleSnapshots,
        onToggleOldVersions = viewModel::toggleOldVersions,
        onToggleAutoUpdates = viewModel::toggleAutoCheckUpdates,
        onCurseForgeApiKeyChange = viewModel::setCurseForgeApiKey,
        onMicrosoftClientIdChange = viewModel::setMicrosoftClientId,
        onDownloadJava = viewModel::downloadRequiredJava,
        onCheckUpdates = viewModel::checkUpdatesNow,
        onInstallUpdate = viewModel::installAvailableUpdate,
        onClose = onClose,
        modifier = modifier,
    )
}

@Composable
fun SettingsPanelContent(
    uiState: SettingsUiState,
    onSelectTab: (SettingsTab) -> Unit,
    onSelectTheme: (AppTheme) -> Unit,
    onSelectRam: (Int) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onJavaExecChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleSnapshots: (Boolean) -> Unit,
    onToggleOldVersions: (Boolean) -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onCurseForgeApiKeyChange: (String) -> Unit = {},
    onMicrosoftClientIdChange: (String) -> Unit = {},
    onDownloadJava: (Int) -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    L4DPanel(
        title = "Configuracion",
        subtitle = "Ajustes globales del launcher, tema, Java y actualizaciones.",
        modifier = modifier.fillMaxSize(),
        headerAction = {
            Icon(
                imageVector = L4DIcons.Close,
                contentDescription = "Cerrar",
                tint = L4DColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onClose)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        },
    ) {
        // Clean L4D Options Tab Strip
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsTab.entries.forEach { tab ->
                val active = tab == uiState.activeTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg,
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) L4DColors.Accent else L4DColors.Border,
                            shape = RoundedCornerShape(2.dp),
                        )
                        .clickable { onSelectTab(tab) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = tab.title.uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (uiState.activeTab) {
                SettingsTab.GENERAL -> GeneralSettingsSection(
                    uiState = uiState,
                    onSelectTheme = onSelectTheme,
                    onToggleSnapshots = onToggleSnapshots,
                    onToggleOldVersions = onToggleOldVersions,
                    onToggleAutoUpdates = onToggleAutoUpdates,
                    onCurseForgeApiKeyChange = onCurseForgeApiKeyChange,
                    onMicrosoftClientIdChange = onMicrosoftClientIdChange,
                )

                SettingsTab.INSTANCES -> InstanceDefaultsSection(
                    uiState = uiState,
                    onSelectRam = onSelectRam,
                    onJvmArgsChange = onJvmArgsChange,
                    onJavaExecChange = onJavaExecChange,
                    onWidthChange = onWidthChange,
                    onHeightChange = onHeightChange,
                    onToggleFullWindow = onToggleFullWindow,
                )

                SettingsTab.JAVA -> JavaRequirementsSection(
                    requirements = uiState.javaRequirements,
                    onDownloadJava = onDownloadJava,
                )

                SettingsTab.UPDATES -> UpdatesSection(
                    uiState = uiState,
                    onCheckUpdates = onCheckUpdates,
                    onInstallUpdate = onInstallUpdate,
                )
            }
        }
    }
}

@Composable
private fun GeneralSettingsSection(
    uiState: SettingsUiState,
    onSelectTheme: (AppTheme) -> Unit,
    onToggleSnapshots: (Boolean) -> Unit,
    onToggleOldVersions: (Boolean) -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onCurseForgeApiKeyChange: (String) -> Unit,
    onMicrosoftClientIdChange: (String) -> Unit,
) {
    Text(
        text = "TEMA DE LA APLICACION",
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppTheme.entries.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                pair.forEach { theme ->
                    val active = theme == uiState.settings.theme
                    val preview = paletteFor(theme)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (active) L4DColors.SurfaceHover else L4DColors.InputBg)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) L4DColors.Accent else L4DColors.Border,
                                shape = RoundedCornerShape(3.dp),
                            )
                            .clickable { onSelectTheme(theme) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(preview.accent)
                                .border(1.dp, preview.textPrimary.copy(alpha = 0.4f), CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = theme.displayName.uppercase(),
                                color = if (active) L4DColors.TextPrimary else L4DColors.TextMenuIdle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = theme.subtitle,
                                color = L4DColors.TextDim,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    Spacer(Modifier.height(4.dp))

    Text(
        text = "COMPATIBILIDAD DE VERSIONES",
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    SettingsToggleRow(
        title = "Habilitar Snapshots",
        subtitle = "Muestra versiones experimentales de desarrollo al crear instancias.",
        checked = uiState.settings.enableSnapshots,
        onCheckedChange = onToggleSnapshots,
    )

    SettingsToggleRow(
        title = "Habilitar versiones antiguas (Old Beta / Old Alpha)",
        subtitle = "Activa compatibilidad con argumentos legacy y extraccion de natives.",
        checked = uiState.settings.enableOldVersions,
        onCheckedChange = onToggleOldVersions,
    )

    SettingsToggleRow(
        title = "Auto-actualizar al iniciar",
        subtitle = "Comprueba GitHub Releases al abrir el launcher (estilo Discord).",
        checked = uiState.settings.autoCheckUpdates,
        onCheckedChange = onToggleAutoUpdates,
    )

    Spacer(Modifier.height(4.dp))

    L4DTextField(
        value = uiState.settings.curseForgeApiKey,
        onValueChange = onCurseForgeApiKeyChange,
        label = "CurseForge API Key (console.curseforge.com)",
        placeholder = "Pega tu x-api-key para buscar mods en CurseForge (Modrinth no requiere clave)",
        monospace = true,
    )

    L4DTextField(
        value = uiState.settings.microsoftClientId,
        onValueChange = onMicrosoftClientIdChange,
        label = "Microsoft Azure Client ID (Opcional)",
        placeholder = "Vacio = usa el Client ID por defecto para cuentas oficiales Microsoft",
        monospace = true,
    )
}

@Composable
private fun InstanceDefaultsSection(
    uiState: SettingsUiState,
    onSelectRam: (Int) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onJavaExecChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
) {
    Text(
        text = "VALORES POR DEFECTO PARA NUEVAS INSTANCIAS",
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    L4DSegmentedChoice(
        label = "Memoria RAM asignada (${uiState.settings.defaultRamGb} GB)",
        options = listOf(MemoryRam.G2, MemoryRam.G4, MemoryRam.G6, MemoryRam.G8, MemoryRam.G12)
            .map { it.gb.toString() to it.flagValue },
        selectedKey = uiState.settings.defaultRamGb.toString(),
        onSelect = { key -> key.toIntOrNull()?.let(onSelectRam) },
    )

    L4DDropdown(
        label = "Java Runtime por defecto",
        options = uiState.jreOptions,
        selectedOption = uiState.settings.defaultJavaExec,
        onSelect = onJavaExecChange,
    )

    L4DTextField(
        value = uiState.settings.defaultJvmArgs,
        onValueChange = onJvmArgsChange,
        label = "Argumentos JVM globales",
        monospace = true,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        L4DTextField(
            value = uiState.widthInput,
            onValueChange = onWidthChange,
            label = "Ancho por defecto",
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        L4DTextField(
            value = uiState.heightInput,
            onValueChange = onHeightChange,
            label = "Alto por defecto",
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable { onToggleFullWindow(!uiState.settings.defaultFullWindow) }
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Checkbox(
            checked = uiState.settings.defaultFullWindow,
            onCheckedChange = onToggleFullWindow,
            colors = CheckboxDefaults.colors(
                checkedColor = L4DColors.Accent,
                uncheckedColor = L4DColors.BorderStrong,
                checkmarkColor = L4DColors.Background,
            ),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "Pantalla completa por defecto",
            color = L4DColors.TextPrimary,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun JavaRequirementsSection(
    requirements: List<JavaRequirementInfo>,
    onDownloadJava: (Int) -> Unit,
) {
    Text(
        text = "VERSIONES DE JAVA NECESARIAS POR MINECRAFT",
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )
    Text(
        text = "ModdyLauncher gestiona Adoptium JRE automaticamente. Puedes pre-descargarlas aqui:",
        color = L4DColors.TextDim,
        fontSize = 12.sp,
    )

    requirements.forEach { req ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(2.dp))
                .background(L4DColors.InputBg)
                .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                .padding(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (req.installed) L4DColors.StatusReady else L4DColors.Accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = req.label,
                        color = L4DColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = req.minecraftRange,
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Spacer(Modifier.width(12.dp))

            if (req.installed) {
                Text(
                    text = "INSTALADO",
                    color = L4DColors.StatusReady,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            } else {
                L4DButton(
                    text = if (req.downloading) "Bajando..." else "Descargar",
                    icon = L4DIcons.Download,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !req.downloading,
                    onClick = { onDownloadJava(req.majorVersion) },
                )
            }
        }
    }
}

@Composable
private fun UpdatesSection(
    uiState: SettingsUiState,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
            .padding(16.dp),
    ) {
        Text(
            text = "ACTUALIZADOR DE GITHUB RELEASES",
            color = L4DColors.Accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.6.sp,
        )

        Text(
            text = "Repositorio: ${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}  •  v${AppConfig.APP_VERSION}",
            color = L4DColors.TextSecondary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
        )

        Text(
            text = uiState.updateStatusMessage,
            color = L4DColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )

        uiState.updateInfo?.let { info ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(L4DColors.SurfaceElevated)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "${info.releaseName} (v${info.latestVersion})",
                    color = L4DColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = info.releaseNotes.take(280),
                    color = L4DColors.TextMenuIdle,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }

        if (uiState.downloadingUpdate) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(L4DColors.SurfaceElevated),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(uiState.updateDownloadProgress.coerceIn(0f, 1f))
                            .background(L4DColors.Accent),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = uiState.updateDownloadDetail,
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            L4DButton(
                text = if (uiState.checkingUpdate) "Buscando..." else "Buscar actualizaciones",
                icon = L4DIcons.Refresh,
                variant = L4DButtonVariant.Secondary,
                enabled = !uiState.checkingUpdate && !uiState.downloadingUpdate,
                onClick = onCheckUpdates,
            )

            if (uiState.updateInfo != null) {
                L4DButton(
                    text = if (uiState.downloadingUpdate) "Actualizando..." else "Actualizar ahora",
                    icon = L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    enabled = !uiState.downloadingUpdate,
                    onClick = onInstallUpdate,
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
            .clickable { onCheckedChange(!checked) }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = L4DColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = L4DColors.TextDim,
                fontSize = 11.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = L4DColors.Background,
                checkedTrackColor = L4DColors.Accent,
                uncheckedThumbColor = L4DColors.TextSecondary,
                uncheckedTrackColor = L4DColors.SurfaceElevated,
                uncheckedBorderColor = L4DColors.BorderStrong,
            ),
        )
    }
}
