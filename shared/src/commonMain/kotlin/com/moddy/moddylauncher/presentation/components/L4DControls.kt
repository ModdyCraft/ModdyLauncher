package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn

/**
 * Clean Epic Games-inspired matte dark surface panel responding to
 * Personalization tokens (corner radius, border intensity, compact mode, OLED).
 */
@Composable
fun L4DPanel(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = L4DTheme.style
    val panelShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val pad = (22f * style.spacingScale).dp

    Column(
        modifier = modifier
            .clip(panelShape)
            .background(L4DColors.PanelBg)
            .then(
                if (style.showBorders) {
                    Modifier.border(style.borderWidthDp.dp, L4DColors.Border, panelShape)
                } else {
                    Modifier
                },
            )
            .padding(pad),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    color = L4DColors.TextPrimary,
                    fontSize = (20f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = L4DColors.TextSecondary,
                        fontSize = (12.5f * style.fontScale).sp,
                        lineHeight = (17f * style.fontScale).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (headerAction != null) {
                headerAction()
            }
        }

        Spacer(Modifier.height((14f * style.spacingScale).dp))
        HorizontalDivider(
            modifier = Modifier.fillMaxWidth(),
            thickness = 1.dp,
            color = if (style.showBorders) L4DColors.Border else L4DColors.SurfaceElevated,
        )
        Spacer(Modifier.height((16f * style.spacingScale).dp))

        content()
    }
}

