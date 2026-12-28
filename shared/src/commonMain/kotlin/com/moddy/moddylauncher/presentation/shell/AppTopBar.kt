package com.moddy.moddylauncher.presentation.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.tr

/**
 * Minimal Modrinth-style top bar:
 * Back/Forward history arrows + Breadcrumb trail on the left,
 * draggable window zone in the center, subtle running-instances status pill,
 * and native window controls on the right.
 */
@Composable
fun AppTopBar(
    @Suppress("UNUSED_PARAMETER") globalQuery: String,
    @Suppress("UNUSED_PARAMETER") onGlobalQueryChange: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSubmitGlobalSearch: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") matchingInstances: List<InstanceData>,
    @Suppress("UNUSED_PARAMETER") onSelectInstance: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") activeDownloadCount: Int,
    @Suppress("UNUSED_PARAMETER") onOpenDownloads: () -> Unit,
    @Suppress("UNUSED_PARAMETER") accounts: List<MinecraftAccount>,
    @Suppress("UNUSED_PARAMETER") activeAccount: MinecraftAccount?,
    @Suppress("UNUSED_PARAMETER") fallbackUsername: String,
    @Suppress("UNUSED_PARAMETER") onSwitchAccount: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenAccounts: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onExitApp: () -> Unit,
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

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(ModdyColors.Background)
            .padding(start = 16.dp, end = if (chrome.isCustomChrome) 0.dp else 16.dp),
    ) {
        // Back / Forward History Navigation Arrows
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TopBarHistoryButton(
                icon = ModdyIcons.ChevronLeft,
                contentDescription = tr("common.previous"),
                enabled = !navigationLocked && canGoBack,
                onClick = onNavigateBack,
            )
            TopBarHistoryButton(
                icon = ModdyIcons.ChevronRight,
                contentDescription = tr("common.next"),
                enabled = !navigationLocked && canGoForward,
                onClick = onNavigateForward,
            )
        }

        // Clean Breadcrumb Trail
        if (breadcrumbs.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                breadcrumbs.forEachIndexed { idx, crumb ->
                    if (idx > 0) {
                        Icon(
                            imageVector = ModdyIcons.ChevronRight,
                            contentDescription = null,
                            tint = ModdyColors.TextDim,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    val isLast = idx == breadcrumbs.lastIndex
                    Text(
                        text = crumb,
                        color = if (isLast) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Draggable Window Spacer
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            chrome.draggableArea {
                Box(modifier = Modifier.fillMaxWidth().fillMaxHeight())
            }
        }

        // Subtle Running Instances Status Pill
        val runningPillShape = RoundedCornerShape(16.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .padding(end = 10.dp)
                .clip(runningPillShape)
                .background(ModdyColors.PanelBg)
                .clickable(enabled = runningInstanceName != null && !navigationLocked, onClick = onOpenRunningConsole)
                .pointerHoverIcon(if (runningInstanceName != null && !navigationLocked) PointerIcon.Hand else PointerIcon.Default)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (runningInstanceName != null) ModdyColors.Accent else ModdyColors.TextDim),
            )
            Text(
                text = if (runningInstanceName != null) {
                    tr("topbar.running_instance", runningInstanceName)
                } else {
                    tr("topbar.no_instances_running")
                },
                color = if (runningInstanceName != null) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Native-Style Desktop Window Controls
        if (chrome.isCustomChrome) {
            val (modeIcon, modeDescription) = when (chrome.displayMode) {
                WindowDisplayMode.WINDOWED -> ModdyIcons.Maximize to "Maximize"
                WindowDisplayMode.MAXIMIZED -> ModdyIcons.RestoreWindow to "Restore"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxHeight(),
            ) {
                WindowCaptionButton(
                    icon = ModdyIcons.Minimize,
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
                    icon = ModdyIcons.Close,
                    contentDescription = tr("common.close"),
                    isClose = true,
                    onClick = chrome.onClose,
                )
            }
        }
    }
}

@Composable
private fun TopBarHistoryButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(shape)
            .background(if (enabled && hovered) ModdyColors.SurfaceHover else Color.Transparent)
            .hoverable(interactionSource = interaction, enabled = enabled)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) ModdyColors.TextPrimary else ModdyColors.TextDim.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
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
    val bg = when {
        hovered && isClose -> Color(0xFFE81123)
        hovered -> ModdyColors.SurfaceHover
        else -> Color.Transparent
    }
    val fg = when {
        hovered && isClose -> Color.White
        hovered -> ModdyColors.TextPrimary
        else -> ModdyColors.TextSecondary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .background(bg)
            .hoverable(interactionSource = interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
    }
}
