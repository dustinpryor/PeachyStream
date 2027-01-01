package com.peachystream.iptv

import com.peachystream.iptv.ui.theme.AppThemePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePresetTest {

    @Test
    fun defaultThemeIsPeachyGlowAndFallbackWorks() {
        assertEquals(AppThemePreset.PEACH_GLOW, AppThemePreset.DEFAULT)
        assertEquals(AppThemePreset.PEACH_GLOW, AppThemePreset.fromId(null))
        assertEquals(AppThemePreset.PEACH_GLOW, AppThemePreset.fromId("UNKNOWN_THEME"))
        assertEquals(AppThemePreset.PEACH_CREAM, AppThemePreset.fromId("peach_cream"))
        assertEquals(AppThemePreset.SUNSET_CORAL, AppThemePreset.fromId("SUNSET_CORAL"))
        assertEquals(AppThemePreset.WARM_SLATE, AppThemePreset.fromId("warm_slate"))
        assertEquals(AppThemePreset.TRUE_AMOLED, AppThemePreset.fromId("TRUE_AMOLED"))
        assertEquals(AppThemePreset.SAKURA_LIGHT, AppThemePreset.fromId("SAKURA_LIGHT"))
        assertEquals(AppThemePreset.MATCHA_CREAM, AppThemePreset.fromId("MATCHA_CREAM"))

        assertTrue(AppThemePreset.PEACH_CREAM.palette.isLight)
        assertTrue(AppThemePreset.SAKURA_LIGHT.palette.isLight)
        assertTrue(AppThemePreset.MATCHA_CREAM.palette.isLight)
        assertFalse(AppThemePreset.PEACH_GLOW.palette.isLight)
        assertFalse(AppThemePreset.SUNSET_CORAL.palette.isLight)
        assertFalse(AppThemePreset.WARM_SLATE.palette.isLight)

        assertTrue(AppThemePreset.entries.size >= 14)
        assertEquals(AppThemePreset.entries.size, AppThemePreset.entries.map { it.id }.toSet().size)
    }
}
