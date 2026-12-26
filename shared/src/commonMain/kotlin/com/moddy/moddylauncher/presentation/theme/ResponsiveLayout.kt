package com.moddy.moddylauncher.presentation.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3-aligned width breakpoints shared across Desktop and Android:
 * - [COMPACT]: phones in portrait (`< 600.dp`)
 * - [MEDIUM]: small tablets, foldables, phones in landscape (`600.dp .. 839.dp`)
 * - [EXPANDED]: desktop windows & large tablets (`>= 840.dp`)
 *
 * Desktop's minimum window width is `980.dp`, guaranteeing Desktop always receives
 * [EXPANDED] and keeps its exact original layout untouched.
 */
enum class WindowWidthSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

@Immutable
data class ModdyWindowLayout(
    val widthClass: WindowWidthSizeClass = WindowWidthSizeClass.EXPANDED,
    val widthDp: Dp = 1260.dp,
    val heightDp: Dp = 780.dp,
) {
    val isCompact: Boolean get() = widthClass == WindowWidthSizeClass.COMPACT
    val isMedium: Boolean get() = widthClass == WindowWidthSizeClass.MEDIUM
    val isExpanded: Boolean get() = widthClass == WindowWidthSizeClass.EXPANDED
    val isNarrow: Boolean get() = widthClass != WindowWidthSizeClass.EXPANDED
}

val LocalWindowLayout = staticCompositionLocalOf { ModdyWindowLayout() }

fun classifyWindowWidth(width: Dp): WindowWidthSizeClass = when {
    width < 600.dp -> WindowWidthSizeClass.COMPACT
    width < 840.dp -> WindowWidthSizeClass.MEDIUM
    else -> WindowWidthSizeClass.EXPANDED
}

@Composable
fun ProvideWindowLayout(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = ModdyWindowLayout(
            widthClass = classifyWindowWidth(maxWidth),
            widthDp = maxWidth,
            heightDp = maxHeight,
        )
        CompositionLocalProvider(LocalWindowLayout provides layout) {
            content()
        }
    }
}
