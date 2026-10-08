package io.github.lechaosx.padla.ui

import androidx.activity.compose.BackHandler
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.ContactNumber
import io.github.lechaosx.padla.HourRule
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.insertionIndex
import io.github.lechaosx.padla.moved
import io.github.lechaosx.padla.movedBefore
import io.github.lechaosx.padla.permanent
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

/** A contact as the phone has it now, by the lookup [key] of a rule for it. */
class RuleContact(val key: String, val name: String, val numbers: List<ContactNumber>)

/** Whether two numbers are one, compared as screening compares them without a SIM: in the network's country. */
@Composable
internal fun rememberSameNumber(): (String, String) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        val country = context.getSystemService(TelephonyManager::class.java).networkCountryIso
        { a, b -> PhoneNumberUtils.areSamePhoneNumber(a, b, country) }
    }
}

/** The [number] of [contact] with its type, as the Contacts app names it. */
@Composable
private fun numberWithType(number: String, contact: RuleContact, sameNumber: (String, String) -> Boolean): String =
    contact.numbers.find { sameNumber(it.number, number) }?.let { stringResource(R.string.contact_number, number, it.type) } ?: number

/**
 * What the phone's contacts say about a list of rules: the contact of each contact rule by its key, missing while the
 * contact is gone, and for each rule the rule that keeps it from ever deciding, if any.
 */
class RulesCheck(val contacts: Map<String, RuleContact>, val shadows: List<Int?>)

/** Names the [callers], with a contact's current name from [check] once it is known. */
@Composable
fun ruleName(callers: Callers, check: RulesCheck? = null): String = when (callers) {
    Callers.Contacts -> stringResource(R.string.group_contacts)
    Callers.Unknown -> stringResource(R.string.group_unknown)
    is Callers.Label -> stringResource(R.string.rule_label, callers.title)
    is Callers.Number -> callers.number
    is Callers.Contact -> check?.contacts[callers.key]?.name ?: callers.name
}

/** Names the [callers] within a sentence. */
@Composable
private fun ruleMention(callers: Callers, check: RulesCheck): String = when (callers) {
    Callers.Contacts -> stringResource(R.string.by_contacts)
    Callers.Unknown -> stringResource(R.string.by_unknown)
    is Callers.Label -> stringResource(R.string.by_label, callers.title)
    else -> ruleName(callers, check)
}

/** Why a rule for [callers] matches no one by itself: its contact is gone or has no number, or no label has its title. */
@Composable
private fun missing(callers: Callers, contactLabels: List<String>?, check: RulesCheck?): String? = when {
    callers is Callers.Label && contactLabels != null && callers.title !in contactLabels -> stringResource(R.string.label_missing)
    callers !is Callers.Contact || check == null -> null
    callers.key !in check.contacts -> stringResource(R.string.contact_missing)
    check.contacts.getValue(callers.key).numbers.isEmpty() -> stringResource(R.string.contact_no_numbers)
    else -> null
}

private fun sourceGlyph(callers: Callers) = when (callers) {
    is Callers.Contact -> R.drawable.ic_person
    is Callers.Number -> R.drawable.ic_number
    is Callers.Label -> R.drawable.ic_label
    Callers.Contacts -> R.drawable.ic_contacts
    Callers.Unknown -> R.drawable.ic_unknown
}

fun kindName(kind: CallerKind) = when (kind) {
    CallerKind.WORK -> R.string.kind_work
    CallerKind.WORK_OWN_HOURS -> R.string.kind_work_own_hours
    CallerKind.PERSONAL -> R.string.kind_personal
    CallerKind.BLOCKED -> R.string.kind_blocked
}

/**
 * Who a caller is, as a rounded square so that it never reads as a state, which is round. Work callers, whom the
 * hours decide, are outlined in ink; personal and blocked callers, whom no hours decide, are filled, in ink and in the
 * error red.
 */
