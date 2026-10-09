package io.github.lechaosx.padla.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Problem
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.SimCard
import io.github.lechaosx.padla.SimCards
import io.github.lechaosx.padla.SimRole
import io.github.lechaosx.padla.problems
import io.github.lechaosx.padla.simCards
import io.github.lechaosx.padla.simName
import io.github.lechaosx.padla.unbroken
import io.github.lechaosx.padla.withNumber
import io.github.lechaosx.padla.withRole

/**
 * Names a SIM by its subscription ID from the SIMs in the phone and the stored cards: its slot and carrier, as last seen
 * while it is out of the phone, and its number if known.
 */
@Composable
fun simDescriber(sims: List<Sim>, cards: List<SimCard>): (Int) -> String {
    val context = LocalContext.current
    val resources = LocalResources.current
    return { subId ->
        val sim = sims.find { it.subId == subId }
        val card = cards.find { it.subId == subId }
        if (sim == null && card == null) {
            "#$subId"
        } else {
            val name = context.simName(sim, card)
            (sim?.number ?: card?.number)?.let { resources.getString(R.string.sim_name_number, name, it) } ?: name
        }
    }
}

/** A SIM card that is empty for Personal, full for Work, and half full for Mixed; a question while it has no [role]. */
private fun simIcon(role: SimRole?) = when (role) {
    null -> R.drawable.ic_sim_new
    SimRole.PERSONAL -> R.drawable.ic_sim_personal
    SimRole.WORK -> R.drawable.ic_sim_work
    SimRole.MIXED -> R.drawable.ic_sim_mixed
}

@Composable
fun SimMark(role: SimRole?, size: Dp = 40.dp) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (role) {
        null -> scheme.secondaryContainer to scheme.onSecondaryContainer
        SimRole.PERSONAL -> scheme.surfaceVariant to scheme.onSurfaceVariant
        SimRole.WORK, SimRole.MIXED -> scheme.primaryContainer to scheme.onPrimaryContainer
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).background(container, CircleShape)) {
        Icon(painterResource(simIcon(role)), null, tint = content, modifier = Modifier.size(size * 0.55f))
    }
}

private fun roleName(role: SimRole?) = when (role) {
    null -> R.string.role_new
    SimRole.PERSONAL -> R.string.role_personal
    SimRole.WORK -> R.string.role_work
    SimRole.MIXED -> R.string.role_mixed
}

/**
 * A SIM card with its slot and carrier, its number and whether it is out of the phone, and its role, as a warning while
 * it is in the phone without one and [missingRoles] are a problem; [sim] is null while the card is out of the phone.
 */
