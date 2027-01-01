package com.moddy.moddylauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.auth.MicrosoftAuthSection
import com.moddy.moddylauncher.presentation.components.DownloadNotificationHud
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyPanel
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.shell.LibraryScreen
import com.moddy.moddylauncher.presentation.shell.AppNavSection
import com.moddy.moddylauncher.presentation.shell.AppSidebar
import com.moddy.moddylauncher.presentation.shell.AppTopBar
import com.moddy.moddylauncher.presentation.shell.LocalPointerPositionState
import com.moddy.moddylauncher.presentation.shell.PointerPositionState
import com.moddy.moddylauncher.presentation.downloads.DownloadsPanel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailPanel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailTab
import com.moddy.moddylauncher.presentation.instance.InstanceEditorPanel
import com.moddy.moddylauncher.presentation.mods.ModsPanel
import com.moddy.moddylauncher.presentation.settings.SettingsPanel
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

/**
 * Multi-Account Manager Panel (Official Microsoft + Offline accounts with Minecraft avatars).
 */
@Composable
internal fun AccountsManagerPanel(
    accounts: List<MinecraftAccount>,
    activeAccount: MinecraftAccount?,
    offlineAccountsUnlocked: Boolean,
    msAuthStep: MicrosoftAuthStep,
    msCodeCopied: Boolean,
    offlineInput: String,
    error: String?,
    savedMessage: String?,
    onOfflineInputChange: (String) -> Unit,
    onAddOffline: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onStartMicrosoft: () -> Unit,
    onCopyMsCode: (String) -> Unit,
    onCancelMicrosoft: () -> Unit,
    onClose: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val cardShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)

    ModdyPanel(
        title = tr("accounts.title"),
        subtitle = tr("accounts.subtitle"),
        modifier = Modifier.fillMaxSize(),
        headerAction = {
            Icon(
                imageVector = ModdyIcons.Close,
                contentDescription = tr("common.close"),
                tint = ModdyColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onClose)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            if (!savedMessage.isNullOrBlank()) {
                Text(
                    text = savedMessage,
                    color = ModdyColors.StatusReady,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    color = ModdyColors.DangerBright,
                    fontSize = 12.sp,
                )
            }

            // 1. Saved Accounts Switcher
            Text(
                text = "${tr("accounts.title").uppercase()} (${accounts.size})",
                color = ModdyColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { acc ->
                    val isActive = acc.id == activeAccount?.id
                    val canUse = acc.isOfficial || offlineAccountsUnlocked
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(if (isActive) ModdyColors.SurfaceHover else ModdyColors.InputBg)
                            .border(
                                width = 1.dp,
                                color = if (isActive) ModdyColors.Accent else ModdyColors.Border,
                                shape = cardShape,
                            )
                            .clickable(enabled = !isActive && canUse) { onSwitchAccount(acc.id) }
                            .pointerHoverIcon(if (canUse) PointerIcon.Hand else PointerIcon.Default)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RemoteResourceLogo(
                                url = if (acc.isOfficial) acc.avatarUrl else null,
                                fallbackLetter = acc.username,
                                modifier = Modifier.size(38.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = acc.username,
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    ModdyBadge(
                                        text = if (acc.isOfficial) tr("common.official") else tr("common.offline"),
                                        accentColor = if (acc.isOfficial) ModdyColors.StatusReady else ModdyColors.TextSecondary,
                                    )
                                    if (isActive) {
                                        ModdyBadge(text = tr("common.active"), accentColor = ModdyColors.AccentBright)
                                    }
                                    if (!canUse) {
                                        ModdyBadge(text = tr("auth.locked_badge"), accentColor = ModdyColors.DangerBright)
                                    }
                                }
                                Text(
                                    text = acc.id,
                                    color = ModdyColors.TextDim,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!isActive) {
                                ModdyButton(
                                    text = tr("accounts.use"),
                                    variant = ModdyButtonVariant.Secondary,
                                    enabled = canUse,
                                    onClick = { onSwitchAccount(acc.id) },
                                )
                            }
                            if (accounts.size > 1) {
                                IconAction(
                                    icon = ModdyIcons.Delete,
                                    contentDescription = tr("common.delete"),
                                    tint = ModdyColors.DangerBright,
                                    onClick = { onRemoveAccount(acc.id) },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)

            // 2. Add Official Microsoft Account
            Text(
                text = tr("accounts.add_official").uppercase(),
                color = ModdyColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            MicrosoftAuthSection(
                step = msAuthStep,
                codeCopied = msCodeCopied,
                onStart = onStartMicrosoft,
                onCopyCode = onCopyMsCode,
                onOpenLink = { url -> openUrlInSystemBrowser(url) },
                onCancel = onCancelMicrosoft,
            )

            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)

            // 3. Add Offline Account (Unlocked only when an official Microsoft account is signed in)
            Text(
                text = tr("accounts.add_offline").uppercase(),
                color = ModdyColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            if (!offlineAccountsUnlocked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(ModdyColors.SurfaceElevated)
                        .border(1.dp, ModdyColors.BorderStrong, cardShape)
                        .padding(14.dp),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Shield,
                        contentDescription = null,
                        tint = ModdyColors.AccentBright,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = tr("auth.offline_locked_title"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr("auth.offline_locked_desc"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyTextField(
                        value = offlineInput,
                        onValueChange = onOfflineInputChange,
                        label = tr("auth.offline_label"),
                        placeholder = tr("auth.offline_placeholder"),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onAddOffline() }),
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = tr("common.add"),
                        icon = ModdyIcons.Add,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onAddOffline,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LocalMrpackImportDialog(
    preview: com.moddy.moddylauncher.domain.usecase.MrpackPreviewInfo,
    instanceName: String,
    minecraftVersion: String,
    onNameChange: (String) -> Unit,
    onMcVersionChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val loaderSummary = if (preview.loaderVersion.isNotBlank()) {
        "${preview.loader.displayName} ${preview.loaderVersion}"
    } else {
        preview.loader.displayName
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .width(500.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Accent.copy(alpha = 0.75f), modalShape)
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("modpack.mrpack_import_title"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = preview.file.name,
                        color = ModdyColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = ModdyIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = ModdyColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, boxShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "${tr("modpack.detected_loader")}: $loaderSummary",
                    color = ModdyColors.AccentBright,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
                ModdyBadge(
                    text = "${preview.fileCount} files",
                    accentColor = ModdyColors.Info,
                )
            }

            ModdyTextField(
                value = instanceName,
                onValueChange = onNameChange,
                label = tr("modpack.instance_name_label"),
                placeholder = preview.name,
            )

            ModdyTextField(
                value = minecraftVersion,
                onValueChange = onMcVersionChange,
                label = tr("modpack.mc_version_label"),
                placeholder = preview.minecraftVersion,
                monospace = true,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(ModdyColors.StatusReady.copy(alpha = 0.12f))
                    .border(1.dp, ModdyColors.StatusReady.copy(alpha = 0.45f), boxShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Shield,
                    contentDescription = null,
                    tint = ModdyColors.StatusReady,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = tr("instance_io.import_sandbox_default_hint"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 11.5.sp,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                ModdyButton(
                    text = tr("modpack.create_install"),
                    icon = ModdyIcons.Download,
                    variant = ModdyButtonVariant.Primary,
                    onClick = onConfirm,
                )
            }
        }
    }
}

@Composable
internal fun OfficialAccountRequiredDialog(
    onDismiss: () -> Unit,
    onOpenAccounts: () -> Unit,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .width(460.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Accent.copy(alpha = 0.7f), modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Shield,
                    contentDescription = null,
                    tint = ModdyColors.AccentBright,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("auth.launch_official_required_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = tr("auth.launch_official_required_body"),
                color = ModdyColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                ModdyButton(
                    text = tr("auth.go_to_official"),
                    icon = ModdyIcons.Account,
                    variant = ModdyButtonVariant.Primary,
                    onClick = onOpenAccounts,
                )
            }
        }
    }
}

@Composable
internal fun ImportedSandboxNoticeDialog(
    instanceName: String,
    onDismiss: () -> Unit,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .width(460.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.StatusReady.copy(alpha = 0.7f), modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Shield,
                    contentDescription = null,
                    tint = ModdyColors.StatusReady,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("instance_io.import_sandbox_notice_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = tr("instance_io.import_sandbox_notice_body", instanceName),
                color = ModdyColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.confirm"),
                    icon = ModdyIcons.Check,
                    variant = ModdyButtonVariant.Primary,
                    onClick = onDismiss,
                )
            }
        }
    }
}
