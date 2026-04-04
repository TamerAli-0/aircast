package com.aircast.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeVariantTest {

    @Test
    fun pureBlackBackground_isBlack() {
        assertEquals(Color.Black, PureBlackColors.background)
    }

    @Test
    fun pureBlackSurface_isBlack() {
        assertEquals(Color.Black, PureBlackColors.surface)
    }

    @Test
    fun systemDynamic_hasPrimaryColor() {
        val color = ThemeVariant.SYSTEM_DYNAMIC.primaryColor()
        assertNotEquals(Color.Unspecified, color)
    }

    @Test
    fun themeVariant_hasSixMembers() {
        assertEquals(6, ThemeVariant.values().size)
    }

    @Test
    fun allVariants_haveNonBlankDisplayName() {
        ThemeVariant.values().forEach { variant ->
            assertTrue(
                "Expected non-blank displayName for $variant",
                variant.displayName().isNotBlank()
            )
        }
    }
}
