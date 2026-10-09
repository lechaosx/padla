package io.github.lechaosx.padla

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.BackupAgentController
import org.robolectric.annotation.Config as Robolectric

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35])
class RestoreAgentTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @After
    fun reset() {
        await { context.config.updateData { Config() } }
    }

    private fun <T> await(block: suspend () -> T): T = runBlocking { withTimeout(10_000) { block() } }

    @Test
    fun `a restored backup keeps everything but the SIM roles, which belong to the cards of the phone that made it`() {
        val rule = CallerRule(Callers.Unknown, CallerKind.PERSONAL, id = 2)
        val backup = Config(sims = listOf(SimCard(1, SimRole.WORK, number = "+420777000111")), enabled = true, rules = listOf(rule), nextId = 3)
        await { context.config.updateData { backup } }
        val agent = BackupAgentController.of(RestoreAgent()).create().get()

        await { agent.onRestoreFinished() }

        assertEquals(backup.copy(sims = emptyList()), await { context.config.data.first() })
    }
}
