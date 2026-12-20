package com.moddy.moddylauncher.presentation.mods

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DHtmlWebView
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.ModdyL4DTheme
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ModDetailDialog(
    mod: ModSearchItem,
    isInstalling: Boolean,
    isInstalled: Boolean,
    canInstall: Boolean,
    onInstall: () -> Unit,
    onCloseRequest: () -> Unit,
    viewModel: ModDetailViewModel = koinViewModel(),
) {
    val observeSettings: ObserveSettingsUseCase = koinInject()
    val settings by observeSettings().collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(mod.platform, mod.id) {
        viewModel.load(mod)
    }

    DialogWindow(
        onCloseRequest = onCloseRequest,
        title = "${mod.title} — ${mod.resourceType.displayName}",
        state = rememberDialogState(
            size = DpSize(width = 880.dp, height = 640.dp),
        ),
    ) {
        ModdyL4DTheme(appTheme = settings.theme) {
            ModDetailWindowContent(
                mod = mod,
                uiState = uiState,
                isInstalling = isInstalling,
                isInstalled = isInstalled,
                canInstall = canInstall,
                onInstall = onInstall,
                onOpenExternal = { openUrlInSystemBrowser(uiState.effectiveUrl) },
                onClose = onCloseRequest,
            )
        }
    }
}

@Composable
fun ModDetailWindowContent(
    mod: ModSearchItem,
    uiState: ModDetailUiState,
    isInstalling: Boolean,
    isInstalled: Boolean,
    canInstall: Boolean,
    onInstall: () -> Unit,
    onOpenExternal: () -> Unit,
    onClose: () -> Unit,
) {
    val detail = uiState.detail
    val title = detail?.title ?: mod.title
    val author = detail?.author?.ifBlank { mod.author } ?: mod.author
    val downloads = detail?.downloads ?: mod.downloads
    val logoUrl = detail?.iconUrl ?: mod.iconUrl

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = L4DColors.Background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Clean Top Header with Resource Logo + Metadata + Install
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(L4DColors.PanelBg)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 14.dp),
                ) {
                    RemoteResourceLogo(
                        url = logoUrl,
                        fallbackLetter = title,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(L4DColors.Accent.copy(alpha = 0.22f))
                                    .border(1.dp, L4DColors.Accent, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "${mod.resourceType.displayName} • ${mod.platform.displayName}".uppercase(),
                                    color = L4DColors.AccentBright,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = title,
                                color = L4DColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                if (author.isNotBlank()) append("por $author  •  ")
                                append(formatResourceDownloads(downloads))
                                if (detail != null && detail.license.isNotBlank()) append("  •  ${detail.license}")
                            },
                            color = L4DColors.TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    L4DButton(
                        text = when {
                            isInstalling -> "Instalando..."
                            isInstalled -> "Instalado"
                            else -> "Instalar"
                        },
                        icon = if (isInstalled) L4DIcons.Check else L4DIcons.Download,
                        variant = if (isInstalled) L4DButtonVariant.Secondary else L4DButtonVariant.Primary,
                        enabled = canInstall && !isInstalling && !isInstalled,
                        onClick = onInstall,
                    )
                    L4DButton(
                        text = "Web",
                        variant = L4DButtonVariant.Secondary,
                        onClick = onOpenExternal,
                    )
                    L4DButton(
                        text = "Cerrar",
                        variant = L4DButtonVariant.Ghost,
                        onClick = onClose,
                    )
                }
            }

            // 2. Compact Categories & Quick External Links Strip (NO URL bar!)
            if (detail != null) {
                val externalLinks = listOfNotNull(
                    detail.wikiUrl?.takeIf { it.isNotBlank() }?.let { "Wiki" to it },
                    detail.sourceUrl?.takeIf { it.isNotBlank() }?.let { "Codigo" to it },
                    detail.issuesUrl?.takeIf { it.isNotBlank() }?.let { "Issues" to it },
                    detail.discordUrl?.takeIf { it.isNotBlank() }?.let { "Discord" to it },
                )

                if (detail.categories.isNotEmpty() || externalLinks.isNotEmpty()) {
                    HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(L4DColors.SurfaceElevated.copy(alpha = 0.55f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 7.dp),
                    ) {
                        detail.categories.take(6).forEach { cat ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(L4DColors.InputBg)
                                    .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = cat.uppercase(),
                                    color = L4DColors.TextDim,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }

                        if (externalLinks.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            externalLinks.forEach { (label, url) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(L4DColors.Accent.copy(alpha = 0.14f))
                                        .border(1.dp, L4DColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                                        .clickable { openUrlInSystemBrowser(url) }
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = label.uppercase(),
                                        color = L4DColors.AccentBright,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)

            if (uiState.loading) {
                LinearProgressIndicator(
                    color = L4DColors.Accent,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }

            // 3. Responsive Embedded HTML WebView (Images strictly clamped to viewport width)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp)),
            ) {
                val htmlContent = when {
                    detail != null -> detail.bodyHtml
                    !uiState.error.isNullOrBlank() -> """
                        <h2>No se pudieron cargar los detalles completos</h2>
                        <p>${uiState.error}</p>
                        <p>${mod.description}</p>
                        <p><a href="${uiState.effectiveUrl}">Abrir pagina en el navegador</a></p>
                    """.trimIndent()

                    else -> "<p>Cargando informacion de <b>${mod.title}</b>...</p><p>${mod.description}</p>"
                }

                L4DHtmlWebView(
                    bodyHtml = htmlContent,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun formatResourceDownloads(count: Long): String = when {
    count >= 1_000_000L -> "%.1fM descargas".format(count / 1_000_000.0)
    count >= 1_000L -> "%.1fK descargas".format(count / 1_000.0)
    else -> "$count descargas"
}
