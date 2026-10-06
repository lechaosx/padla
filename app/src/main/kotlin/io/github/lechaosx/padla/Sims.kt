package io.github.lechaosx.padla

import android.Manifest.permission.READ_PHONE_NUMBERS
import android.Manifest.permission.READ_PHONE_STATE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telephony.SubscriptionManager
import kotlinx.serialization.Serializable

/** A SIM card in the phone: its [slot] from 0, the [carrier] name Android shows for it, and its [number] if Android knows it. */
data class Sim(val subId: Int, val slot: Int, val carrier: String, val number: String?)

/** Padla leaves calls on a PERSONAL SIM alone; callers no rule matches are work callers on a WORK SIM and personal ones on a MIXED SIM. */
@Serializable
enum class SimRole { PERSONAL, WORK, MIXED }

/**
 * The user's [role] for the SIM card with [subId], null until they choose one, and their optional [label] for it. The [number] is the one Android
 * last reported or, while Android knows none, the one the user entered. It, the [carrier], and the [slot] last seen
 * name the card while it is out of the phone.
 */
@Serializable
data class SimCard(
    val subId: Int,
    val role: SimRole?,
    val label: String? = null,
    val number: String? = null,
    val carrier: String? = null,
    val slot: Int? = null,
)

/** The SIMs in the phone, with their [numbers] if asked for. */
fun Context.activeSims(numbers: Boolean = true): List<Sim> {
    if (checkSelfPermission(READ_PHONE_STATE) != PERMISSION_GRANTED) return emptyList()
    val subscriptions = getSystemService(SubscriptionManager::class.java)
    val withNumbers = numbers && checkSelfPermission(READ_PHONE_NUMBERS) == PERMISSION_GRANTED
    return subscriptions.activeSubscriptionInfoList.orEmpty().sortedBy { it.simSlotIndex }.map {
        val number = if (withNumbers) subscriptions.getPhoneNumber(it.subscriptionId).ifEmpty { null } else null
        Sim(it.subscriptionId, it.simSlotIndex, it.displayName.toString(), number)
    }
}

/** The SIMs [present] in the phone, each with its stored card or null if it has none, and the stored cards of absent SIMs. */
data class SimCards(val present: List<Pair<Sim, SimCard?>>, val absent: List<SimCard>) {
    /** The SIMs in the phone without a role. */
    val new: List<Sim> get() = present.filter { it.second?.role == null }.map { it.first }

    /** Whether a SIM in the phone has calls that Padla screens. */
    val screenable: Boolean get() = present.any { (_, card) -> card?.role.let { it != null && it != SimRole.PERSONAL } }
}

fun simCards(stored: List<SimCard>, present: List<Sim>) = SimCards(
    present.map { sim -> sim to stored.find { it.subId == sim.subId } },
    stored.filter { card -> present.none { it.subId == card.subId } },
)

private fun SimCard.seenAs(sim: Sim) = copy(number = sim.number ?: number, carrier = sim.carrier, slot = sim.slot)

/** Notes what is seen of the [present] SIMs on their stored cards. */
fun Config.withSeen(present: List<Sim>): Config =
    copy(sims = sims.map { card -> present.find { it.subId == card.subId }?.let(card::seenAs) ?: card })

/** Sets the [number] the user entered for the SIM card with [subId], also before it has a role. */
fun Config.withNumber(subId: Int, number: String?, present: Sim?): Config {
    val card = (sims.find { it.subId == subId } ?: SimCard(subId, role = null)).copy(number = number)
    val seen = present?.let { card.copy(carrier = it.carrier, slot = it.slot) } ?: card
    return copy(sims = if (sims.any { it.subId == subId }) sims.map { if (it.subId == subId) seen else it } else sims + seen)
}

/** Sets the [role] of the SIM card with [subId], noting what is seen of it while it is [present]. */
fun Config.withRole(subId: Int, role: SimRole, present: Sim?): Config {
    val card = (sims.find { it.subId == subId } ?: SimCard(subId, role)).copy(role = role)
    val seen = present?.let(card::seenAs) ?: card
    return copy(sims = if (sims.any { it.subId == subId }) sims.map { if (it.subId == subId) seen else it } else sims + seen)
}

/** The [new] SIMs, which have no role, that Padla has not asked about yet. */
fun Observed.unannounced(new: Set<Int>): Set<Int> = new - announced

/** Notes the SIMs Padla [asked] about. One that has a role, one of [withRole], is asked about again if it is forgotten. */
fun Observed.announced(asked: Set<Int>, withRole: Set<Int>): Observed = copy(announced = announced - withRole + asked)

/**
 * The user's label for a SIM, else its number, else its slot and carrier, as last seen while [sim] is null because the
 * card is out of the phone.
 */
fun Context.simName(sim: Sim?, card: SimCard?): String {
    card?.label?.let { return it }
    (sim?.number ?: card?.number)?.let { return it }
    if (sim != null) return slotName(sim)
    val slot = card?.slot
    val carrier = card?.carrier ?: return getString(R.string.sim_card)
    return if (slot == null) carrier else getString(R.string.sim_label, slot + 1, carrier)
}

fun Context.slotName(sim: Sim): String = getString(R.string.sim_label, sim.slot + 1, sim.carrier)
