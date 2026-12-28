package com.moddy.moddylauncher.presentation.settings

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.SandboxEnvironmentInfo
import com.moddy.moddylauncher.core.process.SandboxMechanism
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.AccentColorPreset
import com.moddy.moddylauncher.domain.model.BorderIntensity
import com.moddy.moddylauncher.domain.model.CornerRadiusPreset
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.SidebarStyle
import com.moddy.moddylauncher.domain.model.UiScalePreset
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun PersonalizationSection(
    uiState: SettingsUiState,
    onSelectAccentPreset: (String) -> Unit,
    onConfirmCustomAccent: (String) -> Unit,
    onCustomAccentChange: (String) -> Unit,
    onSelectCornerRadius: (CornerRadiusPreset) -> Unit,
    onSelectBorderIntensity: (BorderIntensity) -> Unit,
    onTogglePureBlackOled: (Boolean) -> Unit,
    onToggleCompactMode: (Boolean) -> Unit,
    onSelectUiScale: (UiScalePreset) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleModalBlur: (Boolean) -> Unit,
    onSelectSidebarStyle: (SidebarStyle) -> Unit,
    onToggleDiscordRichPresence: (Boolean) -> Unit,
    onResetPersonalization: () -> Unit,
) {
    val settings = uiState.settings
    val style = ModdyTheme.style
    var colorPickerOpen by remember { mutableStateOf(false) }
    var draftPickerHex by remember { mutableStateOf(settings.accentColorHex) }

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

    // Card 1: Accent Color (Presets + "+ Add Color" trigger button + Recent Colors [max 3])
    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = tr("personalization.accent_title"),
                color = ModdyColors.TextPrimary,
                fontSize = (13.5f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            ModdyBadge(
                text = settings.accentColorHex.uppercase(),
                accentColor = ModdyColors.AccentBright,
            )
        }

        // Default Presets + Prominent "+" Add Color Button
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AccentColorPreset.Presets.forEach { preset ->
                val swatch = ColorHexUtil.parseHexColor(preset.hex) ?: ModdyColors.Accent
                val selected = settings.accentColorHex.equals(preset.hex, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clickable { onSelectAccentPreset(preset.hex) }
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) ModdyColors.TextPrimary else ModdyColors.BorderStrong,
                                shape = CircleShape,
                            ),
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = ModdyIcons.Check,
                                contentDescription = preset.label,
                                tint = contrastOn(swatch),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Text(
                        text = preset.label,
                        color = if (selected) ModdyColors.TextPrimary else ModdyColors.TextDim,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }

            // Clearly visible "+" Add Color trigger button opening the Circular Color Picker
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clickable {
                        draftPickerHex = settings.accentColorHex
                        colorPickerOpen = true
                    }
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ModdyColors.SurfaceElevated)
                        .border(1.5.dp, ModdyColors.Accent, CircleShape),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Add,
                        contentDescription = "Add color",
                        tint = ModdyColors.AccentBright,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "Add color",
                    color = ModdyColors.AccentBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Separate Recent Colors Row (persisted, max 3 FIFO)
        val recentColors = settings.recentAccentColors.takeLast(LauncherSettings.MAX_RECENT_ACCENT_COLORS)
        if (recentColors.isNotEmpty()) {
            HorizontalDivider(color = ModdyColors.Border.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "RECENT COLORS (${recentColors.size}/${LauncherSettings.MAX_RECENT_ACCENT_COLORS})",
                    color = ModdyColors.TextDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    recentColors.reversed().forEach { hex ->
                        val swatch = ColorHexUtil.parseHexColor(hex) ?: ModdyColors.Accent
                        val selected = settings.accentColorHex.equals(hex, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable { onSelectAccentPreset(hex) }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) ModdyColors.TextPrimary else ModdyColors.BorderStrong,
                                        shape = CircleShape,
                                    ),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = ModdyIcons.Check,
                                        contentDescription = hex,
                                        tint = contrastOn(swatch),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Text(
                                text = hex.uppercase(),
                                color = if (selected) ModdyColors.TextPrimary else ModdyColors.TextDim,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }

    // Circular Color Picker Modal Dialog
    if (colorPickerOpen) {
        val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
        val parsedDraft = ColorHexUtil.parseHexColor(draftPickerHex)
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { colorPickerOpen = false },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(340.dp)
                    .clip(modalShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.BorderStrong, modalShape)
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("personalization.accent_title"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    ModdyBadge(
                        text = draftPickerHex.uppercase(),
                        accentColor = parsedDraft ?: ModdyColors.AccentBright,
                    )
                }

                com.moddy.moddylauncher.presentation.components.CircularColorPicker(
                    selectedHex = draftPickerHex,
                    onColorSelected = { pickedHex ->
                        draftPickerHex = pickedHex
                    },
                    wheelSize = 190.dp,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .size(36.dp)
                            .clip(RoundedCornerShape(style.buttonCornerRadiusDp.dp))
                            .background(parsedDraft ?: ModdyColors.Accent)
                            .border(1.dp, ModdyColors.BorderStrong, RoundedCornerShape(style.buttonCornerRadiusDp.dp)),
                    )
                    ModdyTextField(
                        value = draftPickerHex,
                        onValueChange = { raw -> draftPickerHex = raw.trim().take(7) },
                        label = tr("personalization.accent_custom_label"),
                        placeholder = "#FF7719",
                        monospace = true,
                        errorText = if (parsedDraft == null) tr("personalization.accent_invalid_hex") else null,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyButton(
                        text = tr("common.cancel"),
                        variant = ModdyButtonVariant.Ghost,
                        onClick = { colorPickerOpen = false },
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = tr("common.save"),
                        icon = ModdyIcons.Check,
                        variant = ModdyButtonVariant.Primary,
                        enabled = parsedDraft != null,
                        onClick = {
                            if (parsedDraft != null) {
                                onConfirmCustomAccent(ColorHexUtil.toHex(parsedDraft))
                                colorPickerOpen = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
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

        SettingsToggleRow(
            title = tr("personalization.pure_black_title"),
            subtitle = tr("personalization.pure_black_desc"),
            checked = settings.pureBlackOled,
            onCheckedChange = onTogglePureBlackOled,
        )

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

// =========================================================================
// 3. INSTANCE DEFAULTS
// =========================================================================

