package com.moddy.moddylauncher.presentation.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr

enum class AppNavSection {
    DISCOVER,
    LIBRARY,
    BROWSE,
    SKINS,
    SCREENSHOTS,
    STATISTICS,
    DOWNLOADS,
    SETTINGS,
    ABOUT,
    ACCOUNTS,
}

/**
 * Persistent left navigation rail modeled after the Epic Games Launcher,
 * dynamically adapting to Personalization tokens (Standard / Compact / Slim Icons,
 * Compact Mode density, Pure Black OLED, accent color, and Reduce Motion).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AppSidebar(
    activeSection: AppNavSection,
    instanceCount: Int,
    downloadState: DownloadNotificationState,
    activeDownloadCount: Int,
    activeAccount: MinecraftAccount?,
    fallbackUsername: String,
    onSelectDiscover: () -> Unit,
    onSelectLibrary: () -> Unit,
    onSelectBrowse: () -> Unit,
    onSelectSkins: () -> Unit = {},
    onSelectScreenshots: () -> Unit = {},
    onSelectStatistics: () -> Unit = {},
    onSelectDownloads: () -> Unit,
    onSelectSettings: () -> Unit,
    onSelectAbout: () -> Unit = {},
    onSelectAccounts: () -> Unit,
    quickInstances: List<InstanceData> = emptyList(),
    activeInstanceId: Int? = null,
    onSelectQuickInstance: (Int) -> Unit = {},
    onCreateNewInstance: () -> Unit = {},
    navigationLocked: Boolean = false,
    forceIconsOnly: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalWindowFrameController.current
    val style = ModdyTheme.style
    val iconsOnly = forceIconsOnly || style.sidebarIconsOnly
    val sidebarWidth = if (iconsOnly) 68.dp else style.sidebarWidthDp.dp
    val username = activeAccount?.username ?: fallbackUsername
    val hPad = if (iconsOnly) 8.dp else (14f * style.spacingScale).dp
    val vPad = (14f * style.spacingScale).dp
    val guard: (() -> Unit) -> () -> Unit = { action ->
        { if (!navigationLocked) action() }
    }

    Column(
        horizontalAlignment = if (iconsOnly) Alignment.CenterHorizontally else Alignment.Start,
        modifier = modifier
            .width(sidebarWidth)
            .fillMaxHeight()
            .background(ModdyColors.InputBg)
            .padding(horizontal = hPad, vertical = vPad),
    ) {
        // Brand Header (draggable in custom window frame)
        chrome.draggableArea {
            val brandShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)
            var brandHovered by remember { mutableStateOf(false) }
            val brandHoverAlpha by animateFloatAsState(
                targetValue = if (brandHovered && !navigationLocked) 1f else 0f,
                animationSpec = tween(style.animMs(80)),
                label = "sidebar_brand_alpha",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(brandShape)
                    .background(ModdyColors.SurfaceHover.copy(alpha = brandHoverAlpha))
                    .onPointerEvent(PointerEventType.Enter) { brandHovered = true }
                    .onPointerEvent(PointerEventType.Exit) { brandHovered = false }
                    .clickable(
                        enabled = !navigationLocked,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = guard(onSelectDiscover),
                    )
                    .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                    .padding(horizontal = if (iconsOnly) 4.dp else 8.dp, vertical = if (style.compactMode) 6.dp else 8.dp),
            ) {
                val logoShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceAtMost(10f).dp)
                // Mouse-tracking Minecraft head replaces the static launcher logo.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (style.compactMode) 32.dp else 36.dp)
                        .clip(logoShape)
                        .border(1.dp, ModdyColors.BorderStrong, logoShape)
                        .background(ModdyColors.InputBg),
                ) {
                    TrackingSkinHead(
                        sizeDp = if (style.compactMode) 24 else 28,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)),
                    )
                }
                if (!iconsOnly) {
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = tr("app.brand"),
                            color = ModdyColors.TextPrimary,
                            fontSize = (16f * style.fontScale).sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                        )
                        Text(
                            text = if (navigationLocked) "CONSOLE ACTIVE" else tr("app.brand_sub"),
                            color = ModdyColors.AccentBright,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(if (style.compactMode) 12.dp else 18.dp))

        // Top Global Navigation (Modrinth-style: Home/Library, Browse, Skins, Screenshots)
        AppSidebarItem(
            label = tr("epic.nav_library"),
            icon = ModdyIcons.Home,
            iconsOnly = iconsOnly,
            trailingCount = instanceCount.takeIf { it > 0 && !iconsOnly },
            selected = activeSection == AppNavSection.DISCOVER || activeSection == AppNavSection.LIBRARY,
            onClick = guard(onSelectLibrary),
        )
        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))
        AppSidebarItem(
            label = tr("epic.nav_browse"),
            icon = ModdyIcons.Explore,
            iconsOnly = iconsOnly,
            selected = activeSection == AppNavSection.BROWSE,
            onClick = guard(onSelectBrowse),
        )
        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))
        AppSidebarItem(
            label = tr("menu.skins"),
            icon = ModdyIcons.Skin,
            iconsOnly = iconsOnly,
            selected = activeSection == AppNavSection.SKINS,
            onClick = guard(onSelectSkins),
        )
        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))
        AppSidebarItem(
            label = tr("screenshots.title"),
            icon = ModdyIcons.Screenshot,
            iconsOnly = iconsOnly,
            selected = activeSection == AppNavSection.SCREENSHOTS,
            onClick = guard(onSelectScreenshots),
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = if (style.showBorders) ModdyColors.Border else ModdyColors.SurfaceElevated, thickness = 1.dp)
        Spacer(Modifier.height(10.dp))

        // Middle Section: Quick-Access Pinned/Recent Instances + "+" New Instance button
        Column(
            horizontalAlignment = if (iconsOnly) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (!iconsOnly && quickInstances.isNotEmpty()) {
                Text(
                    text = tr("sidebar.quick_instances").uppercase(),
                    color = ModdyColors.TextDim,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            quickInstances.take(10).forEach { inst ->
                val isCurrent = activeInstanceId == inst.id
                SidebarQuickInstanceItem(
                    instance = inst,
                    isCurrent = isCurrent,
                    iconsOnly = iconsOnly,
                    navigationLocked = navigationLocked,
                    onClick = guard { onSelectQuickInstance(inst.id) },
                )
            }

            // "+" Create New Instance quick button
            SidebarNewInstanceItem(
                iconsOnly = iconsOnly,
                navigationLocked = navigationLocked,
                onClick = guard(onCreateNewInstance),
            )
        }

        // Bottom Utility Section: Downloads, Settings, Active Account
        HorizontalDivider(color = if (style.showBorders) ModdyColors.Border else ModdyColors.SurfaceElevated, thickness = 1.dp)
        Spacer(Modifier.height(if (style.compactMode) 8.dp else 10.dp))

        AppSidebarDownloadsItem(
            selected = activeSection == AppNavSection.DOWNLOADS,
            iconsOnly = iconsOnly,
            downloadState = downloadState,
            activeCount = activeDownloadCount,
            onClick = guard(onSelectDownloads),
        )

        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))

        AppSidebarItem(
            label = tr("menu.settings"),
            icon = ModdyIcons.Settings,
            iconsOnly = iconsOnly,
            selected = activeSection == AppNavSection.SETTINGS,
            onClick = guard(onSelectSettings),
        )

        Spacer(Modifier.height(if (style.compactMode) 8.dp else 10.dp))

        // Compact Active Account Tile (with tooltip when collapsed to icon-only rail)
        val accountShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)
        var accountHovered by remember { mutableStateOf(false) }
        val accountHoverAlpha by animateFloatAsState(
            targetValue = if (accountHovered && !navigationLocked && activeSection != AppNavSection.ACCOUNTS) 1f else 0f,
            animationSpec = tween(style.animMs(80)),
            label = "sidebar_account_alpha",
        )
        val accountBg = if (activeSection == AppNavSection.ACCOUNTS) {
            ModdyColors.Accent.copy(alpha = 0.14f)
        } else {
            ModdyColors.SurfaceHover.copy(alpha = accountHoverAlpha)
        }
        val isOfficial = activeAccount?.isOfficial == true
        SidebarTooltipWrapper(
            tooltipText = "$username (${if (isOfficial) tr("common.official") else tr("common.offline")})",
            enabled = iconsOnly,
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(accountShape)
                .background(accountBg)
                .then(
                    if (style.showBorders || activeSection == AppNavSection.ACCOUNTS) {
                        Modifier.border(
                            width = style.borderWidthDp.coerceAtLeast(1f).dp,
                            color = if (activeSection == AppNavSection.ACCOUNTS) ModdyColors.Accent else ModdyColors.Border,
                            shape = accountShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .onPointerEvent(PointerEventType.Enter) { accountHovered = true }
                .onPointerEvent(PointerEventType.Exit) { accountHovered = false }
                .clickable(
                    enabled = !navigationLocked,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = guard(onSelectAccounts),
                )
                .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                .padding(horizontal = if (iconsOnly) 6.dp else 10.dp, vertical = if (style.compactMode) 6.dp else 8.dp),
        ) {
            RemoteResourceLogo(
                url = if (isOfficial) activeAccount.avatarUrl else null,
                fallbackLetter = username,
                modifier = Modifier.size(if (style.compactMode) 26.dp else 30.dp).clip(CircleShape),
            )
            if (!iconsOnly) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = username,
                        color = ModdyColors.TextPrimary,
                        fontSize = (12.5f * style.fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isOfficial) ModdyColors.StatusReady else ModdyColors.TextSecondary),
                        )
                        Text(
                            text = if (isOfficial) tr("common.official") else tr("common.offline"),
                            color = ModdyColors.TextSecondary,
                            fontSize = (10.5f * style.fontScale).sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SidebarTooltipWrapper(
    tooltipText: String,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val tooltipShape = RoundedCornerShape(6.dp)
    TooltipArea(
        tooltip = {
            Box(
                modifier = Modifier
                    .clip(tooltipShape)
                    .background(ModdyColors.SurfaceElevated)
                    .border(1.dp, ModdyColors.BorderStrong, tooltipShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = tooltipText,
                    color = ModdyColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        delayMillis = 200,
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.CenterEnd,
            alignment = Alignment.CenterEnd,
            offset = DpOffset(10.dp, 0.dp),
        ),
        content = content,
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppSidebarItem(
    label: String,
    icon: ImageVector,
    iconsOnly: Boolean,
    selected: Boolean,
    trailingCount: Int? = null,
    onClick: () -> Unit,
) {
    val style = ModdyTheme.style
    var hovered by remember { mutableStateOf(false) }
    val itemShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)

    val hoverAlpha by animateFloatAsState(
        targetValue = if (!selected && hovered) 1f else 0f,
        animationSpec = tween(style.animMs(80)),
        label = "sidebar_item_alpha",
    )
    val bgColor = if (selected) {
        ModdyColors.Accent.copy(alpha = 0.14f)
    } else {
        ModdyColors.SurfaceHover.copy(alpha = hoverAlpha)
    }
    val fgColor by animateColorAsState(
        targetValue = when {
            selected -> ModdyColors.TextPrimary
            hovered -> ModdyColors.TextPrimary
            else -> ModdyColors.TextSecondary
        },
        animationSpec = tween(style.animMs(80)),
        label = "sidebar_item_fg",
    )

    SidebarTooltipWrapper(
        tooltipText = label,
        enabled = iconsOnly,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(itemShape)
                .background(bgColor)
                .onPointerEvent(PointerEventType.Enter) { hovered = true }
                .onPointerEvent(PointerEventType.Exit) { hovered = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            // Crisp #FF7719 active indicator bar aligned to the left edge in both expanded & icon-only modes
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = if (iconsOnly) 2.dp else 4.dp)
                        .width(3.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ModdyColors.Accent),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (iconsOnly) 6.dp else 14.dp,
                        end = if (iconsOnly) 6.dp else 10.dp,
                        top = if (style.compactMode) 7.5.dp else 10.dp,
                        bottom = if (style.compactMode) 7.5.dp else 10.dp,
                    ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) ModdyColors.AccentBright else fgColor,
                    modifier = Modifier.size(18.dp),
                )
                if (!iconsOnly) {
                    Text(
                        text = label,
                        color = fgColor,
                        fontSize = (13.5f * style.fontScale).sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (trailingCount != null) {
                        Text(
                            text = trailingCount.toString(),
                            color = ModdyColors.TextDim,
                            fontSize = (11f * style.fontScale).sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppSidebarDownloadsItem(
    selected: Boolean,
    iconsOnly: Boolean,
    downloadState: DownloadNotificationState,
    activeCount: Int,
    onClick: () -> Unit,
) {
    val style = ModdyTheme.style
    var hovered by remember { mutableStateOf(false) }
    val itemShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)
    val hoverAlpha by animateFloatAsState(
        targetValue = if (!selected && hovered) 1f else 0f,
        animationSpec = tween(style.animMs(80)),
        label = "sidebar_dl_alpha",
    )
    val bgColor = if (selected) {
        ModdyColors.Accent.copy(alpha = 0.14f)
    } else {
        ModdyColors.SurfaceHover.copy(alpha = hoverAlpha)
    }
    val percent = (downloadState.progress * 100).toInt().coerceIn(0, 100)

    SidebarTooltipWrapper(
        tooltipText = if (downloadState.isActive) "${tr("menu.downloads")} ($percent%)" else tr("menu.downloads"),
        enabled = iconsOnly,
    ) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(bgColor)
            .onPointerEvent(PointerEventType.Enter) { hovered = true }
            .onPointerEvent(PointerEventType.Exit) { hovered = false }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = if (iconsOnly) 2.dp else 4.dp)
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ModdyColors.Accent),
            )
        }
    Column(
        horizontalAlignment = if (iconsOnly) Alignment.CenterHorizontally else Alignment.Start,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (iconsOnly) 6.dp else 14.dp,
                end = if (iconsOnly) 6.dp else 10.dp,
                top = if (style.compactMode) 7.dp else 9.dp,
                bottom = if (style.compactMode) 7.dp else 9.dp,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box {
                Icon(
                    imageVector = ModdyIcons.Download,
                    contentDescription = tr("menu.downloads"),
                    tint = when {
                        downloadState.isActive || selected -> ModdyColors.AccentBright
                        hovered -> ModdyColors.TextPrimary
                        else -> ModdyColors.TextSecondary
                    },
                    modifier = Modifier.size(18.dp),
                )
                if (iconsOnly && activeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-2).dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ModdyColors.Accent),
                    )
                }
            }
            if (!iconsOnly) {
                Text(
                    text = tr("menu.downloads"),
                    color = if (selected || hovered || downloadState.isActive) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                    fontSize = (13.5f * style.fontScale).sp,
                    fontWeight = if (selected || downloadState.isActive) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (activeCount > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ModdyColors.Accent)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (downloadState.isActive) "$percent%" else activeCount.toString(),
                            color = contrastOn(ModdyColors.Accent),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (downloadState.isActive) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ModdyColors.Border),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(downloadState.progress.coerceIn(0.05f, 1f))
                        .clip(RoundedCornerShape(2.dp))
                        .background(ModdyColors.AccentBright),
                )
            }
        }
    }
    }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidebarQuickInstanceItem(
    instance: InstanceData,
    isCurrent: Boolean,
    iconsOnly: Boolean,
    navigationLocked: Boolean,
    onClick: () -> Unit,
) {
    val style = ModdyTheme.style
    val itemShape = RoundedCornerShape(10.dp)
    var hovered by remember(instance.id) { mutableStateOf(false) }
    val hoverAlpha by animateFloatAsState(
        targetValue = if (!isCurrent && hovered && !navigationLocked) 1f else 0f,
        animationSpec = tween(style.animMs(80)),
        label = "sidebar_inst_alpha",
    )
    val bgColor = if (isCurrent) {
        ModdyColors.Accent.copy(alpha = 0.14f)
    } else {
        ModdyColors.SurfaceHover.copy(alpha = hoverAlpha)
    }

    SidebarTooltipWrapper(
        tooltipText = "${instance.instanceName} (${instance.version})",
        enabled = iconsOnly,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(itemShape)
                .background(bgColor)
                .onPointerEvent(PointerEventType.Enter) { hovered = true }
                .onPointerEvent(PointerEventType.Exit) { hovered = false }
                .clickable(
                    enabled = !navigationLocked,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                .padding(horizontal = if (iconsOnly) 4.dp else 8.dp, vertical = 5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isCurrent) {
                            Modifier.border(2.dp, ModdyColors.Accent, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        },
                    )
                    .background(ModdyColors.PanelBg),
            ) {
                InstanceIconImage(
                    iconKey = instance.iconKey,
                    contentDescription = instance.instanceName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp),
                )
            }
            if (!iconsOnly) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = instance.instanceName,
                        color = if (isCurrent) ModdyColors.AccentBright else ModdyColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${instance.clientFilter.replaceFirstChar { it.uppercase() }} ${instance.version}",
                        color = ModdyColors.TextDim,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidebarNewInstanceItem(
    iconsOnly: Boolean,
    navigationLocked: Boolean,
    onClick: () -> Unit,
) {
    val style = ModdyTheme.style
    val addShape = RoundedCornerShape(10.dp)
    var hovered by remember { mutableStateOf(false) }
    val hoverAlpha by animateFloatAsState(
        targetValue = if (hovered && !navigationLocked) 1f else 0f,
        animationSpec = tween(style.animMs(80)),
        label = "sidebar_add_alpha",
    )
    val bgColor = ModdyColors.SurfaceHover.copy(alpha = hoverAlpha)

    SidebarTooltipWrapper(
        tooltipText = tr("playhub.new_instance"),
        enabled = iconsOnly,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(addShape)
                .background(bgColor)
                .onPointerEvent(PointerEventType.Enter) { hovered = true }
                .onPointerEvent(PointerEventType.Exit) { hovered = false }
                .clickable(
                    enabled = !navigationLocked,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                .padding(horizontal = if (iconsOnly) 4.dp else 8.dp, vertical = 5.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ModdyColors.PanelBg),
            ) {
                Icon(
                    imageVector = ModdyIcons.Add,
                    contentDescription = tr("playhub.new_instance"),
                    tint = ModdyColors.AccentBright,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (!iconsOnly) {
                Text(
                    text = tr("playhub.new_instance"),
                    color = if (hovered && !navigationLocked) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
