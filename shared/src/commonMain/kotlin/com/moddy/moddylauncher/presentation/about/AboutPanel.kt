package com.moddy.moddylauncher.presentation.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.AboutAppInfo
import com.moddy.moddylauncher.domain.model.AboutRepository
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

private const val DISCORD_INVITE_URL = "https://discord.gg/7as4nD5aU6"
private const val OFFICIAL_WEBSITE_URL = "https://moddycraft.github.io/ModdyLauncher-Web/"
private const val BUY_MINECRAFT_URL = "https://www.minecraft.net/"

/**
 * Dedicated About / App Info view styled with ModdyLauncher's Epic Games-inspired design tokens.
 * Displays GitHub Release notes, strictly GitHub-sourced author metadata, AI-built disclosure,
 * community links, and unofficial Minecraft disclaimer with official purchase link.
 */
@Composable
fun AboutPanel(
    modifier: Modifier = Modifier,
    aboutRepository: AboutRepository = koinInject(),
) {
    val style = L4DTheme.style
    val cardShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf<AboutAppInfo?>(null) }

    fun loadAbout() {
        loading = true
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { aboutRepository.fetchAboutInfo() }
                    .getOrElse { AboutAppInfo(offlineFallback = true, errorMessage = it.message) }
            }
            info = loaded
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadAbout() }

    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    val isNarrow = windowLayout.isNarrow

    Column(
        verticalArrangement = Arrangement.spacedBy((16f * style.spacingScale).dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(
                horizontal = if (isNarrow) 14.dp else (28f * style.spacingScale).dp,
                vertical = if (isNarrow) 12.dp else (20f * style.spacingScale).dp,
            ),
    ) {
        // 1. Hero App Identity Banner
        if (isNarrow) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(L4DColors.PanelBg)
                    .border(1.dp, L4DColors.Border, cardShape)
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                        contentDescription = AppConfig.APP_NAME,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(10.dp)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = AppConfig.APP_NAME,
                                color = L4DColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                            )
                            L4DBadge(text = "v${AppConfig.APP_VERSION}", accentColor = L4DColors.AccentBright)
                        }
                        Text(
                            text = tr("about.subtitle"),
                            color = L4DColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
                L4DButton(
                    text = tr("common.refresh"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !loading,
                    onClick = ::loadAbout,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(L4DColors.PanelBg)
                    .border(1.dp, L4DColors.Border, cardShape)
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Image(
                        painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                        contentDescription = AppConfig.APP_NAME,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(10.dp)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = AppConfig.APP_NAME,
                                color = L4DColors.TextPrimary,
                                fontSize = (22f * style.fontScale).sp,
                                fontWeight = FontWeight.Black,
                            )
                            L4DBadge(text = "v${AppConfig.APP_VERSION}", accentColor = L4DColors.AccentBright)
                        }
                        Text(
                            text = tr("about.subtitle"),
                            color = L4DColors.TextSecondary,
                            fontSize = (12.5f * style.fontScale).sp,
                        )
                    }
                }
                L4DButton(
                    text = tr("common.refresh"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !loading,
                    onClick = ::loadAbout,
                )
            }
        }

        if (loading) {
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        }

        // 2. AI-Built Disclosure Card (Prominent & Transparent)
        AboutCard(borderColor = L4DColors.Accent.copy(alpha = 0.55f)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = L4DIcons.Sparkle,
                    contentDescription = null,
                    tint = L4DColors.AccentBright,
                    modifier = Modifier.padding(top = 2.dp).size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tr("about.ai_disclosure_title"),
                            color = L4DColors.TextPrimary,
                            fontSize = (14.5f * style.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        L4DBadge(text = tr("about.ai_badge"), accentColor = L4DColors.AccentBright)
                    }
                    Text(
                        text = tr("about.ai_disclosure_body"),
                        color = L4DColors.TextSecondary,
                        fontSize = (12.5f * style.fontScale).sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }

        // 3. Release Summary + About the Author (stacked on mobile, 2-column on desktop)
        val releaseCard: @Composable (Modifier) -> Unit = { cardMod ->
            AboutCard(modifier = cardMod) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("about.release_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = (15f * style.fontScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val rel = info?.release
                    if (rel != null) {
                        L4DBadge(
                            text = rel.tagName,
                            accentColor = if (rel.isPrerelease) L4DColors.Info else L4DColors.StatusReady,
                        )
                    } else {
                        L4DBadge(text = "v${AppConfig.APP_VERSION}", accentColor = L4DColors.TextSecondary)
                    }
                }
                HorizontalDivider(color = L4DColors.Border)
                val release = info?.release
                if (release != null) {
                    Text(
                        text = release.releaseName,
                        color = L4DColors.AccentBright,
                        fontSize = (13.5f * style.fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = release.body.ifBlank { tr("about.release_no_notes") },
                        color = L4DColors.TextSecondary,
                        fontSize = (12f * style.fontScale).sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    L4DButton(
                        text = tr("about.view_release_github"),
                        icon = L4DIcons.Explore,
                        variant = L4DButtonVariant.Secondary,
                        onClick = { openUrlInSystemBrowser(release.htmlUrl) },
                    )
                } else if (!loading) {
                    Text(
                        text = tr("about.release_offline_title", AppConfig.APP_VERSION),
                        color = L4DColors.TextPrimary,
                        fontSize = (13f * style.fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tr("about.release_offline_body"),
                        color = L4DColors.TextSecondary,
                        fontSize = (12f * style.fontScale).sp,
                        lineHeight = 17.sp,
                    )
                    L4DButton(
                        text = tr("about.view_release_github"),
                        icon = L4DIcons.Explore,
                        variant = L4DButtonVariant.Secondary,
                        onClick = {
                            openUrlInSystemBrowser("https://github.com/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}/releases")
                        },
                    )
                }
            }
        }

        val authorCard: @Composable (Modifier) -> Unit = { cardMod ->
            AboutCard(modifier = cardMod) {
                Text(
                    text = tr("about.author_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = (15f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                HorizontalDivider(color = L4DColors.Border)
                val author = info?.author
                if (author != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RemoteResourceLogo(
                            url = author.avatarUrl.takeIf { it.isNotBlank() },
                            fallbackLetter = author.login,
                            modifier = Modifier.size(48.dp).clip(CircleShape),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = author.displayName ?: author.login,
                                color = L4DColors.TextPrimary,
                                fontSize = (15f * style.fontScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "@${author.login}",
                                color = L4DColors.AccentBright,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }

                    author.bio?.let { bio ->
                        Text(
                            text = bio,
                            color = L4DColors.TextSecondary,
                            fontSize = (12f * style.fontScale).sp,
                            lineHeight = 17.sp,
                        )
                    }
                    author.repoDescription?.let { desc ->
                        Text(
                            text = desc,
                            color = L4DColors.TextDim,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    author.location?.let { loc ->
                        Text(
                            text = loc,
                            color = L4DColors.TextDim,
                            fontSize = 11.sp,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        L4DBadge(text = tr("about.github_stars", author.repoStars), accentColor = L4DColors.AccentBright)
                        L4DBadge(text = tr("about.github_forks", author.repoForks), accentColor = L4DColors.Info)
                        if (author.publicRepos > 0) {
                            L4DBadge(text = tr("about.github_repos", author.publicRepos), accentColor = L4DColors.TextSecondary)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        L4DButton(
                            text = tr("about.author_github_profile"),
                            icon = L4DIcons.Account,
                            variant = L4DButtonVariant.Secondary,
                            onClick = { openUrlInSystemBrowser(author.profileUrl) },
                        )
                        L4DButton(
                            text = tr("about.author_github_repo"),
                            icon = L4DIcons.Explore,
                            variant = L4DButtonVariant.Ghost,
                            onClick = { openUrlInSystemBrowser(author.repoUrl) },
                        )
                    }
                } else if (!loading) {
                    Text(
                        text = "@${AppConfig.GITHUB_OWNER}",
                        color = L4DColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("about.author_offline"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    L4DButton(
                        text = tr("about.author_github_profile"),
                        icon = L4DIcons.Account,
                        variant = L4DButtonVariant.Secondary,
                        onClick = { openUrlInSystemBrowser("https://github.com/${AppConfig.GITHUB_OWNER}") },
                    )
                }
            }
        }

        if (isNarrow) {
            releaseCard(Modifier.fillMaxWidth())
            authorCard(Modifier.fillMaxWidth())
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                releaseCard(Modifier.weight(1.25f))
                authorCard(Modifier.weight(1f))
            }
        }

        // 4. Community & Official Links
        val discordCard: @Composable (Modifier) -> Unit = { cardMod ->
            AboutCard(modifier = cardMod) {
                Text(
                    text = tr("about.discord_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = (14.5f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("about.discord_desc"),
                    color = L4DColors.TextSecondary,
                    fontSize = (12f * style.fontScale).sp,
                    lineHeight = 17.sp,
                )
                Text(
                    text = DISCORD_INVITE_URL,
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
                L4DButton(
                    text = tr("about.discord_button"),
                    icon = L4DIcons.Explore,
                    variant = L4DButtonVariant.Primary,
                    onClick = { openUrlInSystemBrowser(DISCORD_INVITE_URL) },
                )
            }
        }

        val websiteCard: @Composable (Modifier) -> Unit = { cardMod ->
            AboutCard(modifier = cardMod) {
                Text(
                    text = tr("about.website_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = (14.5f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("about.website_desc"),
                    color = L4DColors.TextSecondary,
                    fontSize = (12f * style.fontScale).sp,
                    lineHeight = 17.sp,
                )
                Text(
                    text = OFFICIAL_WEBSITE_URL,
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
                L4DButton(
                    text = tr("about.website_button"),
                    icon = L4DIcons.Explore,
                    variant = L4DButtonVariant.Secondary,
                    onClick = { openUrlInSystemBrowser(OFFICIAL_WEBSITE_URL) },
                )
            }
        }

        if (isNarrow) {
            discordCard(Modifier.fillMaxWidth())
            websiteCard(Modifier.fillMaxWidth())
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                discordCard(Modifier.weight(1f))
                websiteCard(Modifier.weight(1f))
            }
        }

        // 5. Official Minecraft Disclaimer & Support CTA
        AboutCard(borderColor = L4DColors.StatusReady.copy(alpha = 0.55f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).padding(end = 16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = L4DIcons.Shield,
                            contentDescription = null,
                            tint = L4DColors.StatusReady,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("about.disclaimer_title"),
                            color = L4DColors.TextPrimary,
                            fontSize = (14.5f * style.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = tr("about.disclaimer_body"),
                        color = L4DColors.TextSecondary,
                        fontSize = (12f * style.fontScale).sp,
                        lineHeight = 18.sp,
                    )
                }
                L4DButton(
                    text = tr("about.buy_minecraft"),
                    icon = L4DIcons.Play,
                    variant = L4DButtonVariant.Primary,
                    onClick = { openUrlInSystemBrowser(BUY_MINECRAFT_URL) },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun AboutCard(
    modifier: Modifier = Modifier,
    borderColor: androidx.compose.ui.graphics.Color = L4DColors.Border,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val style = L4DTheme.style
    val shape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(L4DColors.PanelBg)
            .then(
                if (style.showBorders) {
                    Modifier.border(style.borderWidthDp.dp, borderColor, shape)
                } else {
                    Modifier
                },
            )
            .padding(18.dp),
        content = content,
    )
}
