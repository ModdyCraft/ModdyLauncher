package com.moddy.moddylauncher.presentation.mods

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyHtmlWebView
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

private enum class ProjectDetailTab {
    DESCRIPTION,
    VERSIONS,
    LINKS,
}

/**
 * Full-page in-app Project Detail view rendered directly on the #16181C canvas
 * (never a popup modal or external window). Integrates cleanly with top-bar
 * breadcrumbs and Back/Forward history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailPage(
    mod: ModSearchItem,
    isAlreadyInstalled: Boolean = false,
    allowReinstall: Boolean = false,
    isInstalling: Boolean = false,
    onInstall: (ModSearchItem) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: ModDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(mod.id, mod.platform) {
        viewModel.load(mod)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.clear() }
    }

    val uiState by viewModel.uiState.collectAsState()
    val detail = uiState.detail
    var activeTab by remember(mod.id) { mutableStateOf(ProjectDetailTab.DESCRIPTION) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ModdyColors.Background)
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        // Header: Icon, Title, Author, Summary, Metadata, Primary #FF7719 Install button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).padding(end = 16.dp),
            ) {
                RemoteResourceLogo(
                    url = detail?.iconUrl ?: mod.iconUrl,
                    fallbackLetter = detail?.title ?: mod.title,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = detail?.title ?: mod.title,
                        color = ModdyColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val authorText = (detail?.author ?: mod.author).takeIf { it.isNotBlank() }
                    val downloadsCount = detail?.downloads ?: mod.downloads
                    val formattedDl = when {
                        downloadsCount >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", downloadsCount / 1_000_000.0)
                        downloadsCount >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", downloadsCount / 1_000.0)
                        else -> downloadsCount.toString()
                    }
                    val meta = buildString {
                        if (authorText != null) append("by $authorText  \u2022  ")
                        append("$formattedDl downloads")
                        append("  \u2022  ${mod.platform.displayName}")
                        if (!detail?.license.isNullOrBlank()) {
                            append("  \u2022  ${detail.license}")
                        }
                    }
                    Text(
                        text = meta,
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val summary = detail?.summary?.ifBlank { mod.description } ?: mod.description
                    if (summary.isNotBlank()) {
                        Text(
                            text = summary,
                            color = ModdyColors.TextSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onBack != null) {
                    ModdyButton(
                        text = tr("common.back"),
                        icon = ModdyIcons.ArrowBack,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onBack,
                    )
                }
                ModdyButton(
                    text = when {
                        isInstalling -> tr("common.installing")
                        isAlreadyInstalled && allowReinstall -> "${tr("common.installed")} / ${tr("common.install")}"
                        isAlreadyInstalled -> tr("common.installed")
                        else -> tr("common.install")
                    },
                    icon = if (isAlreadyInstalled && !allowReinstall) ModdyIcons.Check else ModdyIcons.Download,
                    variant = if (isAlreadyInstalled && !allowReinstall) ModdyButtonVariant.Secondary else ModdyButtonVariant.Primary,
                    enabled = !isInstalling && (!isAlreadyInstalled || allowReinstall),
                    onClick = { onInstall(mod) },
                )
            }
        }

        // Subtle tags row (loaders + categories)
        val loaders = detail?.loaders.orEmpty()
        val categories = detail?.categories?.ifEmpty { mod.categories } ?: mod.categories
        if (loaders.isNotEmpty() || categories.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                loaders.forEach { loader ->
                    ModdyBadge(text = loader, accentColor = ModdyColors.Accent)
                }
                categories.take(6).forEach { cat ->
                    ModdyBadge(text = cat, accentColor = ModdyColors.TextSecondary)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Clean horizontal tabs: Description | Versions | Links
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                ProjectDetailTab.DESCRIPTION to tr("project.tab_description"),
                ProjectDetailTab.VERSIONS to tr("project.tab_versions"),
                ProjectDetailTab.LINKS to tr("project.tab_links"),
            ).forEach { (tab, label) ->
                val active = activeTab == tab
                val tabShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .clip(tabShape)
                        .background(
                            if (active) ModdyColors.Accent.copy(alpha = 0.16f) else Color.Transparent,
                        )
                        .clickable { activeTab = tab }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = label,
                        color = if (active) ModdyColors.Accent else ModdyColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (uiState.loading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.PanelBg,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
        }

        Spacer(Modifier.height(14.dp))

        // Tab Body directly on #16181C canvas
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                uiState.error != null && detail == null -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ModdyColors.PanelBg)
                            .padding(20.dp),
                    ) {
                        Text(
                            text = uiState.error ?: "Failed to load project details.",
                            color = ModdyColors.DangerBright,
                            fontSize = 13.sp,
                        )
                        ModdyButton(
                            text = tr("common.retry"),
                            icon = ModdyIcons.Refresh,
                            variant = ModdyButtonVariant.Secondary,
                            onClick = { viewModel.load(mod) },
                        )
                    }
                }

                activeTab == ProjectDetailTab.DESCRIPTION -> {
                    val bodyHtml = detail?.bodyHtml.orEmpty()
                    if (bodyHtml.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ModdyColors.PanelBg)
                                .padding(14.dp),
                        ) {
                            ModdyHtmlWebView(
                                bodyHtml = bodyHtml,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else if (!uiState.loading) {
                        Text(
                            text = detail?.summary?.ifBlank { mod.description } ?: mod.description,
                            color = ModdyColors.TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }

                activeTab == ProjectDetailTab.VERSIONS -> {
                    val versions = detail?.gameVersions.orEmpty()
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ModdyColors.PanelBg)
                                .padding(16.dp),
                        ) {
                            Text(
                                text = "Supported Minecraft Versions (${versions.size})",
                                color = ModdyColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (versions.isEmpty()) {
                                Text(
                                    text = "Version metadata will resolve automatically when installing.",
                                    color = ModdyColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    versions.reversed().take(40).forEach { ver ->
                                        ModdyBadge(text = ver, accentColor = ModdyColors.TextPrimary)
                                    }
                                }
                            }
                        }

                        if (loaders.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ModdyColors.PanelBg)
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = "Supported Loaders",
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    loaders.forEach { loader ->
                                        ModdyBadge(text = loader, accentColor = ModdyColors.Accent)
                                    }
                                }
                            }
                        }
                    }
                }

                activeTab == ProjectDetailTab.LINKS -> {
                    val links = buildList {
                        uiState.effectiveUrl.takeIf { it.isNotBlank() }?.let { add("Project Page" to it) }
                        detail?.sourceUrl?.takeIf { it.isNotBlank() }?.let { add("Source Code" to it) }
                        detail?.issuesUrl?.takeIf { it.isNotBlank() }?.let { add("Issue Tracker" to it) }
                        detail?.wikiUrl?.takeIf { it.isNotBlank() }?.let { add("Wiki / Docs" to it) }
                        detail?.discordUrl?.takeIf { it.isNotBlank() }?.let { add("Discord Server" to it) }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        links.forEach { (title, url) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ModdyColors.PanelBg)
                                    .clickable { openUrlInSystemBrowser(url) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = title,
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = url,
                                        color = ModdyColors.Accent,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                ModdyButton(
                                    text = "Open",
                                    icon = ModdyIcons.Explore,
                                    variant = ModdyButtonVariant.Secondary,
                                    onClick = { openUrlInSystemBrowser(url) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
