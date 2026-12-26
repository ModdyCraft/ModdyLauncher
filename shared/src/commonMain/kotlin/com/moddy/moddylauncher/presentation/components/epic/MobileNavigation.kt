package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr

/**
 * Compact mobile top app bar with 48dp touch targets, safe-area status bar padding,
 * drawer menu toggle, expandable search field, downloads badge, and account avatar.
 */
@Composable
fun MobileTopBar(
    activeSection: EpicNavSection,
    globalQuery: String,
    onGlobalQueryChange: (String) -> Unit,
    onSubmitGlobalSearch: (String) -> Unit,
    activeDownloadCount: Int,
    activeAccount: MinecraftAccount?,
    fallbackUsername: String,
    navigationLocked: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAccounts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchExpanded by remember { mutableStateOf(false) }
    val username = activeAccount?.username ?: fallbackUsername
    val isOfficial = activeAccount?.isOfficial == true

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(L4DColors.PanelBg)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
    ) {
        // Drawer Menu Button (48dp touch target)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !navigationLocked, onClick = onOpenDrawer),
        ) {
            Icon(
                imageVector = L4DIcons.Menu,
                contentDescription = "Menu",
                tint = L4DColors.TextPrimary,
                modifier = Modifier.size(22.dp),
            )
        }

        if (searchExpanded) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Accent, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Search,
                    contentDescription = null,
                    tint = L4DColors.AccentBright,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (globalQuery.isEmpty()) {
                        Text(
                            text = tr("epic.global_search_placeholder"),
                            color = L4DColors.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = globalQuery,
                        onValueChange = onGlobalQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(L4DColors.AccentBright),
                        textStyle = TextStyle(color = L4DColors.TextPrimary, fontSize = 13.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                onSubmitGlobalSearch(globalQuery)
                                searchExpanded = false
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Icon(
                    imageVector = L4DIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            if (globalQuery.isNotBlank()) {
                                onGlobalQueryChange("")
                            } else {
                                searchExpanded = false
                            }
                        },
                )
            }
        } else {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("app.brand"),
                    color = L4DColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                )
                Text(
                    text = sectionTitle(activeSection),
                    color = L4DColors.AccentBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Search Icon Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !navigationLocked) { searchExpanded = true },
            ) {
                Icon(
                    imageVector = L4DIcons.Search,
                    contentDescription = tr("common.search"),
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Downloads Badge Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !navigationLocked, onClick = onOpenDownloads),
            ) {
                Icon(
                    imageVector = L4DIcons.Download,
                    contentDescription = tr("menu.downloads"),
                    tint = if (activeDownloadCount > 0) L4DColors.AccentBright else L4DColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
                if (activeDownloadCount > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .clip(CircleShape)
                            .background(L4DColors.Accent)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = activeDownloadCount.toString(),
                            color = contrastOn(L4DColors.Accent),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Account Avatar Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !navigationLocked, onClick = onOpenAccounts),
            ) {
                RemoteResourceLogo(
                    url = if (isOfficial) activeAccount.avatarUrl else null,
                    fallbackLetter = username,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(
                            width = 1.dp,
                            color = if (isOfficial) L4DColors.StatusReady else L4DColors.BorderStrong,
                            shape = CircleShape,
                        ),
                )
            }
        }
    }
}

/**
 * Compact mobile bottom navigation bar respecting system navigation bar insets
 * with 5 primary touch destinations.
 */
