package com.parcelhub.app.theme

import com.parcelhub.app.data.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeManagerTest {

    @Test fun appearanceModeResolution() {
        assertFalse(ThemeManager.isDarkForMode(Prefs.MODE_LIGHT, true))
        assertTrue(ThemeManager.isDarkForMode(Prefs.MODE_DARK, false))
        assertTrue(ThemeManager.isDarkForMode(Prefs.MODE_SYSTEM, true))
        assertFalse(ThemeManager.isDarkForMode(Prefs.MODE_SYSTEM, false))
    }

    @Test fun launcherAliasMatchesManifest() {
        assertEquals(listOf(".LauncherDefault"), ThemeManager.LAUNCHER_ALIASES.toList())
    }
}
