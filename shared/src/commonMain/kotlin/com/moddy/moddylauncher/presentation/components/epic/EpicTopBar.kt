package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr
import org.jetbrains.compose.resources.painterResource

/**
 * Epic Games Launcher-style slim top bar with draggable title zone,
 * global search bar (instances + Modrinth/CurseForge), Downloads live badge,
 * quick Account switcher dropdown, Settings shortcut, and native window controls.
 */
@Composable
fun EpicTopBar(
    globalQuery: String,
    onGlobalQueryChange: (String) -> Unit,
    onSubmitGlobalSearch: (String) -> Unit,
    matchingInstances: List<InstanceData>,
    onSelectInstance: (Int) -> Unit,
    activeDownloadCount: Int,
    onOpenDownloads: () -> Unit,
    accounts: List<MinecraftAccount>,
    activeAccount: MinecraftAccount?,
    fallbackUsername: String,
    onSwitchAccount: (String) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitApp: () -> Unit,
    canGoBack: Boolean = false,
    canGoForward: Boolean = false,
    onNavigateBack: () -> Unit = {},
    onNavigateForward: () -> Unit = {},
    breadcrumbs: List<String> = emptyList(),
    runningInstanceName: String? = null,
    onOpenRunningConsole: () -> Unit = {},
    navigationLocked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalWindowFrameController.current
    var accountMenuOpen by remember { mutableStateOf(false) }
    var searchMenuOpen by remember { mutableStateOf(false) }
    val searchShape = RoundedCornerShape(20.dp)
    val username = activeAccount?.username ?: fallbackUsername

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(L4DColors.Background)
            .padding(start = 14.dp, end = if (chrome.isCustomChrome) 0.dp else 14.dp),
    ) {
        // Modrinth-style Back / Forward Navigation Arrows + Breadcrumb Trail
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TopBarHistoryButton(
                label = "‹",
                enabled = !navigationLocked && canGoBack,
                onClick = onNavigateBack,
            )
            TopBarHistoryButton(
                label = "›",
                enabled = !navigationLocked && canGoForward,
                onClick = onNavigateForward,
            )
        }

        if (breadcrumbs.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                breadcrumbs.forEachIndexed { idx, crumb ->
                    if (idx > 0) {
                        Text(
                            text = ">",
                            color = L4DColors.TextDim,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val isLast = idx == breadcrumbs.lastIndex
                    Text(
                        text = crumb,
                        color = if (isLast) L4DColors.TextPrimary else L4DColors.TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
        }

        // Global Search Bar (compact)
        val searchFocusRequester = remember { FocusRequester() }
        var searchFieldFocused by remember { mutableStateOf(false) }
        val density = LocalDensity.current
        val popupOffsetY = remember(density) { with(density) { 40.dp.roundToPx() } }
        val showSearchPopup = !navigationLocked && searchMenuOpen && searchFieldFocused && globalQuery.isNotBlank()

        Box(modifier = Modifier.width(240.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(searchShape)
                    .background(L4DColors.SurfaceElevated.copy(alpha = if (navigationLocked) 0.5f else 1f))
                    .border(
                        width = 1.dp,
                        color = if (!navigationLocked && (searchFieldFocused || globalQuery.isNotBlank())) L4DColors.Accent else L4DColors.Border,
                        shape = searchShape,
                    )
                    .clickable(
                        enabled = !navigationLocked,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        searchFocusRequester.requestFocus()
                        if (globalQuery.isNotBlank()) searchMenuOpen = true
                    }
                    .padding(horizontal = 13.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Search,
                    contentDescription = tr("common.search"),
                    tint = if (!navigationLocked && searchFieldFocused) L4DColors.AccentBright else L4DColors.TextSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f),
                ) {
                    if (globalQuery.isEmpty()) {
                        Text(
                            text = tr("epic.global_search_placeholder"),
                            color = L4DColors.TextSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = globalQuery,
                        onValueChange = { next ->
                            if (!navigationLocked) {
                                onGlobalQueryChange(next)
                                searchMenuOpen = next.isNotBlank()
                            }
                        },
                        enabled = !navigationLocked,
                        singleLine = true,
                        cursorBrush = SolidColor(L4DColors.AccentBright),
                        textStyle = TextStyle(
                            color = L4DColors.TextPrimary,
                            fontSize = 12.5.sp,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (!navigationLocked) {
                                    searchMenuOpen = false
                                    onSubmitGlobalSearch(globalQuery)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .onFocusChanged { state ->
                                searchFieldFocused = state.isFocused
                                if (!state.isFocused) {
                                    searchMenuOpen = false
                                } else if (globalQuery.isNotBlank()) {
                                    searchMenuOpen = true
                                }
                            }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Escape) {
                                    searchMenuOpen = false
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                }
                if (globalQuery.isNotBlank()) {
                    Icon(
                        imageVector = L4DIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = L4DColors.TextSecondary,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable {
                                onGlobalQueryChange("")
                                searchMenuOpen = false
                                searchFocusRequester.requestFocus()
                            }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }

            // Non-focusable Popup prevents stealing keyboard focus from BasicTextField while typing
            if (showSearchPopup) {
                Popup(
                    alignment = Alignment.TopStart,
                    offset = IntOffset(0, popupOffsetY),
                    onDismissRequest = { searchMenuOpen = false },
                    properties = PopupProperties(focusable = false),
                ) {
                    val popupShape = RoundedCornerShape(10.dp)
                    Column(
                        modifier = Modifier
                            .width(340.dp)
                            .clip(popupShape)
                            .background(L4DColors.SurfaceElevated)
                            .border(1.dp, L4DColors.BorderStrong, popupShape)
                            .padding(vertical = 6.dp),
                    ) {
                        if (matchingInstances.isNotEmpty()) {
                            Text(
                                text = tr("epic.nav_library").uppercase(),
                                color = L4DColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            matchingInstances.take(4).forEach { inst ->
                                val itemInteraction = remember { MutableInteractionSource() }
                                val itemHovered by itemInteraction.collectIsHoveredAsState()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (itemHovered) L4DColors.SurfaceHover else Color.Transparent)
                                        .clickable(interactionSource = itemInteraction, indication = null) {
                                            searchMenuOpen = false
                                            onGlobalQueryChange("")
                                            onSelectInstance(inst.id)
                                        }
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    InstanceIconImage(
                                        iconKey = inst.iconKey,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = inst.instanceName,
                                            color = L4DColors.TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${inst.version} • ${inst.clientFilter}",
                                            color = L4DColors.TextSecondary,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = L4DColors.Border,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }

                        val storeInteraction = remember { MutableInteractionSource() }
                        val storeHovered by storeInteraction.collectIsHoveredAsState()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (storeHovered) L4DColors.SurfaceHover else Color.Transparent)
                                .clickable(interactionSource = storeInteraction, indication = null) {
                                    searchMenuOpen = false
                                    onSubmitGlobalSearch(globalQuery)
                                }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = L4DIcons.Explore,
                                contentDescription = null,
                                tint = L4DColors.AccentBright,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = tr("epic.search_store_action", globalQuery),
                                color = L4DColors.AccentBright,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Draggable flexible middle space (moves window smoothly)
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            chrome.draggableArea {
                Box(modifier = Modifier.fillMaxWidth().fillMaxHeight())
            }
        }

        // Right utility icons: Downloads (with live badge), Settings, Account Dropdown
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(end = 10.dp),
        ) {
            TopBarIconButton(
                icon = L4DIcons.Download,
                contentDescription = tr("menu.downloads"),
                badgeCount = activeDownloadCount,
                enabled = !navigationLocked,
                onClick = onOpenDownloads,
            )

            TopBarIconButton(
                icon = L4DIcons.Settings,
                contentDescription = tr("menu.settings"),
                enabled = !navigationLocked,
                onClick = onOpenSettings,
            )

            // Account Avatar Pill + Switcher Dropdown
            Box {
                val pillShape = RoundedCornerShape(18.dp)
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .clip(pillShape)
                        .background(if (!navigationLocked && (hovered || accountMenuOpen)) L4DColors.SurfaceHover else L4DColors.SurfaceElevated)
                        .border(1.dp, L4DColors.Border, pillShape)
                        .clickable(
                            enabled = !navigationLocked,
                            interactionSource = interaction,
                            indication = null,
                        ) {
                            accountMenuOpen = true
                        }
                        .pointerHoverIcon(if (navigationLocked) PointerIcon.Default else PointerIcon.Hand)
                        .padding(start = 4.dp, end = 10.dp),
                ) {
                    RemoteResourceLogo(
                        url = if (activeAccount?.isOfficial == true) activeAccount.avatarUrl else null,
                        fallbackLetter = username,
                        modifier = Modifier.size(26.dp).clip(CircleShape),
                    )
                    Text(
                        text = username,
                        color = L4DColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = L4DIcons.ChevronDown,
                        contentDescription = null,
                        tint = L4DColors.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }

                DropdownMenu(
                    expanded = !navigationLocked && accountMenuOpen,
                    onDismissRequest = { accountMenuOpen = false },
                    modifier = Modifier
                        .width(240.dp)
                        .background(L4DColors.SurfaceElevated)
                        .border(1.dp, L4DColors.BorderStrong),
                ) {
                    Text(
                        text = tr("accounts.title").uppercase(),
                        color = L4DColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    accounts.forEach { acc ->
                        val isCurrent = acc.id == activeAccount?.id
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    RemoteResourceLogo(
                                        url = if (acc.isOfficial) acc.avatarUrl else null,
                                        fallbackLetter = acc.username,
                                        modifier = Modifier.size(22.dp).clip(CircleShape),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.username,
                                            color = if (isCurrent) L4DColors.AccentBright else L4DColors.TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                    L4DBadge(
                                        text = if (acc.isOfficial) tr("common.official") else tr("common.offline"),
                                        accentColor = if (acc.isOfficial) L4DColors.StatusReady else L4DColors.TextSecondary,
                                    )
                                }
                            },
                            onClick = {
                                accountMenuOpen = false
                                if (!isCurrent) onSwitchAccount(acc.id)
                            },
                        )
                    }
                    HorizontalDivider(color = L4DColors.Border)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = tr("epic.manage_accounts"),
                                color = L4DColors.TextPrimary,
                                fontSize = 12.5.sp,
                            )
                        },
                        onClick = {
                            accountMenuOpen = false
                            onOpenAccounts()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = tr("menu.exit"),
                                color = L4DColors.DangerBright,
                                fontSize = 12.5.sp,
                            )
                        },
                        onClick = {
                            accountMenuOpen = false
                            onExitApp()
                        },
                    )
                }
            }
        }

        // Running Instances Status Pill (Modrinth-style)
        val runningPillShape = RoundedCornerShape(16.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .padding(end = 10.dp)
                .clip(runningPillShape)
                .background(L4DColors.SurfaceElevated)
                .border(
                    1.dp,
                    if (runningInstanceName != null) L4DColors.StatusReady.copy(alpha = 0.55f) else L4DColors.Border,
                    runningPillShape,
                )
                .clickable(enabled = runningInstanceName != null && !navigationLocked, onClick = onOpenRunningConsole)
                .pointerHoverIcon(if (runningInstanceName != null && !navigationLocked) PointerIcon.Hand else PointerIcon.Default)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (runningInstanceName != null) L4DColors.StatusReady else L4DColors.TextDim),
            )
            Text(
                text = if (runningInstanceName != null) {
                    tr("topbar.running_instance", runningInstanceName)
                } else {
                    tr("topbar.no_instances_running")
                },
                color = if (runningInstanceName != null) L4DColors.TextPrimary else L4DColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Integrated Desktop Window Controls (Minimize, Maximize/Restore, Close)
        if (chrome.isCustomChrome) {
            val (modeIcon, modeDescription) = when (chrome.displayMode) {
                WindowDisplayMode.WINDOWED -> L4DIcons.Maximize to "Maximize"
                WindowDisplayMode.MAXIMIZED -> L4DIcons.RestoreWindow to "Restore"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxHeight(),
            ) {
                WindowCaptionButton(
                    icon = L4DIcons.Minimize,
                    contentDescription = "Minimize",
                    isClose = false,
                    onClick = chrome.onMinimize,
                )
                WindowCaptionButton(
                    icon = modeIcon,
                    contentDescription = modeDescription,
                    isClose = false,
                    onClick = chrome.onCycleDisplayMode,
                )
                WindowCaptionButton(
                    icon = L4DIcons.Close,
                    contentDescription = tr("common.close"),
                    isClose = true,
                    onClick = chrome.onClose,
                )
            }
        }
    }
}

@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    badgeCount: Int = 0,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (enabled && hovered) L4DColors.SurfaceHover else Color.Transparent,
        animationSpec = tween(110),
        label = "topbar_icon_bg",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> L4DColors.TextDim
                hovered || badgeCount > 0 -> L4DColors.TextPrimary
                else -> L4DColors.TextSecondary
            },
            modifier = Modifier.size(17.dp),
        )
        if (badgeCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(L4DColors.Accent)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = badgeCount.coerceAtMost(9).toString(),
                    color = contrastOn(L4DColors.Accent),
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TopBarHistoryButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(shape)
            .background(if (enabled && hovered) L4DColors.SurfaceElevated else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
    ) {
        Text(
            text = label,
            color = if (enabled) L4DColors.TextPrimary else L4DColors.TextDim.copy(alpha = 0.45f),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun WindowCaptionButton(
    icon: ImageVector,
    contentDescription: String,
    isClose: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = when {
            hovered && isClose -> L4DColors.Danger
            hovered -> L4DColors.SurfaceHover
            else -> Color.Transparent
        },
        animationSpec = tween(100),
        label = "caption_bg",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (hovered && isClose) Color.White else if (hovered) L4DColors.TextPrimary else L4DColors.TextSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}