@Composable
private fun SimRow(sim: Sim?, card: SimCard?, missingRoles: Boolean, onClick: () -> Unit) {
    MarkRow(
        leading = { SimMark(card?.role) },
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(LocalContext.current.simName(sim, card), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val details = simDetails(sim, card)
        if (details.isNotEmpty()) {
            Text(details.joinToString(" · ") { it.unbroken() }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val warning = missingRoles && sim != null && card?.role == null
        val color = when {
            warning -> MaterialTheme.colorScheme.error
            card?.role == null -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (warning) Icon(painterResource(R.drawable.ic_warning), null, tint = color, modifier = Modifier.padding(end = 6.dp).size(16.dp))
            Text(stringResource(roleName(card?.role)), style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}

/** What a SIM's slot and carrier leave out: its number if known, and that it is out of the phone while [sim] is null. */
@Composable
private fun simDetails(sim: Sim?, card: SimCard?): List<String> =
    listOfNotNull(sim?.number ?: card?.number, if (sim == null) stringResource(R.string.sim_absent) else null)

/** What the main screen says of a SIM card in the phone: its [role], for its mark, its [name], its [number] if known, and its role in words. */
data class SimLine(val role: SimRole?, val name: String, val number: String?, val roleName: String)

fun Context.simLines(cards: SimCards): List<SimLine> = cards.present.map { (sim, card) ->
    SimLine(card?.role, simName(sim, card), sim.number ?: card?.number, getString(card?.role?.let(::roleName) ?: R.string.role_none))
}

/** The SIM cards in the phone of the [setup], then those out of it, which [removedShown] expands; [onSim] opens one. */
@Composable
fun SimsScreen(config: Config, setup: Setup, onSim: (Int) -> Unit, onBack: () -> Unit) {
    val cards = simCards(config.sims, setup.sims)
    val missingRoles = config.problems(setup.readiness(config.sims), cards.new, gone = null, labels = null).any { it is Problem.NewSims }
    var removedShown by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.sims_title), onBack) {
        if (cards.present.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.sims_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        items(cards.present, key = { (sim, _) -> sim.subId }) { (sim, card) -> SimRow(sim, card, missingRoles) { onSim(sim.subId) } }
        if (cards.absent.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { removedShown = !removedShown }
                        .semantics {
                            if (removedShown) collapse { removedShown = false; true } else expand { removedShown = true; true }
                        }
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Text(
                        LocalResources.current.getQuantityString(R.plurals.sims_removed, cards.absent.size, cards.absent.size),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painterResource(R.drawable.ic_expand),
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(if (removedShown) 270f else 90f),
                    )
                }
            }
            if (removedShown) items(cards.absent, key = { it.subId }) { card -> SimRow(null, card, missingRoles) { onSim(card.subId) } }
        }
    }
}

/** Chooses the role of the SIM card with [subId], enters its number, and forgets it while it is out of the phone. */
@Composable
fun SimScreen(config: Config, sims: List<Sim>, subId: Int, update: ((Config) -> Config) -> Unit, onBack: () -> Unit) {
    val sim = sims.find { it.subId == subId }
    val card = config.sims.find { it.subId == subId }
    if (sim == null && card == null) {
        // A notification can open a card that left the phone without a role, which nothing remembers.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var numbering by remember { mutableStateOf(false) }
    val details = simDetails(sim, card)
    ScreenScaffold(
        LocalContext.current.simName(sim, card),
        onBack,
        actions = {
            if (sim == null) {
                IconButton({
                    onBack()
                    update { current -> current.copy(sims = current.sims.filter { it.subId != subId }) }
                }) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.sim_forget)) }
            }
        },
    ) {
        item {
            // A line for the number also before it is known, so that entering it moves nothing below.
            val style = MaterialTheme.typography.titleMedium
            val lines = if (sim == null) 2 else 1
            Text(
                details.joinToString("\n"),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp).heightIn(min = with(LocalDensity.current) { (style.lineHeight * lines).toDp() }),
            )
        }
        if (sim?.number == null) {
            item {
                TextButton({ numbering = true }, Modifier.padding(horizontal = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_keyboard), null, modifier = Modifier.size(18.dp))
                    Text(stringResource(if (card?.number == null) R.string.sim_number_add else R.string.sim_number_edit), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        item {
            Column(Modifier.selectableGroup().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SimRole.entries.forEach { role ->
                    val selected = card?.role == role
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                            update { it.withRole(subId, role, sim) }
                        },
                    ) {
                        MarkRow(
                            leading = { RadioButton(selected, onClick = null, modifier = Modifier.padding(start = 8.dp)) },
                            trailing = {
                                Icon(
                                    painterResource(simIcon(role)),
                                    null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp),
                                )
                            },
                            modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
                        ) {
                            Text(stringResource(roleName(role)), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(
                                    when (role) {
                                        SimRole.PERSONAL -> R.string.role_personal_summary
                                        SimRole.WORK -> R.string.role_work_summary
                                        SimRole.MIXED -> R.string.role_mixed_summary
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (numbering) {
        NumberDialog(
            stringResource(if (card?.number == null) R.string.sim_number_add else R.string.sim_number_edit),
            card?.number.orEmpty(),
            onDismiss = { numbering = false },
            allowEmpty = true,
        ) { number ->
            update { it.withNumber(subId, number.ifBlank { null }, sim) }
            numbering = false
        }
    }
}
