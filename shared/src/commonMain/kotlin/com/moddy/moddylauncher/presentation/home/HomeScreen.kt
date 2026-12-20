package com.moddy.moddylauncher.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.presentation.components.DownloadNotificationHud
import com.moddy.moddylauncher.presentation.components.L4DBackground
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DMenuItem
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.drawableForInstanceIcon
import com.moddy.moddylauncher.presentation.console.ConsoleDialog
import com.moddy.moddylauncher.presentation.instance.InstanceEditorPanel
import com.moddy.moddylauncher.presentation.mods.ModsPanel
import com.moddy.moddylauncher.presentation.settings.SettingsPanel
import com.moddy.moddylauncher.presentation.theme.L4DColors
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
    onExitApp: () -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    HomeScreenContent(
        uiState = uiState,
        onOpenPlay = { viewModel.openPanel(MenuPanel.Play) },
        onOpenResources = { viewModel.openPanel(MenuPanel.Resources) },
        onOpenCreateInstance = { viewModel.openPanel(MenuPanel.Editor(null)) },
        onOpenEditInstance = { id -> viewModel.openPanel(MenuPanel.Editor(id)) },
        onOpenSettings = { viewModel.openPanel(MenuPanel.Settings) },
        onOpenProfile = { viewModel.openPanel(MenuPanel.Profile) },
        onClosePanel = viewModel::closePanel,
        onSelectInstance = viewModel::selectInstance,
        onLaunchInstance = viewModel::launchInstance,
        onPrepareInstance = viewModel::prepareInstanceOnly,
        onDismissNotification = viewModel::dismissDownloadNotification,
        onRequestDelete = viewModel::requestDeleteInstance,
        onCancelDelete = viewModel::cancelDeleteInstance,
        onConfirmDelete = viewModel::confirmDeleteInstance,
        onProfileInputChange = viewModel::onProfileInputChange,
        onSaveProfile = viewModel::saveProfile,
        onExitApp = onExitApp,
        editorContent = { editingId ->
            InstanceEditorPanel(
                instanceId = editingId,
                onCancel = { viewModel.openPanel(MenuPanel.Play) },
                onSaved = { viewModel.onInstanceSaved(wasNew = editingId == null) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        resourcesContent = { selectedInstance ->
            ModsPanel(
                instance = selectedInstance,
                onEditInstance = { id -> viewModel.openPanel(MenuPanel.Editor(id)) },
                onOpenSettings = { viewModel.openPanel(MenuPanel.Settings) },
                onClose = viewModel::closePanel,
                modifier = Modifier.fillMaxSize(),
            )
        },
        settingsContent = {
            SettingsPanel(
                onClose = viewModel::closePanel,
                modifier = Modifier.fillMaxSize(),
            )
        },
    )

    uiState.consoleInstanceId?.let { runningId ->
        ConsoleDialog(
            instanceId = runningId,
            onCloseRequest = viewModel::closeConsole,
        )
    }
}

@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    onOpenPlay: () -> Unit,
    onOpenResources: () -> Unit,
    onOpenCreateInstance: () -> Unit,
    onOpenEditInstance: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onClosePanel: () -> Unit,
    onSelectInstance: (Int) -> Unit,
    onLaunchInstance: (Int) -> Unit,
    onPrepareInstance: (Int) -> Unit,
    onDismissNotification: () -> Unit,
    onRequestDelete: (Int) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (Int) -> Unit,
    onProfileInputChange: (String) -> Unit,
    onSaveProfile: () -> Unit,
    onExitApp: () -> Unit,
    editorContent: @Composable (editingId: Int?) -> Unit = {},
    resourcesContent: @Composable (selected: InstanceData?) -> Unit = {},
    settingsContent: @Composable () -> Unit = {},
) {
    val selected = uiState.selectedInstance
    val showDim = uiState.activePanel != MenuPanel.Overview
    val isDownloading = uiState.isDownloading
    val selectedReady = selected != null && selected.id in uiState.readyInstanceIds

    L4DBackground(
        showMascotSilhouette = true,
        dimForOverlay = showDim,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Main Left 4 Dead split: Iconic Left Menu + Right Contextual Stage
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp, vertical = 34.dp),
            ) {
                // LEFT COLUMN — Classic Ultra-Simple Left 4 Dead Menu (4 Items + Salir)
                Column(
                    modifier = Modifier
                        .width(305.dp)
                        .fillMaxHeight(),
                ) {
                    // Brand Title
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 15.dp)
                            .clickable(onClick = onClosePanel)
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Image(
                            painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                            contentDescription = "ModdyLauncher",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(2.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "MODDY",
                                color = L4DColors.TextPrimary,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 4.5.sp,
                            )
                            Text(
                                text = "LAUNCHER",
                                color = L4DColors.Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 5.5.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(48.dp))

                    // 1. JUGAR — Opens Play Hub (Recent Worlds + Instances + New Instance)
                    L4DMenuItem(
                        label = "Jugar",
                        subtitle = when {
                            isDownloading -> "Descargando ${(uiState.downloadState.progress * 100).toInt()}%..."
                            uiState.instances.isEmpty() -> "Crea tu primera instancia"
                            else -> "${uiState.instances.size} ${if (uiState.instances.size == 1) "instancia" else "instancias"}"
                        },
                        isPrimary = true,
                        selected = uiState.activePanel == MenuPanel.Play || uiState.activePanel is MenuPanel.Editor,
                        onClick = onOpenPlay,
                    )

                    Spacer(Modifier.height(10.dp))

                    // 2. CONTENIDO ADICIONAL — Mods, Modpacks, Shaders, Resource Packs
                    L4DMenuItem(
                        label = "Contenido adicional",
                        subtitle = "Mods, modpacks, shaders y packs",
                        selected = uiState.activePanel == MenuPanel.Resources,
                        onClick = onOpenResources,
                    )

                    Spacer(Modifier.height(6.dp))

                    // 3. CONFIGURACION
                    L4DMenuItem(
                        label = "Configuracion",
                        selected = uiState.activePanel == MenuPanel.Settings,
                        onClick = onOpenSettings,
                    )

                    Spacer(Modifier.height(6.dp))

                    // 4. PERFIL
                    L4DMenuItem(
                        label = "Perfil",
                        subtitle = uiState.username,
                        selected = uiState.activePanel == MenuPanel.Profile,
                        onClick = onOpenProfile,
                    )

                    Spacer(Modifier.weight(1f))

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = L4DColors.Border.copy(alpha = 0.6f),
                        modifier = Modifier
                            .padding(start = 15.dp)
                            .width(200.dp),
                    )

                    Spacer(Modifier.height(10.dp))

                    L4DMenuItem(
                        label = "Salir",
                        isDanger = true,
                        onClick = onExitApp,
                    )
                }

                Spacer(Modifier.width(36.dp))

                // RIGHT COLUMN — Clean Contextual Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedContent(
                        targetState = uiState.activePanel,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "l4d_panel_transition",
                        modifier = Modifier.fillMaxSize(),
                    ) { panel ->
                        when (panel) {
                            MenuPanel.Overview -> OverviewLobbyStage(
                                selectedInstance = selected,
                                isReady = selectedReady,
                                isDownloading = isDownloading,
                                onOpenPlayHub = onOpenPlay,
                                onLaunchSelected = { selected?.let { onLaunchInstance(it.id) } },
                                onCreateFirst = onOpenCreateInstance,
                            )

                            MenuPanel.Play -> PlayHubPanel(
                                recentWorlds = uiState.recentWorlds,
                                instances = uiState.instances,
                                readyIds = uiState.readyInstanceIds,
                                selectedId = selected?.id,
                                pendingDeleteId = uiState.pendingDeleteId,
                                isDownloading = isDownloading,
                                downloadingInstanceId = uiState.downloadState.instanceId,
                                onSelect = onSelectInstance,
                                onPlayInstance = onLaunchInstance,
                                onPrepareInstance = onPrepareInstance,
                                onEditInstance = onOpenEditInstance,
                                onRequestDelete = onRequestDelete,
                                onCancelDelete = onCancelDelete,
                                onConfirmDelete = onConfirmDelete,
                                onCreateNew = onOpenCreateInstance,
                                onClose = onClosePanel,
                            )

                            MenuPanel.Resources -> resourcesContent(selected)

                            is MenuPanel.Editor -> Box(
                                contentAlignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                editorContent(panel.instanceId)
                            }

                            MenuPanel.Settings -> settingsContent()

                            MenuPanel.Profile -> ProfileDrawerPanel(
                                usernameInput = uiState.profileInput,
                                uuid = uiState.userUuid,
                                error = uiState.profileError,
                                savedMessage = uiState.profileSavedMessage,
                                onInputChange = onProfileInputChange,
                                onSave = onSaveProfile,
                                onClose = onClosePanel,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = L4DColors.Border.copy(alpha = 0.55f),
            )

            // BOTTOM STATUS STRIP (Classic Valve / L4D Footer)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(L4DColors.PanelBg.copy(alpha = 0.85f))
                    .padding(horizontal = 48.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isDownloading) L4DColors.Accent else L4DColors.StatusReady),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "JUGADOR: ${uiState.username.uppercase()}",
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    )
                }

                Text(
                    text = "${AppConfig.APP_NAME.uppercase()}  v${AppConfig.APP_VERSION}",
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
            }
        }

        // Floating In-App Download Notification HUD (Bottom-Right above footer)
        DownloadNotificationHud(
            state = uiState.downloadState,
            onDismiss = onDismissNotification,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 48.dp, end = 24.dp),
        )
    }
}

