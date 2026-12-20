package com.moddy.moddylauncher.presentation.mods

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.theme.L4DColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ModsPanel(
    instance: InstanceData?,
    onEditInstance: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ModsViewModel = koinViewModel(),
) {
    LaunchedEffect(instance?.id, instance?.clientFilter, instance?.version) {
        viewModel.bindInstance(instance)
    }

    val uiState by viewModel.uiState.collectAsState()
    var selectedModForDetail by remember { mutableStateOf<ModSearchItem?>(null) }

    ModsPanelContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onSelectPlatform = viewModel::selectPlatform,
        onQueryChange = viewModel::onQueryChange,
        onSearch = viewModel::search,
        onInstallMod = viewModel::installMod,
        onInspectMod = { mod -> selectedModForDetail = mod },
        onToggleInstalledMod = viewModel::toggleInstalledMod,
        onDeleteInstalledMod = viewModel::deleteInstalledMod,
        onEditInstance = { instance?.let { onEditInstance(it.id) } },
        onOpenSettings = onOpenSettings,
        onClose = onClose,
        modifier = modifier,
    )

    selectedModForDetail?.let { mod ->
        ModDetailDialog(
            mod = mod,
            isInstalling = uiState.installingModId == mod.id,
            isInstalled = mod.id in uiState.installedIdsThisSession,
            onInstall = { viewModel.installMod(mod) },
            onCloseRequest = { selectedModForDetail = null },
        )
    }
}

@Composable
fun ModsPanelContent(
    uiState: ModsUiState,
    onSelectTab: (ModsTab) -> Unit,
    onSelectPlatform: (ModPlatform) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onInstallMod: (ModSearchItem) -> Unit,
    onInspectMod: (ModSearchItem) -> Unit = {},
    onToggleInstalledMod: (String) -> Unit,
    onDeleteInstalledMod: (String) -> Unit,
    onEditInstance: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val instance = uiState.instance
    val subtitle = if (instance != null) {
        "${instance.instanceName}  •  ${instance.version}  •  ${uiState.loader.displayName}"
    } else {
        "Crea o selecciona una instancia con Fabric, Forge o NeoForge."
    }

    L4DPanel(
        title = "Mods (Modrinth & CurseForge)",
        subtitle = subtitle,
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
        if (instance == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "NO HAY INSTANCIA SELECCIONADA",
                    color = L4DColors.TextMenuIdle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                )
            }
            return@L4DPanel
        }

        if (!uiState.isModdable) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(L4DColors.InputBg)
                        .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                        .padding(22.dp),
                ) {
                    Text(
                        text = "INSTANCIA VANILLA",
                        color = L4DColors.AccentBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.8.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Cambia el modloader de \"${instance.instanceName}\" a Fabric, Forge o NeoForge para instalar mods.",
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    L4DButton(
                        text = "Cambiar a Fabric / Forge / NeoForge",
                        icon = L4DIcons.Edit,
                        variant = L4DButtonVariant.Primary,
                        onClick = onEditInstance,
                    )
                }
            }
            return@L4DPanel
        }

        // Top Tabs: Explorar / Instalados
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ModsTab.entries.forEach { tab ->
                val active = tab == uiState.activeTab
                val label = if (tab == ModsTab.INSTALLED) {
                    "${tab.title} (${uiState.installedMods.size})"
                } else {
                    tab.title
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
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
                        text = label.uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (uiState.activeTab) {
            ModsTab.BROWSE -> BrowseModsContent(
                uiState = uiState,
                onSelectPlatform = onSelectPlatform,
                onQueryChange = onQueryChange,
                onSearch = onSearch,
                onInstallMod = onInstallMod,
                onInspectMod = onInspectMod,
                onOpenSettings = onOpenSettings,
            )

            ModsTab.INSTALLED -> InstalledModsContent(
                mods = uiState.installedMods,
                onToggle = onToggleInstalledMod,
                onDelete = onDeleteInstalledMod,
            )
        }
    }
}

