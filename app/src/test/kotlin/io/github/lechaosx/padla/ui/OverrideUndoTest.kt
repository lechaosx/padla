package io.github.lechaosx.padla.ui

import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Override
import io.github.lechaosx.padla.withNewOverride
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class OverrideUndoTest {
    private fun override(hour: Int) = Override(available = true, LocalDateTime.of(2026, 10, 7, hour, 0), LocalDateTime.of(2026, 10, 7, hour + 1, 0), id = hour.toLong())

    private val config = Config(overrides = listOf(override(10), override(12), override(14)), nextId = 15)

    @Test
    fun `an override is deleted by its id, also once an earlier one was removed, and undo puts it back`() {
        val pruned = config.copy(overrides = listOf(override(12), override(14)))
        val (without, deleted) = pruned.withoutOverride(14)

        assertEquals(listOf(override(12)), without.overrides)
        assertEquals(listOf(override(12), override(14)), without.withRestoredOverride(deleted!!).overrides)
        assertEquals(pruned to null, pruned.withoutOverride(10))
    }

    @Test
    fun `a new override gets the next id, so that it is newer than all before it`() {
        val added = config.withNewOverride(Override(available = false, LocalDateTime.of(2026, 10, 7, 16, 0), LocalDateTime.of(2026, 10, 7, 17, 0)))

        assertEquals(15L, added.overrides.last().id)
        assertEquals(16L, added.nextId)
    }
}
