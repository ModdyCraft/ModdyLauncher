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
import androidx.compose.ui.graphics.Brush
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
import com.moddy.moddylauncher.domain.model.ButtonStyleVariant
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn

/**
 * Adaptive surface panel:
 * - Modern: clean Epic Games-style matte dark card (#181818) with crisp 1px subtle border and clean title hierarchy.
 * - Old: smoked Left 4 Dead campaign/options drawer with top accent bevel and uppercase tactical headings.
 */
@Composable
fun L4DPanel(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visualStyle = L4DTheme.style
    val isModern = L4DTheme.isModern
    val panelShape = RoundedCornerShape(visualStyle.panelCornerRadiusDp.dp)

    val bgModifier = if (isModern) {
        Modifier
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Border, panelShape)
    } else {
        Modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        L4DColors.SurfaceElevated.copy(alpha = 0.92f),
                        L4DColors.PanelBg.copy(alpha = 0.94f),
                    ),
                ),
            )
            .border(1.dp, L4DColors.BorderStrong.copy(alpha = 0.72f), panelShape)
    }

    Column(
        modifier = modifier
            .clip(panelShape)
            .then(bgModifier)
            .padding(if (isModern) 24.dp else 22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = if (isModern) title else title.uppercase(),
                    color = L4DColors.TextPrimary,
                    fontSize = if (isModern) 20.sp else 15.sp,
                    fontWeight = if (isModern) FontWeight.Bold else FontWeight.ExtraBold,
                    letterSpacing = if (isModern) (-0.2).sp else 2.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(if (isModern) 4.dp else 3.dp))
                    Text(
                        text = subtitle,
                        color = L4DColors.TextSecondary,
                        fontSize = if (isModern) 12.5.sp else 12.sp,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (headerAction != null) {
                headerAction()
            }
        }

        Spacer(Modifier.height(if (isModern) 14.dp else 12.dp))
        if (isModern) {
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                thickness = 1.dp,
                color = L4DColors.Border,
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(L4DColors.AccentBright, L4DColors.Accent),
                            ),
                        ),
                )
                HorizontalDivider(
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically),
                    thickness = 1.dp,
                    color = L4DColors.Border.copy(alpha = 0.8f),
                )
            }
        }
        Spacer(Modifier.height(if (isModern) 16.dp else 14.dp))

        content()
    }
}

