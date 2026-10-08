package io.github.lechaosx.padla.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeniedTest {
    @Test
    fun `a first dialog that is dismissed or denied leaves Android asking`() {
        assertFalse(deniedForGood(denied = true, before = false, after = false, atOnce = false))
        assertFalse(deniedForGood(denied = true, before = false, after = true, atOnce = false))
    }

    @Test
    fun `a denial after a rationale, or one without a dialog, is for good`() {
        assertTrue(deniedForGood(denied = true, before = true, after = false, atOnce = false))
        assertTrue(deniedForGood(denied = true, before = false, after = false, atOnce = true))
    }

    @Test
    fun `nothing granted is denied`() {
        assertFalse(deniedForGood(denied = false, before = true, after = false, atOnce = true))
    }
}
