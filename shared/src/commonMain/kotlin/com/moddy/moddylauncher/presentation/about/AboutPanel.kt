package com.moddy.moddylauncher.presentation.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.AboutAppInfo
import com.moddy.moddylauncher.domain.model.AboutRepository
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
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
    val style = ModdyTheme.style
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

    Column(
        verticalArrangement = Arrangement.spacedBy((16f * style.spacingScale).dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = (28f * style.spacingScale).dp, vertical = (20f * style.spacingScale).dp),
    ) {
        // 1. Hero App Identity Banner
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Border, cardShape)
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
                        .border(1.dp, ModdyColors.BorderStrong, RoundedCornerShape(10.dp)),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = AppConfig.APP_NAME,
                            color = ModdyColors.TextPrimary,
                            fontSize = (22f * style.fontScale).sp,
                            fontWeight = FontWeight.Black,
                        )
                        ModdyBadge(text = "v${AppConfig.APP_VERSION}", accentColor = ModdyColors.AccentBright)
                    }
                    Text(
                        text = tr("about.subtitle"),
                        color = ModdyColors.TextSecondary,
                        fontSize = (12.5f * style.fontScale).sp,
                    )
                }
            }
            ModdyButton(
                text = tr("common.refresh"),
                icon = ModdyIcons.Refresh,
                variant = ModdyButtonVariant.Secondary,
                enabled = !loading,
                onClick = ::loadAbout,
            )
        }

        if (loading) {
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        }

        // 2. AI-Built Disclosure Card (Prominent & Transparent)
        AboutCard(borderColor = ModdyColors.Accent.copy(alpha = 0.55f)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = ModdyIcons.Sparkle,
                    contentDescription = null,
                    tint = ModdyColors.AccentBright,
                    modifier = Modifier.padding(top = 2.dp).size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tr("about.ai_disclosure_title"),
                            color = ModdyColors.TextPrimary,
                            fontSize = (14.5f * style.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        ModdyBadge(text = tr("about.ai_badge"), accentColor = ModdyColors.AccentBright)
                    }
                    Text(
                        text = tr("about.ai_disclosure_body"),
                        color = ModdyColors.TextSecondary,
                        fontSize = (12.5f * style.fontScale).sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }

        // 3. Two-Column Section: Latest Release Summary + About the Author (strictly from GitHub)
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Latest Release Summary
            AboutCard(modifier = Modifier.weight(1.25f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("about.release_title"),
                        color = ModdyColors.TextPrimary,
                        fontSize = (15f * style.fontScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val rel = info?.release
                    if (rel != null) {
                        ModdyBadge(
                            text = rel.tagName,
                            accentColor = if (rel.isPrerelease) ModdyColors.Info else ModdyColors.StatusReady,
                        )
                    } else {
                        ModdyBadge(text = "v${AppConfig.APP_VERSION}", accentColor = ModdyColors.TextSecondary)
                    }
                }
                HorizontalDivider(color = ModdyColors.Border)
                val release = info?.release
                if (release != null) {
                    Text(
                        text = release.releaseName,
                        color = ModdyColors.AccentBright,
                        fontSize = (13.5f * style.fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    MarkdownReleaseNotes(
                        markdown = release.body.ifBlank { tr("about.release_no_notes") },
                        fontScale = style.fontScale,
                        onOpenUrl = ::openUrlInSystemBrowser,
                    )
                    Spacer(Modifier.height(4.dp))
                    ModdyButton(
                        text = tr("about.view_release_github"),
                        icon = ModdyIcons.Explore,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = { openUrlInSystemBrowser(release.htmlUrl) },
                    )
                } else if (!loading) {
                    Text(
                        text = tr("about.release_offline_title", AppConfig.APP_VERSION),
                        color = ModdyColors.TextPrimary,
                        fontSize = (13f * style.fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tr("about.release_offline_body"),
                        color = ModdyColors.TextSecondary,
                        fontSize = (12f * style.fontScale).sp,
                        lineHeight = 17.sp,
                    )
                    ModdyButton(
                        text = tr("about.view_release_github"),
                        icon = ModdyIcons.Explore,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = {
                            openUrlInSystemBrowser("https://github.com/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}/releases")
                        },
                    )
                }
            }

            // About the Author (strictly from GitHub profile/repo metadata)
            AboutCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("about.author_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = (15f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                HorizontalDivider(color = ModdyColors.Border)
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
                                color = ModdyColors.TextPrimary,
                                fontSize = (15f * style.fontScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "@${author.login}",
                                color = ModdyColors.AccentBright,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }

                    author.bio?.let { bio ->
                        Text(
                            text = bio,
                            color = ModdyColors.TextSecondary,
                            fontSize = (12f * style.fontScale).sp,
                            lineHeight = 17.sp,
                        )
                    }
                    author.repoDescription?.let { desc ->
                        Text(
                            text = desc,
                            color = ModdyColors.TextDim,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    author.location?.let { loc ->
                        Text(
                            text = loc,
                            color = ModdyColors.TextDim,
                            fontSize = 11.sp,
                        )
                    }

                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ModdyBadge(text = tr("about.github_stars", author.repoStars), accentColor = ModdyColors.AccentBright)
                        ModdyBadge(text = tr("about.github_forks", author.repoForks), accentColor = ModdyColors.Info)
                        if (author.publicRepos > 0) {
                            ModdyBadge(text = tr("about.github_repos", author.publicRepos), accentColor = ModdyColors.TextSecondary)
                        }
                    }

                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModdyButton(
                            text = tr("about.author_github_profile"),
                            icon = ModdyIcons.Account,
                            variant = ModdyButtonVariant.Secondary,
                            onClick = { openUrlInSystemBrowser(author.profileUrl) },
                        )
                        ModdyButton(
                            text = tr("about.author_github_repo"),
                            icon = ModdyIcons.Explore,
                            variant = ModdyButtonVariant.Ghost,
                            onClick = { openUrlInSystemBrowser(author.repoUrl) },
                        )
                    }
                } else if (!loading) {
                    Text(
                        text = "@${AppConfig.GITHUB_OWNER}",
                        color = ModdyColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("about.author_offline"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    ModdyButton(
                        text = tr("about.author_github_profile"),
                        icon = ModdyIcons.Account,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = { openUrlInSystemBrowser("https://github.com/${AppConfig.GITHUB_OWNER}") },
                    )
                }
            }
        }

        // 4. Community & Official Links
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AboutCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("about.discord_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = (14.5f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("about.discord_desc"),
                    color = ModdyColors.TextSecondary,
                    fontSize = (12f * style.fontScale).sp,
                    lineHeight = 17.sp,
                )
                Text(
                    text = DISCORD_INVITE_URL,
                    color = ModdyColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
                ModdyButton(
                    text = tr("about.discord_button"),
                    icon = ModdyIcons.Explore,
                    variant = ModdyButtonVariant.Primary,
                    onClick = { openUrlInSystemBrowser(DISCORD_INVITE_URL) },
                )
            }

            AboutCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("about.website_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = (14.5f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("about.website_desc"),
                    color = ModdyColors.TextSecondary,
                    fontSize = (12f * style.fontScale).sp,
                    lineHeight = 17.sp,
                )
                Text(
                    text = OFFICIAL_WEBSITE_URL,
                    color = ModdyColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
                ModdyButton(
                    text = tr("about.website_button"),
                    icon = ModdyIcons.Explore,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = { openUrlInSystemBrowser(OFFICIAL_WEBSITE_URL) },
                )
            }
        }

        // 5. Official Minecraft Disclaimer & Support CTA
        AboutCard(borderColor = ModdyColors.StatusReady.copy(alpha = 0.55f)) {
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
                            imageVector = ModdyIcons.Shield,
                            contentDescription = null,
                            tint = ModdyColors.StatusReady,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("about.disclaimer_title"),
                            color = ModdyColors.TextPrimary,
                            fontSize = (14.5f * style.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = tr("about.disclaimer_body"),
                        color = ModdyColors.TextSecondary,
                        fontSize = (12f * style.fontScale).sp,
                        lineHeight = 18.sp,
                    )
                }
                ModdyButton(
                    text = tr("about.buy_minecraft"),
                    icon = ModdyIcons.Play,
                    variant = ModdyButtonVariant.Primary,
                    onClick = { openUrlInSystemBrowser(BUY_MINECRAFT_URL) },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MarkdownReleaseNotes(
    markdown: String,
    fontScale: Float,
    onOpenUrl: (String) -> Unit,
) {
    val lines = remember(markdown) {
        markdown.replace("\r\n", "\n").lines()
    }
    val linkColor = ModdyColors.AccentBright
    val codeBgColor = ModdyColors.SurfaceElevated
    val primaryColor = ModdyColors.TextPrimary
    val secondaryColor = ModdyColors.TextSecondary

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                Spacer(Modifier.height(2.dp))
                return@forEach
            }
            when {
                trimmed.startsWith("### ") -> {
                    Text(
                        text = trimmed.removePrefix("### ").trim(),
                        color = primaryColor,
                        fontSize = (12.5f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                trimmed.startsWith("## ") -> {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = trimmed.removePrefix("## ").trim(),
                        color = primaryColor,
                        fontSize = (13.5f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                trimmed.startsWith("# ") -> {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = trimmed.removePrefix("# ").trim(),
                        color = primaryColor,
                        fontSize = (14.5f * fontScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val content = trimmed.drop(2).trim()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                    ) {
                        Text(
                            text = "\u2022",
                            color = linkColor,
                            fontSize = (12f * fontScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = buildInlineMarkdownAnnotated(
                                text = content,
                                primaryColor = primaryColor,
                                linkColor = linkColor,
                                codeBgColor = codeBgColor,
                                onOpenUrl = onOpenUrl,
                            ),
                            color = secondaryColor,
                            fontSize = (12f * fontScale).sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                else -> {
                    Text(
                        text = buildInlineMarkdownAnnotated(
                            text = trimmed,
                            primaryColor = primaryColor,
                            linkColor = linkColor,
                            codeBgColor = codeBgColor,
                            onOpenUrl = onOpenUrl,
                        ),
                        color = secondaryColor,
                        fontSize = (12f * fontScale).sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }
}

private val INLINE_MD_TOKEN_REGEX = Regex(
    """\[([^\]]+)]\((https?://[^)\s]+)\)|\*\*([^*]+)\*\*|`([^`]+)`|(https?://\S+)""",
)

private fun buildInlineMarkdownAnnotated(
    text: String,
    primaryColor: androidx.compose.ui.graphics.Color,
    linkColor: androidx.compose.ui.graphics.Color,
    codeBgColor: androidx.compose.ui.graphics.Color,
    onOpenUrl: (String) -> Unit,
) = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_MD_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val mdLinkLabel = match.groups[1]?.value
        val mdLinkUrl = match.groups[2]?.value
        val boldText = match.groups[3]?.value
        val codeText = match.groups[4]?.value
        val bareUrl = match.groups[5]?.value

        when {
            mdLinkLabel != null && mdLinkUrl != null -> {
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "url",
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                        linkInteractionListener = { onOpenUrl(mdLinkUrl) },
                    ),
                ) {
                    append(mdLinkLabel)
                }
            }

            boldText != null -> {
                withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold)) {
                    append(boldText)
                }
            }

            codeText != null -> {
                withStyle(
                    SpanStyle(
                        color = primaryColor,
                        background = codeBgColor,
                        fontFamily = FontFamily.Monospace,
                    ),
                ) {
                    append(" $codeText ")
                }
            }

            bareUrl != null -> {
                val cleanUrl = bareUrl.trimEnd('.', ',', ';', ')')
                val trailing = bareUrl.removePrefix(cleanUrl)
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "url",
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                        linkInteractionListener = { onOpenUrl(cleanUrl) },
                    ),
                ) {
                    append(cleanUrl)
                }
                if (trailing.isNotEmpty()) append(trailing)
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

@Composable
private fun AboutCard(
    modifier: Modifier = Modifier,
    borderColor: androidx.compose.ui.graphics.Color = ModdyColors.Border,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val style = ModdyTheme.style
    val shape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ModdyColors.PanelBg)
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
