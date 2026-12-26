package com.moddy.moddylauncher

import androidx.compose.ui.unit.dp
import com.moddy.moddylauncher.presentation.theme.WindowWidthSizeClass
import com.moddy.moddylauncher.presentation.theme.classifyWindowWidth
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedCommonTest {

    @Test
    fun example() {
        assertEquals(3, 1 + 2)
    }

    @Test
    fun responsiveBreakpointsClassifyPhonesTabletsAndDesktop() {
        assertEquals(WindowWidthSizeClass.COMPACT, classifyWindowWidth(360.dp))
        assertEquals(WindowWidthSizeClass.COMPACT, classifyWindowWidth(599.dp))
        assertEquals(WindowWidthSizeClass.MEDIUM, classifyWindowWidth(600.dp))
        assertEquals(WindowWidthSizeClass.MEDIUM, classifyWindowWidth(839.dp))
        assertEquals(WindowWidthSizeClass.EXPANDED, classifyWindowWidth(840.dp))
        // Desktop minimum width is 980.dp, ensuring Desktop always uses EXPANDED layout.
        assertEquals(WindowWidthSizeClass.EXPANDED, classifyWindowWidth(980.dp))
    }
}