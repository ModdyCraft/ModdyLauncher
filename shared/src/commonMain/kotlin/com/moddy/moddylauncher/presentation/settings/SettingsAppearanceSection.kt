package com.moddy.moddylauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import com.moddy.moddylauncher.domain.model.CornerRadiusPreset
import com.moddy.moddylauncher.domain.model.SidebarStyle
import com.moddy.moddylauncher.domain.model.ThemeMode
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr

@Composable
internal fun PersonalizationSection(
    uiState: SettingsUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectCornerRadius: (CornerRadiusPreset) -> Unit,
    onTogglePureBlackOled: (Boolean) -> Unit,
    onToggleCompactMode: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleModalBlur: (Boolean) -> Unit,
    onSelectSidebarStyle: (SidebarStyle) -> Unit,
    onToggleDiscordRichPresence: (Boolean) -> Unit,
    onResetPersonalization: () -> Unit,
) {
    val settings = uiState.settings
    val style = ModdyTheme.style

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 600.dp) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SectionHeader(
                    title = tr("personalization.title"),
                    subtitle = tr("personalization.subtitle"),
                )
                ModdyButton(
                    text = tr("personalization.reset_button"),
                    icon = ModdyIcons.Refresh,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onResetPersonalization,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    SectionHeader(
                        title = tr("personalization.title"),
                        subtitle = tr("personalization.subtitle"),
                    )
                }
                ModdyButton(
                    text = tr("personalization.reset_button"),
                    icon = ModdyIcons.Refresh,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onResetPersonalization,
                )
            }
        }
    }

    if (!uiState.personalizationFeedback.isNullOrBlank()) {
        Text(
            text = tr(uiState.personalizationFeedback),
            color = ModdyColors.StatusReady,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
        )
    }

    // Card 1: Theme Selector (System / Light / Dark)
    SettingsCard {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tr("personalization.theme_title"),
                color = ModdyColors.TextPrimary,
                fontSize = (13.5f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = tr("personalization.theme_desc"),
                color = ModdyColors.TextSecondary,
                fontSize = (11.5f * style.fontScale).sp,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackVertically = maxWidth < 480.dp
            if (stackVertically) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeCard(
                            mode = mode,
                            selected = settings.themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeCard(
                            mode = mode,
                            selected = settings.themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    // Card 2: Appearance & Layout (essential toggles + clean segmented choices)
    SettingsCard {
        Text(
            text = tr("personalization.surfaces_title"),
            color = ModdyColors.TextPrimary,
            fontSize = (13.5f * style.fontScale).sp,
            fontWeight = FontWeight.SemiBold,
        )

        if (settings.themeMode != ThemeMode.LIGHT) {
            SettingsToggleRow(
                title = tr("personalization.pure_black_title"),
                subtitle = tr("personalization.pure_black_desc"),
                checked = settings.pureBlackOled,
                onCheckedChange = onTogglePureBlackOled,
            )
        }

        SettingsToggleRow(
            title = tr("personalization.compact_mode_title"),
            subtitle = tr("personalization.compact_mode_desc"),
            checked = settings.compactMode,
            onCheckedChange = onToggleCompactMode,
        )

        SettingsToggleRow(
            title = tr("personalization.reduce_motion_title"),
            subtitle = tr("personalization.reduce_motion_desc"),
            checked = settings.reduceMotion,
            onCheckedChange = onToggleReduceMotion,
        )

        SettingsToggleRow(
            title = tr("personalization.blur_title"),
            subtitle = tr("personalization.blur_desc"),
            checked = settings.enableModalBlur,
            onCheckedChange = onToggleModalBlur,
        )

        ModdySegmentedChoice(
            label = tr("personalization.corner_radius_label"),
            options = listOf(
                CornerRadiusPreset.SHARP.name to tr("personalization.radius_sharp"),
                CornerRadiusPreset.BALANCED.name to tr("personalization.radius_balanced"),
                CornerRadiusPreset.ROUNDED.name to tr("personalization.radius_rounded"),
            ),
            selectedKey = settings.cornerRadiusPreset.name,
            onSelect = { key -> onSelectCornerRadius(CornerRadiusPreset.valueOf(key)) },
        )

        ModdySegmentedChoice(
            label = tr("personalization.sidebar_style_label"),
            options = listOf(
                SidebarStyle.STANDARD.name to tr("personalization.sidebar_standard"),
                SidebarStyle.COMPACT.name to tr("personalization.sidebar_compact"),
                SidebarStyle.SLIM_ICONS.name to tr("personalization.sidebar_slim_icons"),
            ),
            selectedKey = settings.sidebarStyle.name,
            onSelect = { key -> onSelectSidebarStyle(SidebarStyle.valueOf(key)) },
        )
    }

    // Card 3: Discord Rich Presence
    SettingsCard {
        Text(
            text = tr("personalization.discord_section_title"),
            color = ModdyColors.TextPrimary,
            fontSize = (13.5f * style.fontScale).sp,
            fontWeight = FontWeight.SemiBold,
        )

        SettingsToggleRow(
            title = tr("personalization.discord_rpc_title"),
            subtitle = tr("personalization.discord_rpc_desc"),
            checked = settings.discordRichPresenceEnabled,
            onCheckedChange = onToggleDiscordRichPresence,
        )
    }
}

@Composable
private fun ThemeModeCard(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(10.dp)
    val title = when (mode) {
        ThemeMode.SYSTEM -> tr("personalization.theme_system")
        ThemeMode.LIGHT -> tr("personalization.theme_light")
        ThemeMode.DARK -> tr("personalization.theme_dark")
    }
    val subtitle = when (mode) {
        ThemeMode.SYSTEM -> tr("personalization.theme_system_desc")
        ThemeMode.LIGHT -> tr("personalization.theme_light_desc")
        ThemeMode.DARK -> tr("personalization.theme_dark_desc")
    }

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(
                if (selected) ModdyColors.Accent.copy(alpha = 0.10f) else ModdyColors.PanelBg,
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ModdyColors.Accent else ModdyColors.BorderStrong.copy(alpha = 0.55f),
                shape = cardShape,
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        // Minimalist visual mini-preview of the theme
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .padding(8.dp),
        ) {
            when (mode) {
                ThemeMode.SYSTEM -> SystemThemePreview(modifier = Modifier.fillMaxSize())
                ThemeMode.LIGHT -> SingleThemePreview(
                    canvas = Color(0xFFF3F4F6),
                    rail = Color(0xFFE5E7EB),
                    card = Color(0xFFFFFFFF),
                    textBar = Color(0xFF9CA3AF),
                    accent = Color(0xFFFF7719),
                    modifier = Modifier.fillMaxSize(),
                )
                ThemeMode.DARK -> SingleThemePreview(
                    canvas = Color(0xFF16181C),
                    rail = Color(0xFF111316),
                    card = Color(0xFF22252A),
                    textBar = Color(0xFF6B7280),
                    accent = Color(0xFFFF7719),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(ModdyColors.Accent),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Check,
                        contentDescription = title,
                        tint = contrastOn(ModdyColors.Accent),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        // Card Footer Label
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 11.dp, top = 2.dp),
        ) {
            Text(
                text = title,
                color = if (selected) ModdyColors.Accent else ModdyColors.TextPrimary,
                fontSize = (13f * style.fontScale).sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = ModdyColors.TextSecondary,
                fontSize = (11f * style.fontScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SingleThemePreview(
    canvas: Color,
    rail: Color,
    card: Color,
    textBar: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val previewShape = RoundedCornerShape(7.dp)
    Row(
        modifier = modifier
            .clip(previewShape)
            .background(canvas)
            .border(1.dp, textBar.copy(alpha = 0.25f), previewShape),
    ) {
        // Mini navigation rail
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight()
                .background(rail)
                .padding(vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(textBar.copy(alpha = 0.45f)),
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(textBar.copy(alpha = 0.30f)),
            )
        }

        // Mini content area
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(textBar.copy(alpha = 0.65f)),
                )
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(card),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(card),
            )
        }
    }
}

@Composable
private fun SystemThemePreview(modifier: Modifier = Modifier) {
    val previewShape = RoundedCornerShape(7.dp)
    Row(
        modifier = modifier
            .clip(previewShape)
            .border(1.dp, Color(0xFF6B7280).copy(alpha = 0.30f), previewShape),
    ) {
        // Left half: Light preview
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color(0xFFF3F4F6))
                .padding(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFFFF7719)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFFFFFF)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFE5E7EB)),
            )
        }
        // Right half: Dark preview
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color(0xFF16181C))
                .padding(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFFFF7719)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF22252A)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF2A2E35)),
            )
        }
    }
}