@Composable
private fun BrowseModsContent(
    uiState: ModsUiState,
    onSelectPlatform: (ModPlatform) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onInstallMod: (ModSearchItem) -> Unit,
    onInspectMod: (ModSearchItem) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Platform Switcher (Modrinth / CurseForge) + Search Row
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModPlatform.entries.forEach { platform ->
                    val active = platform == uiState.platform
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                            .border(
                                width = 1.dp,
                                color = if (active) L4DColors.Accent else L4DColors.Border,
                                shape = RoundedCornerShape(2.dp),
                            )
                            .clickable { onSelectPlatform(platform) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = platform.displayName.uppercase(),
                            color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                    }
                }
            }

            L4DTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                label = "Buscar mod",
                placeholder = "Ej. Sodium, JEI, Create...",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(1f),
            )

            L4DButton(
                text = "Buscar",
                variant = L4DButtonVariant.Primary,
                enabled = !uiState.searching,
                onClick = onSearch,
            )
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.searching) {
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
            Text(
                text = uiState.statusMessage,
                color = L4DColors.StatusReady,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (!uiState.error.isNullOrBlank()) {
            Text(
                text = uiState.error,
                color = L4DColors.DangerBright,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (uiState.platform == ModPlatform.CURSEFORGE && !uiState.hasCurseForgeKey) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(L4DColors.InputBg)
                        .border(1.dp, L4DColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                        .padding(20.dp),
                ) {
                    Text(
                        text = "API KEY DE CURSEFORGE REQUERIDA",
                        color = L4DColors.AccentBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "CurseForge requiere una API key gratuita de console.curseforge.com. Pegala en Configuracion -> General.",
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    L4DButton(
                        text = "Ir a Configuracion",
                        variant = L4DButtonVariant.Primary,
                        onClick = onOpenSettings,
                    )
                }
            }
            return
        }

        if (uiState.results.isEmpty() && !uiState.searching) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "SIN RESULTADOS PARA ${uiState.loader.displayName.uppercase()} ${uiState.instance?.version.orEmpty()}",
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    items = uiState.results,
                    key = { "${it.platform.name}-${it.id}" },
                ) { mod ->
                    val isInstalling = uiState.installingModId == mod.id
                    val isInstalled = mod.id in uiState.installedIdsThisSession
                    ModResultRow(
                        mod = mod,
                        isInstalling = isInstalling,
                        isInstalled = isInstalled,
                        anyInstalling = uiState.installingModId != null,
                        onInspect = { onInspectMod(mod) },
                        onInstall = { onInstallMod(mod) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModResultRow(
    mod: ModSearchItem,
    isInstalling: Boolean,
    isInstalled: Boolean,
    anyInstalling: Boolean,
    onInspect: () -> Unit,
    onInstall: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(L4DColors.InputBg.copy(alpha = 0.85f))
            .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
            .clickable(onClick = onInspect)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = mod.title,
                    color = L4DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatCompactDownloads(mod.downloads),
                    color = L4DColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            if (mod.author.isNotBlank()) {
                Text(
                    text = "por ${mod.author}",
                    color = L4DColors.AccentBright.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            if (mod.description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = mod.description,
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            L4DButton(
                text = "Info",
                variant = L4DButtonVariant.Secondary,
                onClick = onInspect,
            )
            L4DButton(
                text = when {
                    isInstalling -> "Bajando..."
                    isInstalled -> "Instalado"
                    else -> "Instalar"
                },
                icon = if (isInstalled) L4DIcons.Check else L4DIcons.Download,
                variant = if (isInstalled) L4DButtonVariant.Secondary else L4DButtonVariant.Primary,
                enabled = !anyInstalling && !isInstalled,
                onClick = onInstall,
            )
        }
    }
}

@Composable
private fun InstalledModsContent(
    mods: List<InstalledModFile>,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (mods.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = "NO HAY MODS INSTALADOS EN ESTA INSTANCIA",
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = mods,
            key = { it.fileName },
        ) { mod ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = mod.displayName,
                        color = if (mod.enabled) L4DColors.TextPrimary else L4DColors.TextDim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${ByteFormatter.format(mod.sizeBytes)}  •  ${if (mod.enabled) "ACTIVO" else "DESACTIVADO"}",
                        color = if (mod.enabled) L4DColors.StatusReady else L4DColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Switch(
                        checked = mod.enabled,
                        onCheckedChange = { onToggle(mod.fileName) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = L4DColors.Background,
                            checkedTrackColor = L4DColors.Accent,
                            uncheckedThumbColor = L4DColors.TextSecondary,
                            uncheckedTrackColor = L4DColors.SurfaceElevated,
                        ),
                    )
                    Icon(
                        imageVector = L4DIcons.Delete,
                        contentDescription = "Eliminar mod",
                        tint = L4DColors.DangerBright,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onDelete(mod.fileName) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }
        }
    }
}

private fun formatCompactDownloads(count: Long): String = when {
    count >= 1_000_000L -> "%.1fM descargas".format(count / 1_000_000.0)
    count >= 1_000L -> "%.1fK descargas".format(count / 1_000.0)
    else -> "$count descargas"
}
