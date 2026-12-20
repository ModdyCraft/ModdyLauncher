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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource

enum class EpicNavSection {
    DISCOVER,
    LIBRARY,
    BROWSE,
    DOWNLOADS,
    SETTINGS,
    ACCOUNTS,
}

/**
 * Persistent left navigation rail modeled after the Epic Games Launcher:
 * - Brand mark header (draggable window handle in custom-chrome mode)
 * - Primary destinations: Discover, Library, Browse
 * - Bottom utility rail: Downloads (with live mini progress bar), Settings, Active Account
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
    onSelectDownloads: () -> Unit,
    onSelectSettings: () -> Unit,
    onSelectAccounts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalWindowFrameController.current
    val username = activeAccount?.username ?: fallbackUsername

    Column(
        modifier = modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(L4DColors.PanelBg)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        // Brand Header (draggable in custom window frame)
        chrome.draggableArea {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSelectDiscover)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                val logoShape = RoundedCornerShape(7.dp)
                Image(
                    painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                    contentDescription = "ModdyLauncher",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(logoShape)
                        .border(1.dp, L4DColors.BorderStrong, logoShape),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = tr("app.brand"),
                        color = L4DColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = tr("app.brand_sub"),
                        color = L4DColors.AccentBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Primary Epic Navigation
        EpicSidebarItem(
            label = tr("epic.nav_discover"),
            icon = L4DIcons.Home,
            selected = activeSection == EpicNavSection.DISCOVER,
            onClick = onSelectDiscover,
        )
        Spacer(Modifier.height(4.dp))
        EpicSidebarItem(
            label = tr("epic.nav_library"),
            icon = L4DIcons.Library,
            trailingCount = instanceCount.takeIf { it > 0 },
            selected = activeSection == EpicNavSection.LIBRARY,
            onClick = onSelectLibrary,
        )
        Spacer(Modifier.height(4.dp))
        EpicSidebarItem(
            label = tr("epic.nav_browse"),
            icon = L4DIcons.Explore,
            selected = activeSection == EpicNavSection.BROWSE,
            onClick = onSelectBrowse,
        )

        Spacer(Modifier.weight(1f))

        // Bottom Utility Section: Downloads (with live mini progress bar), Settings, Active Account
        HorizontalDivider(color = L4DColors.Border, thickness = 1.dp)
        Spacer(Modifier.height(10.dp))

        EpicSidebarDownloadsItem(
            selected = activeSection == EpicNavSection.DOWNLOADS,
            downloadState = downloadState,
            activeCount = activeDownloadCount,
            onClick = onSelectDownloads,
        )

        Spacer(Modifier.height(4.dp))

        EpicSidebarItem(
            label = tr("menu.settings"),
            icon = L4DIcons.Settings,
            selected = activeSection == EpicNavSection.SETTINGS,
            onClick = onSelectSettings,
        )

        Spacer(Modifier.height(10.dp))

        // Compact Active Account Tile
        val accountShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)
        val interaction = remember { MutableInteractionSource() }
        val hovered by interaction.collectIsHoveredAsState()
        val isOfficial = activeAccount?.isOfficial == true
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                .border(
                    width = 1.dp,
                    color = if (activeSection == EpicNavSection.ACCOUNTS) L4DColors.Accent else L4DColors.Border,
                    shape = accountShape,
                )
                .clickable(interactionSource = interaction, indication = null, onClick = onSelectAccounts)
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            RemoteResourceLogo(
                url = if (isOfficial) activeAccount.avatarUrl else null,
                fallbackLetter = username,
                modifier = Modifier.size(30.dp).clip(CircleShape),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = username,
                    color = L4DColors.TextPrimary,
                    fontSize = 12.5.sp,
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
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun EpicSidebarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    trailingCount: Int? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val itemShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)

    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> L4DColors.SurfaceElevated
            hovered -> L4DColors.SurfaceHover.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(110),
        label = "epic_side_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            selected -> L4DColors.TextPrimary
            hovered -> L4DColors.TextPrimary
            else -> L4DColors.TextSecondary
        },
        animationSpec = tween(110),
        label = "epic_side_fg",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) L4DColors.Accent else Color.Transparent),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) L4DColors.AccentBright else fgColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            color = fgColor,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingCount != null) {
            Text(
                text = trailingCount.toString(),
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun EpicSidebarDownloadsItem(
    selected: Boolean,
    downloadState: DownloadNotificationState,
    activeCount: Int,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val itemShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> L4DColors.SurfaceElevated
            hovered -> L4DColors.SurfaceHover.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(110),
        label = "epic_dl_bg",
    )
    val percent = (downloadState.progress * 100).toInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (selected) L4DColors.Accent else Color.Transparent),
            )
            Icon(
                imageVector = L4DIcons.Download,
                contentDescription = null,
                tint = if (downloadState.isActive || selected) L4DColors.AccentBright else L4DColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = tr("menu.downloads"),
                color = if (selected || hovered || downloadState.isActive) L4DColors.TextPrimary else L4DColors.TextSecondary,
                fontSize = 13.5.sp,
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

        if (downloadState.isActive) {
            Spacer(Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp)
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
