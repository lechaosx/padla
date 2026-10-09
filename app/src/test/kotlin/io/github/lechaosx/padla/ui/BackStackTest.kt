package io.github.lechaosx.padla.ui

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class BackStackTest {
    @Test
    fun `opening a screen already on the back stack drops the screens above it`() {
        val stack = mutableListOf(Home, Sims, SimDetail(5))

        stack.open(Sims)

        assertEquals(listOf<NavKey>(Home, Sims), stack)
    }

    @Test
    fun `opening a screen below an open rule editor keeps the editor with its draft`() {
        for (editing in listOf(mutableListOf(Home, Rules, RuleEditor, Hours("Jana")), mutableListOf(Home, Hours(), HourRuleEditor))) {
            val before = editing.toList()

            editing.open(editing[1])

            assertEquals(before, editing)
        }
    }

    @Test
    fun `opening a screen not on the back stack adds it on top`() {
        val stack = mutableListOf(Home, Rules)

        stack.open(SimDetail(5))

        assertEquals(listOf(Home, Rules, SimDetail(5)), stack)
    }

    @Test
    fun `back leaves the screen on top, also when an equal one lies below it`() {
        val stack = mutableListOf(Home, Sims, SimDetail(5), Sims)

        stack.back(Sims)

        assertEquals(listOf(Home, Sims, SimDetail(5)), stack)
    }

    @Test
    fun `back from a screen that is no longer on top changes nothing`() {
        val stack = mutableListOf(Home, Sims)

        stack.back(SimDetail(5))

        assertEquals(listOf<NavKey>(Home, Sims), stack)
    }
}
