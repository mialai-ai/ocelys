package com.agupta07505.smartisland.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundPackagePolicyTest {

    private fun real(pkg: String?, ime: Boolean = false) =
        ForegroundPackagePolicy.isRealApp(pkg, "dev.miai.orbittouch", ime)

    @Test
    fun nullKeyboardSystemUiNeverBecomeForeground() {
        assertFalse(real(null))
        assertFalse(real(""))
        assertFalse(real("null"))
        assertFalse(real("com.android.systemui"))
        assertFalse(real("com.google.android.inputmethod.latin", ime = true))
        assertFalse(real("dev.miai.orbittouch"))
        assertFalse(real("inconnu"))
    }

    @Test
    fun realAppsAndLauncherPass() {
        assertTrue(real("com.example.app"))
        assertTrue(real("com.miui.home"))
    }
}