@Composable
fun L4DBadge(
    text: String,
    accentColor: Color = L4DColors.AccentBright,
    modifier: Modifier = Modifier,
) {
    val style = L4DTheme.style
    val badgeShape = RoundedCornerShape(style.badgeCornerRadiusDp.dp)
    Box(
        modifier = modifier
            .clip(badgeShape)
            .background(accentColor.copy(alpha = 0.14f))
            .then(
                if (style.showBorders) {
                    Modifier.border(1.dp, accentColor.copy(alpha = 0.35f), badgeShape)
                } else {
                    Modifier
                },
            )
            .padding(
                horizontal = if (style.compactMode) 6.dp else 8.dp,
                vertical = if (style.compactMode) 2.dp else 3.dp,
            ),
    ) {
        Text(
            text = text,
            color = accentColor,
            fontSize = (10f * style.fontScale).sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun loaderAccentColor(loader: ClientType): Color = when (loader) {
    ClientType.fabric -> Color(0xFFD9C398)
    ClientType.quilt -> Color(0xFFC58AF9)
    ClientType.forge -> Color(0xFF7FA3B8)
    ClientType.neo_forge -> Color(0xFFFF9636)
    ClientType.optifine -> Color(0xFFE06C75)
    ClientType.vanilla -> L4DColors.StatusReady
}

enum class L4DButtonVariant {
    Primary,
    Secondary,
    Danger,
    Ghost,
}

@Composable
fun L4DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: L4DButtonVariant = L4DButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val style = L4DTheme.style
    val buttonShape = RoundedCornerShape(style.buttonCornerRadiusDp.dp)
    val borderWidth = if (style.showBorders) style.borderWidthDp.dp else 0.dp

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val targetBg = when {
        !enabled -> L4DColors.SurfaceElevated.copy(alpha = 0.48f)
        variant == L4DButtonVariant.Ghost -> if (hovered) Color.White.copy(alpha = 0.08f) else Color.Transparent
        variant == L4DButtonVariant.Danger -> if (hovered) L4DColors.DangerBright else L4DColors.Danger.copy(alpha = 0.90f)
        variant == L4DButtonVariant.Primary -> if (hovered) L4DColors.AccentBright else L4DColors.Accent
        else -> if (hovered) L4DColors.SurfaceHover else L4DColors.SurfaceElevated
    }
    val bgColor by animateColorAsState(targetBg, animationSpec = tween(style.animMs(120)), label = "btn_bg")

    val targetBorder = when {
        !style.showBorders -> Color.Transparent
        !enabled -> L4DColors.Border.copy(alpha = 0.35f)
        variant == L4DButtonVariant.Ghost -> if (hovered) L4DColors.Border else Color.Transparent
        variant == L4DButtonVariant.Danger -> if (hovered) L4DColors.DangerBright else L4DColors.Danger.copy(alpha = 0.75f)
        variant == L4DButtonVariant.Primary -> if (hovered) Color.White.copy(alpha = 0.22f) else Color.Transparent
        else -> if (hovered) L4DColors.BorderStrong else L4DColors.Border
    }
    val borderColor by animateColorAsState(targetBorder, animationSpec = tween(style.animMs(120)), label = "btn_border")

    val contentColor = when {
        !enabled -> L4DColors.TextDim
        variant == L4DButtonVariant.Primary -> contrastOn(if (hovered) L4DColors.AccentBright else L4DColors.Accent)
        variant == L4DButtonVariant.Danger -> contrastOn(if (hovered) L4DColors.DangerBright else L4DColors.Danger)
        else -> L4DColors.TextPrimary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(buttonShape)
            .background(bgColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, buttonShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(
                horizontal = (14f * style.spacingScale).dp,
                vertical = (9.5f * style.spacingScale).dp,
            ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            if (text.isNotBlank()) {
                Spacer(Modifier.width(7.dp))
            }
        }
        if (text.isNotBlank()) {
            Text(
                text = text,
                color = contentColor,
                fontSize = (12.5f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.15.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun L4DTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    monospace: Boolean = false,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val style = L4DTheme.style
    val inputShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val borderWidth = if (style.showBorders || errorText != null) style.borderWidthDp.coerceAtLeast(1f).dp else 0.dp

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                color = if (errorText != null) L4DColors.DangerBright else L4DColors.TextSecondary,
                fontSize = (12f * style.fontScale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            )
            Spacer(Modifier.height(if (style.compactMode) 4.dp else 6.dp))
        }

        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .clip(inputShape)
                .background(if (enabled) L4DColors.InputBg else L4DColors.InputBg.copy(alpha = 0.5f))
                .then(
                    if (borderWidth > 0.dp) {
                        Modifier.border(
                            width = borderWidth,
                            color = if (errorText != null) L4DColors.Danger else L4DColors.Border,
                            shape = inputShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(
                    horizontal = 12.dp,
                    vertical = if (style.compactMode) 8.dp else 10.dp,
                ),
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    color = L4DColors.TextDim,
                    fontSize = (13f * style.fontScale).sp,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                cursorBrush = SolidColor(L4DColors.Accent),
                textStyle = TextStyle(
                    color = if (enabled) L4DColors.TextPrimary else L4DColors.TextSecondary,
                    fontSize = (13f * style.fontScale).sp,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!errorText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = errorText,
                color = L4DColors.DangerBright,
                fontSize = (11f * style.fontScale).sp,
            )
        }
    }
}

@Composable
fun L4DDropdown(
    label: String,
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val style = L4DTheme.style
    val safeOptions = options.ifEmpty { listOf("Default") }
    val inputShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                color = L4DColors.TextSecondary,
                fontSize = (12f * style.fontScale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            )
            Spacer(Modifier.height(if (style.compactMode) 4.dp else 6.dp))
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(inputShape)
                    .background(L4DColors.InputBg)
                    .then(
                        if (style.showBorders || expanded) {
                            Modifier.border(
                                width = style.borderWidthDp.coerceAtLeast(1f).dp,
                                color = if (expanded) L4DColors.Accent else L4DColors.Border,
                                shape = inputShape,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = enabled) { expanded = true }
                    .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
                    .padding(horizontal = 12.dp, vertical = if (style.compactMode) 8.dp else 10.dp),
            ) {
                Text(
                    text = selectedOption.ifBlank { safeOptions.first() },
                    color = if (enabled) L4DColors.TextPrimary else L4DColors.TextSecondary,
                    fontSize = (13f * style.fontScale).sp,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) L4DIcons.ChevronUp else L4DIcons.ChevronDown,
                    contentDescription = null,
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .background(L4DColors.SurfaceElevated)
                    .border(1.dp, L4DColors.BorderStrong)
                    .heightIn(max = 280.dp),
            ) {
                safeOptions.forEach { option ->
                    val isSelected = option == selectedOption
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                color = if (isSelected) L4DColors.AccentBright else L4DColors.TextPrimary,
                                fontSize = (13f * style.fontScale).sp,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                        modifier = Modifier.background(
                            if (isSelected) L4DColors.Accent.copy(alpha = 0.14f) else Color.Transparent,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun L4DSegmentedChoice(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = L4DTheme.style
    val segShape = RoundedCornerShape(style.buttonCornerRadiusDp.coerceAtMost(14f).dp)
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                color = L4DColors.TextSecondary,
                fontSize = (12f * style.fontScale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            )
            Spacer(Modifier.height(if (style.compactMode) 4.dp else 6.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (key, title) ->
                val active = key == selectedKey
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(segShape)
                        .background(
                            if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg,
                        )
                        .then(
                            if (style.showBorders || active) {
                                Modifier.border(
                                    width = style.borderWidthDp.coerceAtLeast(1f).dp,
                                    color = if (active) L4DColors.Accent else L4DColors.Border,
                                    shape = segShape,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(key) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = if (style.compactMode) 6.dp else 8.dp),
                ) {
                    Text(
                        text = title,
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = (12f * style.fontScale).sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
