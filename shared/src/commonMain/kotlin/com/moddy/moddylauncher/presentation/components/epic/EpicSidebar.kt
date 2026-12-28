package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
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
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr

enum class EpicNavSection {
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
@Composable
fun EpicSidebar(
    activeSection: EpicNavSection,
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
    val style = L4DTheme.style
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
            .background(L4DColors.PanelBg)
            .padding(horizontal = hPad, vertical = vPad),
    ) {
        // Brand Header (draggable in custom window frame)
        chrome.draggableArea {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(style.buttonCornerRadiusDp.dp))
                    .clickable(enabled = !navigationLocked, onClick = guard(onSelectDiscover))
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
                        .border(1.dp, L4DColors.BorderStrong, logoShape)
                        .background(L4DColors.InputBg),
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
                            color = L4DColors.TextPrimary,
                            fontSize = (16f * style.fontScale).sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                        )
                        Text(
                            text = if (navigationLocked) "CONSOLE ACTIVE" else tr("app.brand_sub"),
                            color = L4DColors.AccentBright,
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
        EpicSidebarItem(
            label = tr("epic.nav_library"),
            icon = L4DIcons.Home,
            iconsOnly = iconsOnly,
            trailingCount = instanceCount.takeIf { it > 0 && !iconsOnly },
            selected = activeSection == EpicNavSection.DISCOVER || activeSection == EpicNavSection.LIBRARY,
            onClick = guard(onSelectLibrary),
        )
        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))
        EpicSidebarItem(
            label = tr("epic.nav_browse"),
            icon = L4DIcons.Explore,
            iconsOnly = iconsOnly,
            selected = activeSection == EpicNavSection.BROWSE,
            onClick = guard(onSelectBrowse),
        )
        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))
        EpicSidebarItem(
            label = tr("menu.skins"),
            icon = L4DIcons.Skin,
            iconsOnly = iconsOnly,
            selected = activeSection == EpicNavSection.SKINS,
            onClick = guard(onSelectSkins),
        )
        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))
        EpicSidebarItem(
            label = tr("screenshots.title"),
            icon = L4DIcons.Screenshot,
            iconsOnly = iconsOnly,
            selected = activeSection == EpicNavSection.SCREENSHOTS,
            onClick = guard(onSelectScreenshots),
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = if (style.showBorders) L4DColors.Border else L4DColors.SurfaceElevated, thickness = 1.dp)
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
                    color = L4DColors.TextDim,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            quickInstances.take(10).forEach { inst ->
                val isCurrent = activeInstanceId == inst.id
                SidebarTooltipWrapper(
                    tooltipText = "${inst.instanceName} (${inst.version})",
                    enabled = iconsOnly,
                ) {
                    val itemShape = RoundedCornerShape(10.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(if (isCurrent) L4DColors.SurfaceElevated else Color.Transparent)
                            .clickable(enabled = !navigationLocked, onClick = guard { onSelectQuickInstance(inst.id) })
                            .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                            .padding(horizontal = if (iconsOnly) 4.dp else 8.dp, vertical = 5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) L4DColors.Accent else L4DColors.Border,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .background(L4DColors.InputBg),
                        ) {
                            InstanceIconImage(
                                iconKey = inst.iconKey,
                                contentDescription = inst.instanceName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        if (!iconsOnly) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = inst.instanceName,
                                    color = if (isCurrent) L4DColors.AccentBright else L4DColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${inst.clientFilter.replaceFirstChar { it.uppercase() }} ${inst.version}",
                                    color = L4DColors.TextDim,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // "+" Create New Instance quick button
            SidebarTooltipWrapper(
                tooltipText = tr("playhub.new_instance"),
                enabled = iconsOnly,
            ) {
                val addShape = RoundedCornerShape(8.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (iconsOnly) Arrangement.Center else Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(addShape)
                        .clickable(enabled = !navigationLocked, onClick = guard(onCreateNewInstance))
                        .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                        .padding(horizontal = if (iconsOnly) 4.dp else 8.dp, vertical = 5.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(addShape)
                            .background(L4DColors.SurfaceElevated)
                            .border(1.dp, L4DColors.BorderStrong, addShape),
                    ) {
                        Icon(
                            imageVector = L4DIcons.Add,
                            contentDescription = tr("playhub.new_instance"),
                            tint = L4DColors.AccentBright,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (!iconsOnly) {
                        Text(
                            text = tr("playhub.new_instance"),
                            color = L4DColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Bottom Utility Section: Downloads, Settings, Active Account
        HorizontalDivider(color = if (style.showBorders) L4DColors.Border else L4DColors.SurfaceElevated, thickness = 1.dp)
        Spacer(Modifier.height(if (style.compactMode) 8.dp else 10.dp))

        EpicSidebarDownloadsItem(
            selected = activeSection == EpicNavSection.DOWNLOADS,
            iconsOnly = iconsOnly,
            downloadState = downloadState,
            activeCount = activeDownloadCount,
            onClick = guard(onSelectDownloads),
        )

        Spacer(Modifier.height(if (style.compactMode) 2.dp else 4.dp))

        EpicSidebarItem(
            label = tr("menu.settings"),
            icon = L4DIcons.Settings,
            iconsOnly = iconsOnly,
            selected = activeSection == EpicNavSection.SETTINGS,
            onClick = guard(onSelectSettings),
        )

        Spacer(Modifier.height(if (style.compactMode) 8.dp else 10.dp))

        // Compact Active Account Tile (with tooltip when collapsed to icon-only rail)
        val accountShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)
        val interaction = remember { MutableInteractionSource() }
        val hovered by interaction.collectIsHoveredAsState()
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
                .background(
                    when {
                        activeSection == EpicNavSection.ACCOUNTS -> L4DColors.SurfaceElevated
                        hovered -> L4DColors.SurfaceHover
                        else -> L4DColors.InputBg
                    },
                )
                .then(
                    if (style.showBorders || activeSection == EpicNavSection.ACCOUNTS) {
                        Modifier.border(
                            width = style.borderWidthDp.coerceAtLeast(1f).dp,
                            color = if (activeSection == EpicNavSection.ACCOUNTS) L4DColors.Accent else L4DColors.Border,
                            shape = accountShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .clickable(
                    enabled = !navigationLocked,
                    interactionSource = interaction,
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
                        color = L4DColors.TextPrimary,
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
                                .background(if (isOfficial) L4DColors.StatusReady else L4DColors.TextSecondary),
                        )
                        Text(
                            text = if (isOfficial) tr("common.official") else tr("common.offline"),
                            color = L4DColors.TextSecondary,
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
                    .background(L4DColors.SurfaceElevated)
                    .border(1.dp, L4DColors.BorderStrong, tooltipShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = tooltipText,
                    color = L4DColors.TextPrimary,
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

@Composable
private fun EpicSidebarItem(
    label: String,
    icon: ImageVector,
    iconsOnly: Boolean,
    selected: Boolean,
    trailingCount: Int? = null,
    onClick: () -> Unit,
) {
    val style = L4DTheme.style
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val itemShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)

    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> L4DColors.SurfaceElevated
            hovered -> L4DColors.SurfaceHover.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(style.animMs(110)),
        label = "epic_side_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            selected -> L4DColors.TextPrimary
            hovered -> L4DColors.TextPrimary
            else -> L4DColors.TextSecondary
        },
        animationSpec = tween(style.animMs(110)),
        label = "epic_side_fg",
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
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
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
                        .background(L4DColors.Accent),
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
                    tint = if (selected) L4DColors.AccentBright else fgColor,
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
                            color = L4DColors.TextDim,
                            fontSize = (11f * style.fontScale).sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpicSidebarDownloadsItem(
    selected: Boolean,
    iconsOnly: Boolean,
    downloadState: DownloadNotificationState,
    activeCount: Int,
    onClick: () -> Unit,
) {
    val style = L4DTheme.style
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val itemShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(4f, 12f).dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> L4DColors.SurfaceElevated
            hovered -> L4DColors.SurfaceHover.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(style.animMs(110)),
        label = "epic_dl_bg",
    )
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
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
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
                    .background(L4DColors.Accent),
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
                    imageVector = L4DIcons.Download,
                    contentDescription = tr("menu.downloads"),
                    tint = if (downloadState.isActive || selected) L4DColors.AccentBright else L4DColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
                if (iconsOnly && activeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-2).dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(L4DColors.Accent),
                    )
                }
            }
            if (!iconsOnly) {
                Text(
                    text = tr("menu.downloads"),
                    color = if (selected || hovered || downloadState.isActive) L4DColors.TextPrimary else L4DColors.TextSecondary,
                    fontSize = (13.5f * style.fontScale).sp,
                    fontWeight = if (selected || downloadState.isActive) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (activeCount > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(L4DColors.Accent)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (downloadState.isActive) "$percent%" else activeCount.toString(),
                            color = contrastOn(L4DColors.Accent),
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
                    .background(L4DColors.Border),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(downloadState.progress.coerceIn(0.05f, 1f))
                        .clip(RoundedCornerShape(2.dp))
                        .background(L4DColors.AccentBright),
                )
            }
        }
    }
    }
    }
}
