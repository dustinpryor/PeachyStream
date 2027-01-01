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
        assertTrue(AppThemePreset.PEACH_CREAM.palette.isLight)
        assertFalse(AppThemePreset.PEACH_GLOW.palette.isLight)
        assertTrue(AppThemePreset.entries.size >= 6)
    }
}