@Composable
fun MobileBottomNavigationBar(
    activeSection: EpicNavSection,
    instanceCount: Int,
    navigationLocked: Boolean,
    onSelectDiscover: () -> Unit,
    onSelectLibrary: () -> Unit,
    onSelectBrowse: () -> Unit,
    onSelectSkins: () -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moreActive = activeSection in setOf(
        EpicNavSection.STATISTICS,
        EpicNavSection.DOWNLOADS,
        EpicNavSection.SETTINGS,
        EpicNavSection.ABOUT,
        EpicNavSection.ACCOUNTS,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(L4DColors.PanelBg),
    ) {
        HorizontalDivider(color = L4DColors.Border, thickness = 1.dp)
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(66.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            MobileBottomNavItem(
                label = tr("epic.nav_discover"),
                icon = L4DIcons.Home,
                selected = activeSection == EpicNavSection.DISCOVER,
                enabled = !navigationLocked,
                onClick = onSelectDiscover,
                modifier = Modifier.weight(1f),
            )
            MobileBottomNavItem(
                label = tr("epic.nav_library"),
                icon = L4DIcons.Library,
                selected = activeSection == EpicNavSection.LIBRARY,
                badgeCount = instanceCount.takeIf { it > 0 },
                enabled = !navigationLocked,
                onClick = onSelectLibrary,
                modifier = Modifier.weight(1f),
            )
            MobileBottomNavItem(
                label = tr("epic.nav_browse"),
                icon = L4DIcons.Explore,
                selected = activeSection == EpicNavSection.BROWSE,
                enabled = !navigationLocked,
                onClick = onSelectBrowse,
                modifier = Modifier.weight(1f),
            )
            MobileBottomNavItem(
                label = tr("menu.skins"),
                icon = L4DIcons.Skin,
                selected = activeSection == EpicNavSection.SKINS,
                enabled = !navigationLocked,
                onClick = onSelectSkins,
                modifier = Modifier.weight(1f),
            )
            MobileBottomNavItem(
                label = tr("mobile.nav_more"),
                icon = L4DIcons.Menu,
                selected = moreActive,
                enabled = !navigationLocked,
                onClick = onOpenMore,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MobileBottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    badgeCount: Int? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) L4DColors.Accent.copy(alpha = 0.24f) else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) L4DColors.AccentBright else L4DColors.TextSecondary,
                    modifier = Modifier.size(21.dp),
                )
            }
            if (badgeCount != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(L4DColors.Accent)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = contrastOn(L4DColors.Accent),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (selected) L4DColors.TextPrimary else L4DColors.TextSecondary,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            softWrap = false,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Collapsible mobile navigation drawer providing access to all launcher sections
 * (including Statistics, Downloads, Settings, About, Accounts) with generous touch targets.
 */
@Composable
fun MobileDrawerSheetContent(
    activeSection: EpicNavSection,
    instanceCount: Int,
    downloadState: DownloadNotificationState,
    activeDownloadCount: Int,
    activeAccount: MinecraftAccount?,
    fallbackUsername: String,
    onSelectDiscover: () -> Unit,
    onSelectLibrary: () -> Unit,
    onSelectBrowse: () -> Unit,
    onSelectSkins: () -> Unit,
    onSelectStatistics: () -> Unit,
    onSelectDownloads: () -> Unit,
    onSelectSettings: () -> Unit,
    onSelectAbout: () -> Unit,
    onSelectAccounts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = L4DTheme.style
    val username = activeAccount?.username ?: fallbackUsername
    val isOfficial = activeAccount?.isOfficial == true
    val shape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceIn(6f, 12f).dp)

    Column(
        modifier = modifier
            .width(288.dp)
            .fillMaxHeight()
            .background(L4DColors.PanelBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        // Brand Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(shape)
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.BorderStrong, shape),
            ) {
                TrackingSkinHead(sizeDp = 30, modifier = Modifier.clip(RoundedCornerShape(4.dp)))
            }
            Column {
                Text(
                    text = tr("app.brand"),
                    color = L4DColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "v${AppConfig.APP_VERSION} • ANDROID",
                    color = L4DColors.AccentBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        // Active Account Card
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (activeSection == EpicNavSection.ACCOUNTS) L4DColors.SurfaceElevated else L4DColors.InputBg)
                .border(
                    1.dp,
                    if (activeSection == EpicNavSection.ACCOUNTS) L4DColors.Accent else L4DColors.Border,
                    shape,
                )
                .clickable(onClick = onSelectAccounts)
                .padding(12.dp),
        ) {
            RemoteResourceLogo(
                url = if (isOfficial) activeAccount.avatarUrl else null,
                fallbackLetter = username,
                modifier = Modifier.size(34.dp).clip(CircleShape),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = username,
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isOfficial) tr("common.official") else tr("common.offline"),
                    color = if (isOfficial) L4DColors.StatusReady else L4DColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = L4DColors.Border)
        Spacer(Modifier.height(10.dp))

        Text(
            text = tr("mobile.navigation_section").uppercase(),
            color = L4DColors.TextDim,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        MobileDrawerNavItem(tr("epic.nav_discover"), L4DIcons.Home, activeSection == EpicNavSection.DISCOVER, onClick = onSelectDiscover)
        MobileDrawerNavItem(
            tr("epic.nav_library"),
            L4DIcons.Library,
            activeSection == EpicNavSection.LIBRARY,
            trailing = instanceCount.takeIf { it > 0 }?.toString(),
            onClick = onSelectLibrary,
        )
        MobileDrawerNavItem(tr("epic.nav_browse"), L4DIcons.Explore, activeSection == EpicNavSection.BROWSE, onClick = onSelectBrowse)
        MobileDrawerNavItem(tr("menu.skins"), L4DIcons.Skin, activeSection == EpicNavSection.SKINS, onClick = onSelectSkins)
        MobileDrawerNavItem(tr("menu.statistics"), L4DIcons.BarChart, activeSection == EpicNavSection.STATISTICS, onClick = onSelectStatistics)

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = L4DColors.Border)
        Spacer(Modifier.height(10.dp))

        Text(
            text = tr("mobile.tools_section").uppercase(),
            color = L4DColors.TextDim,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        val dlBadge = when {
            downloadState.isActive -> "${(downloadState.progress * 100).toInt()}%"
            activeDownloadCount > 0 -> activeDownloadCount.toString()
            else -> null
        }
        MobileDrawerNavItem(tr("menu.downloads"), L4DIcons.Download, activeSection == EpicNavSection.DOWNLOADS, trailing = dlBadge, onClick = onSelectDownloads)
        MobileDrawerNavItem(tr("menu.settings"), L4DIcons.Settings, activeSection == EpicNavSection.SETTINGS, onClick = onSelectSettings)
        MobileDrawerNavItem(tr("menu.about"), L4DIcons.Info, activeSection == EpicNavSection.ABOUT, onClick = onSelectAbout)
    }
}

@Composable
private fun MobileDrawerNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) L4DColors.SurfaceElevated else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) L4DColors.AccentBright else L4DColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = if (selected) L4DColors.TextPrimary else L4DColors.TextSecondary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            softWrap = false,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = L4DColors.AccentBright,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun sectionTitle(section: EpicNavSection): String = when (section) {
    EpicNavSection.DISCOVER -> tr("epic.nav_discover")
    EpicNavSection.LIBRARY -> tr("epic.nav_library")
    EpicNavSection.BROWSE -> tr("epic.nav_browse")
    EpicNavSection.SKINS -> tr("menu.skins")
    EpicNavSection.STATISTICS -> tr("menu.statistics")
    EpicNavSection.DOWNLOADS -> tr("menu.downloads")
    EpicNavSection.SETTINGS -> tr("menu.settings")
    EpicNavSection.ABOUT -> tr("menu.about")
    EpicNavSection.ACCOUNTS -> tr("accounts.title")
}