@Composable
fun KindMark(kind: CallerKind, size: Dp = 40.dp) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(size * 0.3f)
    val (container, content) = when (kind) {
        CallerKind.WORK, CallerKind.WORK_OWN_HOURS -> scheme.background to scheme.onSurface
        CallerKind.PERSONAL -> scheme.inverseSurface to scheme.inverseOnSurface
        CallerKind.BLOCKED -> scheme.errorContainer to scheme.onErrorContainer
    }
    val icon = when (kind) {
        CallerKind.WORK -> R.drawable.ic_kind_work
        CallerKind.WORK_OWN_HOURS -> R.drawable.ic_kind_work_own_hours
        CallerKind.PERSONAL -> R.drawable.ic_kind_personal
        CallerKind.BLOCKED -> R.drawable.ic_kind_blocked
    }
    val outlined = kind == CallerKind.WORK || kind == CallerKind.WORK_OWN_HOURS
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .background(container, shape)
            .then(if (outlined) Modifier.border(1.5.dp, scheme.outline, shape) else Modifier),
    ) {
        Icon(painterResource(icon), null, tint = content, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun ruleEffect(rule: CallerRule): String = stringResource(
    R.string.rule_effect,
    stringResource(kindName(rule.kind)),
    when (rule.kind) {
        CallerKind.WORK -> stringResource(R.string.effect_work)
        CallerKind.WORK_OWN_HOURS -> weekLabel(rule.hours)
        CallerKind.PERSONAL -> stringResource(R.string.effect_personal)
        CallerKind.BLOCKED -> stringResource(R.string.effect_blocked)
    },
)

/** The rail's center from the start of a row; the numbers sit on it and it ends in the final row's mark. */
private val RAIL = 36.dp

/** What the contacts say about [rules], or null until it is known for them or without access to contacts. */
@Composable
internal fun rememberCheck(rules: List<CallerRule>, contactsRead: Int, checkOf: suspend (List<CallerRule>) -> RulesCheck?): RulesCheck? {
    val check by produceState<Pair<Any, RulesCheck?>?>(null, rules, contactsRead) { value = (rules to contactsRead) to checkOf(rules) }
    return check?.takeIf { it.first == (rules to contactsRead) }?.second
}

/** Says which of the [rules] keeps a rule from ever deciding, or null if [by] is none. */
@Composable
private fun shadowText(by: Int?, rules: List<CallerRule>, check: RulesCheck): String? =
    by?.let { stringResource(R.string.shadowed_one, it + 1, ruleMention(rules[it].callers, check)) }


/**
 * The rules in the order Padla checks them, ending in everyone else, whom the SIM decides. A rule that earlier rules
 * always pre-empt shows which ones, as [checkOf] finds them with the contacts as read [contactsRead], and a rule with a
 * span shows it as of [now]. A swipe either way deletes a rule, and [snackbar] offers to undo it.
 */
@Composable
fun RulesScreen(
    config: Config,
    now: LocalDateTime,
    contactLabels: List<String>?,
    contactsRead: Int,
    checkOf: suspend (List<CallerRule>) -> RulesCheck?,
    update: ((Config) -> Config) -> Unit,
    contactOf: suspend (Callers) -> RuleContact?,
    snackbar: SnackbarHostState,
    onRule: (id: Long) -> Unit,
    onAdd: (CallerRule) -> Unit,
    onDelete: (id: Long) -> Unit,
    onPickContact: () -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var choosingLabel by remember { mutableStateOf(false) }
    // Undo belongs to this list; once the user leaves it, the deletion stands.
    DisposableEffect(snackbar) { onDispose { snackbar.currentSnackbarData?.dismiss() } }
    // While a rule is dragged, the list shows the order it would get, and the stored rules change on the drop.
    var shown by remember(config.rules) { mutableStateOf(config.rules) }
    var dragged by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    // The rows' warnings follow the stored rules, and change only while nothing is dragged or touched, so that no row
    // changes its height under the finger, also when a lookup of the contacts finishes.
    val fresh = rememberCheck(config.rules, contactsRead, checkOf)
    val touching = remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf<Pair<List<CallerRule>, RulesCheck>?>(null) }
    LaunchedEffect(fresh, touching.value, dragged) {
        if (fresh != null && !touching.value && dragged == null) checked = config.rules to fresh
    }
    val check = checked?.second
    // Keyed by the numbers alone, so that reordering the rules keeps the names of their contacts in place.
    val numbers = shown.mapNotNull { (it.callers as? Callers.Number)?.number }.toSet()
    val owners by produceState(emptyMap<String, RuleContact>(), numbers, contactsRead) {
        value = numbers.mapNotNull { number -> contactOf(Callers.Number(number))?.let { number to it } }.toMap()
    }
    val sameNumber = rememberSameNumber()
    val list = rememberLazyListState()

    fun drag(delta: Float) {
        val key = dragged ?: return
        val position = shown.indexOfFirst { it.id == key }.takeIf { it >= 0 } ?: return
        offset += delta
        val items = list.layoutInfo.visibleItemsInfo
        val current = items.find { it.key == key } ?: return
        // Until the list is laid out in the new order, its positions would swap the rule straight back.
        if (current.index != position + 1) return
        val neighbor = if (offset > 0) position + 1 else position - 1
        if (neighbor !in shown.indices) return
        val other = items.find { it.key == shown[neighbor].id } ?: return
        val top = current.offset + offset
        if (offset > 0 && top + current.size > other.offset + other.size / 2) {
            shown = shown.moved(position, neighbor)
            offset -= (other.offset + other.size) - (current.offset + current.size)
        } else if (offset < 0 && top < other.offset + other.size / 2) {
            shown = shown.moved(position, neighbor)
            offset -= other.offset - current.offset
        }
    }

    // Scrolls while the dragged rule is held near an edge, so that it can reach rules out of view.
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val step = with(LocalDensity.current) { 6.dp.toPx() }
    LaunchedEffect(dragged) {
        val key = dragged ?: return@LaunchedEffect
        while (true) {
            withFrameNanos {}
            val info = list.layoutInfo
            val current = info.visibleItemsInfo.find { it.key == key } ?: continue
            val top = current.offset + offset
            val speed = when {
                top < edge -> -step
                top + current.size > info.viewportEndOffset - edge -> step
                else -> continue
            }
            offset += list.scrollBy(speed)
            drag(0f)
        }
    }

    fun drop() {
        val key = dragged ?: return
        val to = shown.indexOfFirst { it.id == key }
        if (to >= 0 && shown != config.rules) update { it.copy(rules = it.rules.movedBefore(key, shown.getOrNull(to + 1)?.id)) }
        dragged = null
        offset = 0f
    }

    ScreenScaffold(stringResource(R.string.callers_title), onBack, state = list, snackbarHost = { SnackbarHost(snackbar) }, modifier = Modifier.touching(touching)) {
        item(key = "intro") {
            Text(
                stringResource(R.string.callers_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        itemsIndexed(shown, key = { _, rule -> rule.id }) { index, rule ->
            val lifted = dragged == rule.id
            val swipe = rememberSwipe()
            val ruleNumber = (rule.callers as? Callers.Number)?.number
            val owner = ruleNumber?.let { owners[it] }
            val name = owner?.name ?: ruleName(rule.callers, check)
            val detail = ruleNumber?.let { number -> owner?.let { numberWithType(number, it, sameNumber) } }
            val delete = stringResource(R.string.delete_rule, index + 1, listOfNotNull(name, detail).joinToString(", "))
            RuleRow(
                number = index + 1,
                rule = rule,
                name = name,
                detail = detail,
                lifted = lifted,
                missing = missing(rule.callers, contactLabels, check),
                shadow = checked?.let { (rules, check) -> rules.indexOfFirst { it.id == rule.id }.takeIf { it >= 0 }?.let { shadowText(check.shadows[it], rules, check) } },
                now = now,
                swipe = swipe,
                onSwiped = { onDelete(rule.id) },
                onClick = { onRule(rule.id) },
                onMove = if (shown.size > 1) {
                    { to ->
                        // Before the rule that will follow it: the one now at its target, or the one after that downwards.
                        val before = shown.getOrNull(if (to > index) to + 1 else to)?.id
                        update { it.copy(rules = it.rules.movedBefore(rule.id, before)) }
                    }
                } else {
                    null
                },
                count = shown.size,
                onDragStart = {
                    dragged = rule.id
                    offset = 0f
                },
                onDrag = ::drag,
                onDragEnd = ::drop,
                // A swiped-away rule is already out of sight, so it leaves without fading.
                modifier = (if (lifted) {
                    Modifier.zIndex(1f).graphicsLayer { translationY = offset }
                } else {
                    Modifier.animateItem(fadeOutSpec = null).rail(MaterialTheme.colorScheme.outlineVariant, first = index == 0)
                })
                    .semantics { customActions = listOf(CustomAccessibilityAction(delete) { onDelete(rule.id); true }) },
            )
        }
        item(key = "everyone") {
            EveryoneElse(connected = shown.isNotEmpty())
        }
        item(key = "add") {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
                Text(stringResource(R.string.add_rule), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    AddButton(R.drawable.ic_person, stringResource(R.string.add_contact), onPickContact)
                    AddButton(R.drawable.ic_number, stringResource(R.string.add_number)) { adding = true }
                    if (contactLabels != null) AddButton(R.drawable.ic_label, stringResource(R.string.add_label)) { choosingLabel = true }
                    // Rules with a span may share their callers with one rule without, which these add.
                    if (shown.none { it.callers == Callers.Contacts && it.permanent }) {
                        AddButton(R.drawable.ic_contacts, stringResource(R.string.group_contacts)) { onAdd(CallerRule(Callers.Contacts, CallerKind.WORK)) }
                    }
                    if (shown.none { it.callers == Callers.Unknown && it.permanent }) {
                        AddButton(R.drawable.ic_unknown, stringResource(R.string.add_unknown)) { onAdd(CallerRule(Callers.Unknown, CallerKind.WORK)) }
                    }
                }
            }
        }
    }
    if (adding) {
        NumberDialog(stringResource(R.string.add_number_title), "", onDismiss = { adding = false }) {
            onAdd(CallerRule(Callers.Number(it), CallerKind.PERSONAL))
            adding = false
        }
    }
    if (choosingLabel && contactLabels != null) {
        LabelDialog(contactLabels, shown, onDismiss = { choosingLabel = false }) { title ->
            val rule = shown.find { it.callers == Callers.Label(title) && it.permanent }
            if (rule != null) onRule(rule.id) else onAdd(CallerRule(Callers.Label(title), CallerKind.WORK))
            choosingLabel = false
        }
    }
}

/**
 * Chooses one of the [labels] of the Contacts app, which the user keeps there and Padla only reads, each with the first
 * of the [rules] for it.
 */
@Composable
private fun LabelDialog(labels: List<String>, rules: List<CallerRule>, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_label)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(if (labels.isEmpty()) R.string.labels_none else R.string.labels_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                labels.forEach { title ->
                    val index = rules.indexOfFirst { it.callers == Callers.Label(title) }
                    val rule = rules.getOrNull(index)
                    MarkRow(
                        leading = { Icon(painterResource(R.drawable.ic_label), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp)) },
                        trailing = { if (rule != null) KindMark(rule.kind, 24.dp) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onChoose(title) },
                    ) {
                        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (rule != null) {
                            Text(
                                stringResource(R.string.label_rule, index + 1, stringResource(kindName(rule.kind))),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun AddButton(icon: Int, text: String, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier = Modifier.padding(bottom = 8.dp)) {
        Icon(painterResource(icon), null, modifier = Modifier.size(18.dp))
        Text(text, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Draws the rail behind a row from its top, or with [first] from its number, to its bottom. */
private fun Modifier.rail(color: Color, first: Boolean): Modifier = drawBehind {
    // Rows are 12dp apart, so the rail reaches up across the gap to meet the row above.
    val top = if (first) 30.dp.toPx() else -12.dp.toPx()
    drawLine(color, Offset(RAIL.toPx(), top), Offset(RAIL.toPx(), size.height), 2.dp.toPx())
}

/**
 * A rule at its [number] in the order with the [name] of its callers and a [detail] such as which number of a contact it
 * applies to, its kind and effect, its span as of [now], dimmed until it starts, and why it may never decide:
 * its [missing] label or contact, or the [shadow] of earlier rules. The handle reorders it by dragging, or by a menu that
 * moves it within [count]. A [swipe] slides it away beside its number, which stays on the rail, and calls [onSwiped].
 */
@Composable
private fun RuleRow(
    number: Int,
    rule: CallerRule,
    name: String,
    detail: String?,
    lifted: Boolean,
    missing: String?,
    shadow: String?,
    now: LocalDateTime,
    swipe: Swipe,
    onSwiped: () -> Unit,
    count: Int,
    onClick: () -> Unit,
    onMove: ((Int) -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier,
) {
    val pending = rule.from != null && rule.from > now
    val dim = if (shadow != null || pending) 0.55f else 1f
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (lifted) {
                    Modifier
                        .padding(horizontal = 4.dp)
                        .shadow(8.dp, RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp))
                } else {
                    Modifier
                },
            )
            .swipeable(swipe, enabled = !lifted)
            .clickable(onClick = onClick)
            .padding(start = 16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 12.dp)
                .width(40.dp)
                .alpha(dim)
                .background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background),
        ) {
            Text(
                "$number",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        // The whole row takes the swipe, but only what follows the number slides, so the number stays on the rail.
        SwipedAway(swipe, onSwiped, Modifier.weight(1f)) {
            Row(Modifier.padding(vertical = 8.dp)) {
                Box(Modifier.padding(start = 8.dp).alpha(dim)) { KindMark(rule.kind) }
                Column(Modifier.weight(1f).padding(start = 14.dp, top = 2.dp)) {
                    Column(Modifier.alpha(dim)) {
                        val label = rule.callers as? Callers.Label
                        Row {
                            // Centered on the first line, as a long name wraps.
                            val line = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
                            Box(Modifier.padding(end = 6.dp).height(line), contentAlignment = Alignment.Center) {
                                Icon(painterResource(sourceGlyph(rule.callers)), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                label?.title ?: name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { contentDescription = name },
                            )
                        }
                        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            ruleEffect(rule),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        val span = when {
                            pending && rule.until != null -> spanLine(rule.from, rule.until, now)
                            pending -> stringResource(R.string.span_from, moment(rule.from, now))
                            rule.until != null -> stringResource(R.string.status_until, moment(rule.until, now, end = true))
                            else -> null
                        }
                        if (span != null) Text(span, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (missing != null) Warning(missing)
                    if (shadow != null) Warning(shadow)
                }
                if (onMove != null) {
                    var menu by remember { mutableStateOf(false) }
                    val description = stringResource(R.string.reorder, number, listOfNotNull(name, detail).joinToString(", "))
                    // The gesture outlives the item's recompositions while it moves through the list, so it calls the latest callbacks.
                    val start by rememberUpdatedState(onDragStart)
                    val move by rememberUpdatedState(onDrag)
                    val end by rememberUpdatedState(onDragEnd)
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                // Vertical only, so that a horizontal swipe from the handle deletes the rule like one from the rest of the row.
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { start() },
                                        onVerticalDrag = { change, amount ->
                                            change.consume()
                                            move(amount)
                                        },
                                        onDragEnd = { end() },
                                        onDragCancel = { end() },
                                    )
                                }
                                .clickable(role = Role.Button) { menu = true }
                                .semantics { contentDescription = description },
                        ) {
                            Icon(painterResource(R.drawable.ic_drag), null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.move_up)) },
                                enabled = number > 1,
                                onClick = {
                                    menu = false
                                    onMove(number - 2)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.move_down)) },
                                enabled = number < count,
                                onClick = {
                                    menu = false
                                    onMove(number)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Warning(text: String) {
    Row(Modifier.padding(top = 6.dp)) {
        Icon(painterResource(R.drawable.ic_warning), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 1.dp).size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 6.dp))
    }
}

/**
 * The fixed end of the list: everyone no rule matches, whom the SIM's role decides. The rail ends in its mark when
 * rules are [connected] above it.
 */
@Composable
private fun EveryoneElse(connected: Boolean) {
    Column(Modifier.fillMaxWidth().then(if (connected) Modifier.rail(MaterialTheme.colorScheme.outlineVariant, first = false) else Modifier)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            // Wider than the rules above, as the floor they rest on, with its mark where the rail ends.
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
        ) {
            Column(Modifier.padding(start = 16.dp, end = 28.dp, top = 14.dp, bottom = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A bare glyph, as a container would read as a fifth kind of caller or, round, as a state.
                    Icon(painterResource(R.drawable.ic_everyone), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                    Column(Modifier.padding(start = 20.dp)) {
                        Text(stringResource(R.string.everyone_else), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.everyone_else_summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(Modifier.padding(start = 52.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimDefault(R.drawable.ic_sim_work, stringResource(R.string.final_work_sim), CallerKind.WORK)
                    SimDefault(R.drawable.ic_sim_mixed, stringResource(R.string.final_mixed_sim), CallerKind.PERSONAL)
                }
            }
        }
    }
}

/** On a SIM of the role named [sim], with its [icon], everyone else is of [kind]. */
@Composable
private fun SimDefault(icon: Int, sim: String, kind: CallerKind) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(sim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
        Text(stringResource(kindName(kind)), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp, end = 8.dp))
        KindMark(kind, 24.dp)
    }
}

/** Adds [rule] where a rule like it goes, with a new id unless it has one, and returns where that is. */
fun Config.withNewRule(rule: CallerRule): Pair<Config, Int> {
    val index = rules.insertionIndex(rule)
    val stored = if (rule.id == 0L) rule.copy(id = nextId) else rule
    return copy(rules = rules.toMutableList().apply { add(index, stored) }, nextId = if (rule.id == 0L) nextId + 1 else nextId) to index
}

/** A [rule] being edited before it is stored, which was [initial] when editing began: a new rule while its id is 0. */
@Serializable
data class RuleDraft(val initial: CallerRule, val rule: CallerRule) {
    val new: Boolean get() = initial.id == 0L

    val changed: Boolean get() = rule != initial
}

/**
 * Stores [draft] in the rule with its id, or as a new rule if it has none any more, as when its span ended while it was
 * edited, and returns where its rule is.
 */
fun Config.withDraft(draft: RuleDraft): Pair<Config, Int> {
    val index = rules.indexOfFirst { it.id == draft.initial.id }
    if (draft.new || index < 0) return withNewRule(draft.rule)
    return copy(rules = rules.toMutableList().apply { set(index, draft.rule) }) to index
}

/** A deleted [rule] with the ids of the rules [next] to it and [previous] to it, which place it back. */
data class DeletedRule(val rule: CallerRule, val next: Long?, val previous: Long?)

/** Removes the rule with [id], and returns what restores it. */
fun Config.withoutRule(id: Long): Pair<Config, DeletedRule?> {
    val index = rules.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return this to null
    return copy(rules = rules.filter { it.id != id }) to DeletedRule(rules[index], rules.getOrNull(index + 1)?.id, rules.getOrNull(index - 1)?.id)
}

/** Puts a deleted rule back before the rule that followed it, else after the one before it, else last. */
fun Config.withRestoredRule(deleted: DeletedRule): Config {
    val index = rules.indexOfFirst { it.id == deleted.next }.takeIf { deleted.next != null && it >= 0 }
        ?: rules.indexOfFirst { it.id == deleted.previous }.takeIf { deleted.previous != null && it >= 0 }?.plus(1)
        ?: rules.size
    return copy(rules = rules.toMutableList().apply { add(index, deleted.rule) })
}

/**
 * Edits [draft]: who its callers are, their own hours, and when the rule applies as of [now]. Nothing is stored before
 * [onSave], and closing asks first when it would lose a new rule or a change. It shows where the rule goes and what
 * pre-empts it there.
 */
@Composable
fun RuleScreen(
    config: Config,
    draft: RuleDraft,
    now: LocalDateTime,
    contactsRead: Int,
    checkOf: suspend (List<CallerRule>) -> RulesCheck?,
    contactOf: suspend (Callers) -> RuleContact?,
    onChange: (CallerRule) -> Unit,
    onHours: (title: String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val rule = draft.rule
    // The configuration as it was when the rule was saved or deleted, so that the closing dialog shows it unchanged.
    var closing by remember { mutableStateOf<Config?>(null) }
    val (drafted, index) = (closing ?: config).withDraft(draft)
    val rules = drafted.rules
    val check = rememberCheck(rules, contactsRead, checkOf)
    val shadow = check?.let { shadowText(it.shadows[index], rules, it) }
    val number = rule.callers as? Callers.Number
    // The contact as editing began, so that it stays while the draft switches between it and its numbers.
    val subject by produceState<RuleContact?>(null, draft.initial.callers, contactsRead) { value = contactOf(draft.initial.callers) }
    val initialNumber = draft.initial.callers as? Callers.Number
    val sameNumber = rememberSameNumber()
    val own = number?.let { subject?.numbers?.find { sameNumber(it.number, number.number) } }
    val contact = subject?.takeIf { rule.callers is Callers.Contact || own != null }
    var editing by remember { mutableStateOf(false) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    // A left editor stays composed while it animates away, and Back then must not ask about it.
    var left by remember { mutableStateOf(false) }
    val asks = !left && (draft.new || draft.changed)
    fun close() = if (asks) discarding = true else onClose()
    BackHandler(asks) { discarding = true }
    val source = when (rule.callers) {
        is Callers.Number -> if (contact == null) null else stringResource(R.string.source_number)
        is Callers.Contact -> stringResource(R.string.source_contact)
        is Callers.Label -> stringResource(R.string.source_label)
        Callers.Contacts -> stringResource(R.string.source_contacts)
        Callers.Unknown -> stringResource(R.string.source_unknown)
    }
    val title = (rule.callers as? Callers.Label)?.title ?: contact?.name ?: ruleName(rule.callers, check)
    val problem = when {
        !validSpan(rule.from, rule.until, now) -> stringResource(R.string.span_invalid)
        else -> missing(rule.callers, null, check) ?: shadow
    }
    val outcome = LocalContext.current.callerOutcome(title, rule, problem, now)
    ScreenScaffold(
        title,
        ::close,
        closes = true,
        actions = {
            if (number != null && contact == null) {
                IconButton({ editing = true }) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_number)) }
            }
            TextButton(
                {
                    closing = config
                    left = true
                    onSave()
                },
                enabled = (draft.new || draft.changed) && validSpan(rule.from, rule.until, now),
                modifier = Modifier.padding(start = 4.dp, end = if (draft.new) 12.dp else 0.dp),
            ) {
                Text(stringResource(if (draft.new) R.string.add else R.string.save))
            }
            if (!draft.new) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    IconButton({ menu = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                            onClick = {
                                menu = false
                                closing = config
                                left = true
                                onDelete()
                            },
                        )
                    }
                }
            }
        },
    ) {
        item { StatusLine(outcome) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                if (source != null && (contact?.numbers?.size ?: 0) < 2) {
                    Row {
                        Icon(painterResource(sourceGlyph(rule.callers)), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 1.dp, end = 8.dp).size(20.dp))
                        Column {
                            Text(source, style = MaterialTheme.typography.bodyLarge)
                            contact?.numbers?.forEach {
                                Text(
                                    stringResource(R.string.contact_number, it.number, it.type),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (contact != null && contact.numbers.size > 1) {
            item {
                val everyNumber = draft.initial.callers as? Callers.Contact ?: Callers.Contact(contact.key, contact.name)
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.applies_to), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() })
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.selectableGroup().padding(vertical = 4.dp)) {
                            @Composable
                            fun Choice(selected: Boolean, text: String, summary: String, callers: Callers) = MarkRow(
                                leading = { RadioButton(selected, onClick = null, modifier = Modifier.padding(start = 8.dp)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(selected, role = Role.RadioButton) { onChange(rule.copy(callers = callers)) }
                                    .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                            ) {
                                Text(text, style = MaterialTheme.typography.bodyLarge)
                                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Choice(rule.callers is Callers.Contact, stringResource(R.string.all_numbers), stringResource(R.string.all_numbers_summary), everyNumber)
                            contact.numbers.forEach {
                                // The number as the rule had it, so that choosing it again leaves the rule unchanged.
                                val callers = initialNumber?.takeIf { initial -> sameNumber(initial.number, it.number) } ?: Callers.Number(it.number)
                                Choice(own == it, it.number, it.type, callers)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.selectableGroup().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CallerKind.entries.forEach { kind ->
                    val selected = rule.kind == kind
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { onChange(rule.copy(kind = kind)) },
                    ) {
                        MarkRow(
                            leading = { RadioButton(selected, onClick = null, modifier = Modifier.padding(start = 8.dp)) },
                            trailing = { KindMark(kind, 32.dp) },
                            modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
                        ) {
                            Text(stringResource(kindName(kind)), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(
                                    when (kind) {
                                        CallerKind.WORK -> R.string.kind_work_summary
                                        CallerKind.WORK_OWN_HOURS -> R.string.kind_work_own_hours_summary
                                        CallerKind.PERSONAL -> R.string.kind_personal_summary
                                        CallerKind.BLOCKED -> R.string.kind_blocked_summary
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
        if (rule.kind == CallerKind.WORK_OWN_HOURS) {
            item {
                Entry(stringResource(R.string.own_hours), { onHours(title) }) {
                    WeekChart(rule.hours.map { HourRule(it) }, LocalDateTime.now(), Modifier.padding(top = 10.dp))
                }
            }
        }
        item {
            WhenSection(rule.from, rule.until, now, rulePresets(now), open = true) { from, until -> onChange(rule.copy(from = from, until = until)) }
        }
    }
    if (number != null && editing) {
        NumberDialog(stringResource(R.string.edit_number), number.number, onDismiss = { editing = false }) { changed ->
            onChange(rule.copy(callers = number.copy(number = changed)))
            editing = false
        }
    }
    if (discarding) {
        DiscardDialog(if (draft.new) R.string.discard_rule_new else R.string.discard_title, onDiscard = { discarding = false; left = true; onClose() }, onKeep = { discarding = false })
    }
}

@Composable
fun DiscardDialog(title: Int, onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(title)) },
        confirmButton = { TextButton(onDiscard) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onKeep) { Text(stringResource(R.string.keep_editing)) } },
    )
}

@Composable
fun NumberDialog(title: String, initial: String, onDismiss: () -> Unit, allowEmpty: Boolean = false, onConfirm: (String) -> Unit) {
    var number by rememberSaveable { mutableStateOf(initial) }
    // Something typed without a digit is no number.
    val wrong = number.isNotBlank() && number.none { it.isDigit() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = number,
                onValueChange = { number = it },
                label = { Text(stringResource(R.string.number_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                isError = wrong,
                // Always there, so the error takes the help's place and nothing moves.
                supportingText = { Text(stringResource(if (wrong) R.string.number_wrong else R.string.number_help)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton({ onConfirm(number.trim()) }, enabled = !wrong && (allowEmpty || number.isNotBlank())) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