@Composable
fun L4DBadge(
    text: String,
    accentColor: Color = L4DColors.AccentBright,
    modifier: Modifier = Modifier,
) {
    val isModern = L4DTheme.isModern
    val badgeShape = RoundedCornerShape(L4DTheme.style.badgeCornerRadiusDp.dp)
    Box(
        modifier = modifier
            .clip(badgeShape)
            .background(accentColor.copy(alpha = if (isModern) 0.14f else 0.16f))
            .border(1.dp, accentColor.copy(alpha = if (isModern) 0.35f else 0.45f), badgeShape)
            .padding(horizontal = if (isModern) 8.dp else 6.dp, vertical = if (isModern) 3.dp else 2.dp),
    ) {
        Text(
            text = if (isModern) text else text.uppercase(),
            color = accentColor,
            fontSize = if (isModern) 10.sp else 9.sp,
            fontFamily = if (isModern) FontFamily.SansSerif else FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (isModern) 0.2.sp else 0.9.sp,
            maxLines = 1,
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
    val visualStyle = L4DTheme.style
    val isModern = L4DTheme.isModern
    val buttonShape = RoundedCornerShape(visualStyle.buttonCornerRadiusDp.dp)
    val borderWidth = visualStyle.buttonBorderWidthDp.dp
    val styleMode = visualStyle.buttonStyle

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val targetBg = when {
        !enabled -> L4DColors.SurfaceElevated.copy(alpha = 0.48f)
        variant == L4DButtonVariant.Ghost -> if (hovered) Color.White.copy(alpha = 0.08f) else Color.Transparent
        variant == L4DButtonVariant.Danger -> when (styleMode) {
            ButtonStyleVariant.OUTLINE -> if (hovered) L4DColors.Danger.copy(alpha = 0.24f) else Color.Transparent
            ButtonStyleVariant.GLASS -> if (hovered) L4DColors.Danger.copy(alpha = 0.42f) else L4DColors.Danger.copy(alpha = 0.24f)
            ButtonStyleVariant.SOFT -> if (hovered) L4DColors.Danger.copy(alpha = 0.34f) else L4DColors.Danger.copy(alpha = 0.20f)
            else -> if (hovered) L4DColors.DangerBright else L4DColors.Danger.copy(alpha = 0.90f)
        }
        variant == L4DButtonVariant.Primary -> when (styleMode) {
            ButtonStyleVariant.OUTLINE -> if (hovered) L4DColors.Accent.copy(alpha = 0.22f) else Color.Transparent
            ButtonStyleVariant.GLASS -> if (hovered) L4DColors.Accent.copy(alpha = 0.38f) else L4DColors.Accent.copy(alpha = 0.22f)
            ButtonStyleVariant.SOFT -> if (hovered) L4DColors.Accent.copy(alpha = 0.34f) else L4DColors.Accent.copy(alpha = 0.20f)
            else -> if (hovered) L4DColors.AccentBright else L4DColors.Accent
        }
        else -> when (styleMode) {
            ButtonStyleVariant.OUTLINE -> if (hovered) L4DColors.SurfaceHover.copy(alpha = 0.55f) else Color.Transparent
            ButtonStyleVariant.GLASS -> if (hovered) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f)
            ButtonStyleVariant.SOFT -> if (hovered) L4DColors.SurfaceHover else L4DColors.SurfaceElevated.copy(alpha = 0.72f)
            else -> if (hovered) L4DColors.SurfaceHover else L4DColors.SurfaceElevated
        }
    }
    val bgColor by animateColorAsState(targetBg, animationSpec = tween(120), label = "btn_bg")

    val targetBorder = when {
        !enabled -> L4DColors.Border.copy(alpha = 0.35f)
        variant == L4DButtonVariant.Ghost -> if (hovered) L4DColors.Border else Color.Transparent
        variant == L4DButtonVariant.Danger -> if (hovered) L4DColors.DangerBright else L4DColors.Danger.copy(alpha = 0.75f)
        variant == L4DButtonVariant.Primary -> when (styleMode) {
            ButtonStyleVariant.OUTLINE -> if (hovered) L4DColors.AccentBright else L4DColors.Accent
            ButtonStyleVariant.GLASS -> L4DColors.AccentBright.copy(alpha = if (hovered) 0.85f else 0.55f)
            ButtonStyleVariant.SOFT -> L4DColors.Accent.copy(alpha = if (hovered) 0.75f else 0.45f)
            else -> if (hovered) Color.White.copy(alpha = 0.20f) else Color.Transparent
        }
        else -> when (styleMode) {
            ButtonStyleVariant.GLASS -> Color.White.copy(alpha = if (hovered) 0.35f else 0.16f)
            ButtonStyleVariant.OUTLINE -> if (hovered) L4DColors.Accent else L4DColors.BorderStrong
            else -> if (hovered) L4DColors.BorderStrong else L4DColors.Border
        }
    }
    val borderColor by animateColorAsState(targetBorder, animationSpec = tween(120), label = "btn_border")

    val solidPrimaryForeground = contrastOn(if (hovered) L4DColors.AccentBright else L4DColors.Accent)
    val solidDangerForeground = contrastOn(if (hovered) L4DColors.DangerBright else L4DColors.Danger)

    val contentColor = when {
        !enabled -> L4DColors.TextDim
        variant == L4DButtonVariant.Primary -> when (styleMode) {
            ButtonStyleVariant.OUTLINE, ButtonStyleVariant.GLASS, ButtonStyleVariant.SOFT -> L4DColors.AccentBright
            else -> solidPrimaryForeground
        }
        variant == L4DButtonVariant.Danger -> when (styleMode) {
            ButtonStyleVariant.OUTLINE, ButtonStyleVariant.GLASS, ButtonStyleVariant.SOFT -> L4DColors.DangerBright
            else -> solidDangerForeground
        }
        else -> L4DColors.TextPrimary
    }

    val useGradientBg = enabled && variant == L4DButtonVariant.Primary && styleMode == ButtonStyleVariant.GRADIENT
    val backgroundModifier = if (useGradientBg) {
        Modifier.background(
            Brush.horizontalGradient(
                colors = if (hovered) {
                    listOf(L4DColors.AccentBright, L4DColors.Accent)
                } else {
                    listOf(L4DColors.Accent, L4DColors.AccentBright)
                },
            ),
        )
    } else {
        Modifier.background(bgColor)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(buttonShape)
            .then(backgroundModifier)
            .border(borderWidth, borderColor, buttonShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(
                horizontal = if (isModern) 15.dp else 14.dp,
                vertical = if (isModern) 9.5.dp else 9.dp,
            ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = if (visualStyle.buttonUppercase) text.uppercase() else text,
            color = contentColor,
            fontSize = if (isModern && !visualStyle.buttonUppercase) 12.5.sp else 11.5.sp,
            fontWeight = if (isModern && !visualStyle.buttonUppercase) FontWeight.SemiBold else FontWeight.ExtraBold,
            letterSpacing = if (visualStyle.buttonUppercase) 1.4.sp else 0.15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
    val isModern = L4DTheme.isModern
    val inputShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = if (isModern) label else label.uppercase(),
                color = if (errorText != null) L4DColors.DangerBright else L4DColors.TextSecondary,
                fontSize = if (isModern) 12.sp else 11.sp,
                fontWeight = if (isModern) FontWeight.Medium else FontWeight.Bold,
                letterSpacing = if (isModern) 0.1.sp else 1.4.sp,
            )
            Spacer(Modifier.height(6.dp))
        }

        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .clip(inputShape)
                .background(if (enabled) L4DColors.InputBg else L4DColors.InputBg.copy(alpha = 0.5f))
                .border(
                    width = 1.dp,
                    color = if (errorText != null) L4DColors.Danger else L4DColors.Border,
                    shape = inputShape,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    color = L4DColors.TextDim,
                    fontSize = 13.sp,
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
                    fontSize = 13.sp,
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
                fontSize = 11.sp,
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
    val isModern = L4DTheme.isModern
    val safeOptions = options.ifEmpty { listOf("Default") }
    val inputShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = if (isModern) label else label.uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = if (isModern) 12.sp else 11.sp,
                fontWeight = if (isModern) FontWeight.Medium else FontWeight.Bold,
                letterSpacing = if (isModern) 0.1.sp else 1.4.sp,
            )
            Spacer(Modifier.height(6.dp))
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(inputShape)
                    .background(L4DColors.InputBg)
                    .border(
                        width = 1.dp,
                        color = if (expanded) L4DColors.Accent else L4DColors.Border,
                        shape = inputShape,
                    )
                    .clickable(enabled = enabled) { expanded = true }
                    .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = selectedOption.ifBlank { safeOptions.first() },
                    color = L4DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = if (isModern) FontFamily.SansSerif else FontFamily.Monospace,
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
                                fontSize = 13.sp,
                                fontFamily = if (isModern) FontFamily.SansSerif else FontFamily.Monospace,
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
    val isModern = L4DTheme.isModern
    val segShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(14f).dp)
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = if (isModern) label else label.uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = if (isModern) 12.sp else 11.sp,
                fontWeight = if (isModern) FontWeight.Medium else FontWeight.Bold,
                letterSpacing = if (isModern) 0.1.sp else 1.4.sp,
            )
            Spacer(Modifier.height(6.dp))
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
                        .border(
                            width = 1.dp,
                            color = if (active) L4DColors.Accent else L4DColors.Border,
                            shape = segShape,
                        )
                        .clickable { onSelect(key) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = if (isModern) title else title.uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = if (isModern) 12.sp else 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = if (isModern) 0.1.sp else 1.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