@Composable
private fun OverviewLobbyStage(
    selectedInstance: InstanceData?,
    isReady: Boolean,
    isDownloading: Boolean,
    onOpenPlayHub: () -> Unit,
    onLaunchSelected: () -> Unit,
    onCreateFirst: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(390.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(L4DColors.PanelBg.copy(alpha = 0.84f))
                .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                .padding(20.dp),
        ) {
            if (selectedInstance != null) {
                val clientDisplay = ClientType.fromName(selectedInstance.clientFilter).displayName
                val loaderTag = if (selectedInstance.loaderVersion.isNotBlank()) {
                    "$clientDisplay ${selectedInstance.loaderVersion}"
                } else {
                    clientDisplay
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "INSTANCIA ACTIVA",
                            color = L4DColors.Accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            text = when {
                                isDownloading -> "DESCARGANDO..."
                                isReady -> "ARCHIVOS LISTOS"
                                else -> "REQUIERE DESCARGA"
                            },
                            color = when {
                                isDownloading -> L4DColors.AccentBright
                                isReady -> L4DColors.StatusReady
                                else -> L4DColors.TextDim
                            },
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(drawableForInstanceIcon(selectedInstance.iconKey)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(2.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedInstance.instanceName,
                                color = L4DColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Minecraft ${selectedInstance.version}  •  $loaderTag",
                                color = L4DColors.TextSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        L4DButton(
                            text = "Ver mundos e instancias",
                            icon = L4DIcons.Play,
                            variant = L4DButtonVariant.Primary,
                            onClick = onOpenPlayHub,
                            modifier = Modifier.weight(1f),
                        )
                        L4DButton(
                            text = if (isDownloading) "..." else "Iniciar",
                            variant = L4DButtonVariant.Secondary,
                            enabled = !isDownloading,
                            onClick = onLaunchSelected,
                        )
                    }
                }
            } else {
                Column {
                    Text(
                        text = "LISTO PARA EMPEZAR",
                        color = L4DColors.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Aun no tienes instancias",
                        color = L4DColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Crea una instancia eligiendo tu version de Minecraft y modloader para empezar a jugar.",
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    L4DButton(
                        text = "Crear primera instancia",
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateFirst,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Play Hub shown when clicking JUGAR in the main menu:
 * displays the 2 most recently played worlds, all created instances, and the + Nueva instancia button.
 */
@Composable
private fun PlayHubPanel(
    recentWorlds: List<RecentWorldInfo>,
    instances: List<InstanceData>,
    readyIds: Set<Int>,
    selectedId: Int?,
    pendingDeleteId: Int?,
    isDownloading: Boolean,
    downloadingInstanceId: Int?,
    onSelect: (Int) -> Unit,
    onPlayInstance: (Int) -> Unit,
    onPrepareInstance: (Int) -> Unit,
    onEditInstance: (Int) -> Unit,
    onRequestDelete: (Int) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (Int) -> Unit,
    onCreateNew: () -> Unit,
    onClose: () -> Unit,
) {
    L4DPanel(
        title = "Jugar",
        subtitle = "Continua tus ultimos mundos o elige una instancia.",
        modifier = Modifier.fillMaxSize(),
        headerAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                L4DButton(
                    text = "Nueva instancia",
                    icon = L4DIcons.Add,
                    variant = L4DButtonVariant.Primary,
                    onClick = onCreateNew,
                )
                Icon(
                    imageVector = L4DIcons.Close,
                    contentDescription = "Cerrar",
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onClose)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }
        },
    ) {
        // Section 1: Last 2 Played Worlds
        Text(
            text = "ULTIMOS MUNDOS JUGADOS",
            color = L4DColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(8.dp))

        if (recentWorlds.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(L4DColors.InputBg.copy(alpha = 0.65f))
                    .border(1.dp, L4DColors.Border.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "Aun no hay mundos recientes. Inicia una instancia para empezar una partida.",
                    color = L4DColors.TextDim,
                    fontSize = 12.sp,
                )
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                recentWorlds.take(2).forEach { world ->
                    RecentWorldCard(
                        world = world,
                        enabled = !isDownloading,
                        onPlay = { onPlayInstance(world.instanceId) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (recentWorlds.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Section 2: Created Instances
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "INSTANCIAS CREADAS (${instances.size})",
                color = L4DColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
        }

        Spacer(Modifier.height(8.dp))

        if (instances.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SIN INSTANCIAS CREADAS",
                        color = L4DColors.TextMenuIdle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    L4DButton(
                        text = "Crear primera instancia",
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateNew,
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(
                    items = instances,
                    key = { it.id },
                ) { instance ->
                    val isReady = instance.id in readyIds
                    val thisDownloading = isDownloading && downloadingInstanceId == instance.id
                    InstanceListRow(
                        instance = instance,
                        isSelected = instance.id == selectedId,
                        isReady = isReady,
                        isThisDownloading = thisDownloading,
                        isAnyDownloading = isDownloading,
                        isConfirmingDelete = instance.id == pendingDeleteId,
                        onSelect = { onSelect(instance.id) },
                        onPlay = { onPlayInstance(instance.id) },
                        onPrepare = { onPrepareInstance(instance.id) },
                        onEdit = { onEditInstance(instance.id) },
                        onRequestDelete = { onRequestDelete(instance.id) },
                        onCancelDelete = onCancelDelete,
                        onConfirmDelete = { onConfirmDelete(instance.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentWorldCard(
    world: RecentWorldInfo,
    enabled: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (hovered && enabled) L4DColors.SurfaceHover else L4DColors.InputBg.copy(alpha = 0.88f))
            .border(
                width = 1.dp,
                color = if (hovered && enabled) L4DColors.Accent else L4DColors.Border,
                shape = RoundedCornerShape(3.dp),
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onPlay,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(10.dp),
    ) {
        LocalFileBitmap(
            filePath = world.worldIconPath,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(2.dp))
                .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(2.dp)),
            fallback = {
                Image(
                    painter = painterResource(drawableForInstanceIcon(world.instanceIconKey)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(2.dp)),
                )
            },
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = world.worldDisplayName,
                color = L4DColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${world.instanceName}  •  ${world.minecraftVersion}",
                color = L4DColors.TextSecondary,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Icon(
            imageVector = L4DIcons.Play,
            contentDescription = "Jugar mundo",
            tint = if (hovered && enabled) L4DColors.AccentBright else L4DColors.Accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun InstanceListRow(
    instance: InstanceData,
    isSelected: Boolean,
    isReady: Boolean,
    isThisDownloading: Boolean,
    isAnyDownloading: Boolean,
    isConfirmingDelete: Boolean,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
    onPrepare: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val clientDisplay = ClientType.fromName(instance.clientFilter).displayName
    val loaderLabel = if (instance.loaderVersion.isNotBlank()) "$clientDisplay ${instance.loaderVersion}" else clientDisplay

    ContextMenuArea(
        items = {
            buildList {
                if (!isAnyDownloading) {
                    add(ContextMenuItem(if (isReady) "Jugar" else "Descargar y jugar") { onPlay() })
                    if (!isReady) {
                        add(ContextMenuItem("Solo descargar archivos") { onPrepare() })
                    }
                }
                add(ContextMenuItem("Editar instancia") { onEdit() })
                add(ContextMenuItem("Eliminar instancia") { onRequestDelete() })
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(2.dp))
                .background(
                    when {
                        isSelected -> L4DColors.SurfaceHover
                        hovered -> L4DColors.SurfaceElevated
                        else -> L4DColors.InputBg.copy(alpha = 0.78f)
                    },
                )
                .border(
                    width = 1.dp,
                    color = if (isSelected) L4DColors.Accent else L4DColors.Border,
                    shape = RoundedCornerShape(2.dp),
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onSelect,
                )
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .background(if (isSelected) L4DColors.Accent else Color.Transparent),
            )
            Spacer(Modifier.width(10.dp))

            Image(
                painter = painterResource(drawableForInstanceIcon(instance.iconKey)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = instance.instanceName,
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${instance.version}  •  $loaderLabel  •  ${if (isReady) "Listo" else "Sin descargar"}",
                    color = if (isReady) L4DColors.TextSecondary else L4DColors.AccentBright.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))

            if (isConfirmingDelete) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    L4DButton(
                        text = "Eliminar",
                        variant = L4DButtonVariant.Danger,
                        onClick = onConfirmDelete,
                    )
                    L4DButton(
                        text = "No",
                        variant = L4DButtonVariant.Secondary,
                        onClick = onCancelDelete,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!isReady && !isThisDownloading) {
                        IconAction(
                            icon = L4DIcons.Download,
                            contentDescription = "Descargar archivos",
                            tint = L4DColors.Info,
                            enabled = !isAnyDownloading,
                            onClick = onPrepare,
                        )
                    }
                    L4DButton(
                        text = when {
                            isThisDownloading -> "Bajando..."
                            isReady -> "Jugar"
                            else -> "Instalar"
                        },
                        icon = if (isReady) L4DIcons.Play else L4DIcons.Download,
                        variant = if (isSelected) L4DButtonVariant.Primary else L4DButtonVariant.Secondary,
                        enabled = !isAnyDownloading,
                        onClick = onPlay,
                    )
                    IconAction(
                        icon = L4DIcons.Edit,
                        contentDescription = "Editar",
                        tint = L4DColors.TextMenuIdle,
                        onClick = onEdit,
                    )
                    IconAction(
                        icon = L4DIcons.Delete,
                        contentDescription = "Eliminar",
                        tint = L4DColors.DangerBright,
                        onClick = onRequestDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun IconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (hovered && enabled) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> L4DColors.TextDim
                hovered -> Color.White
                else -> tint
            },
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ProfileDrawerPanel(
    usernameInput: String,
    uuid: String,
    error: String?,
    savedMessage: String?,
    onInputChange: (String) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.TopEnd,
        modifier = Modifier.fillMaxSize(),
    ) {
        L4DPanel(
            title = "Perfil de jugador",
            subtitle = "Tu nombre visible dentro del juego.",
            modifier = Modifier.width(440.dp),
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
            L4DTextField(
                value = usernameInput,
                onValueChange = onInputChange,
                label = "Nombre de usuario",
                placeholder = "Ej. Steve_01",
                errorText = error,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave() }),
            )

            if (uuid.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "UUID LOCAL",
                    color = L4DColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = uuid,
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }

            if (!savedMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = savedMessage,
                    color = L4DColors.StatusReady,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = "Cerrar",
                    variant = L4DButtonVariant.Secondary,
                    onClick = onClose,
                )
                L4DButton(
                    text = "Guardar",
                    variant = L4DButtonVariant.Primary,
                    onClick = onSave,
                )
            }
        }
    }
}
