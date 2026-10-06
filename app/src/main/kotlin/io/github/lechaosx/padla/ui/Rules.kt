package io.github.lechaosx.padla.ui

import androidx.activity.compose.BackHandler
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.ContactNumber
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.insertionIndex
import io.github.lechaosx.padla.moved
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** A contact as the phone has it now, by the lookup [key] of a rule for it. */
class RuleContact(val key: String, val name: String, val numbers: List<ContactNumber>)

/** Whether two numbers are one, compared as screening compares them without a SIM: in the network's country. */
@Composable
private fun rememberSameNumber(): (String, String) -> Boolean {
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
 * contact is gone, and for each rule, and last for everyone else, the rules that keep it from ever deciding.
 */
class RulesCheck(val contacts: Map<String, RuleContact>, val shadows: List<List<Int>>)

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
        CallerKind.WORK_OWN_HOURS -> scheduleLabel(rule.hours)
        CallerKind.PERSONAL -> stringResource(R.string.effect_personal)
        CallerKind.BLOCKED -> stringResource(R.string.effect_blocked)
    },
)

/** The rail's center from the start of a row; the numbers sit on it and it ends in the final row's mark. */
private val RAIL = 36.dp

/** What the contacts say about [rules], or null until it is known for them or without access to contacts. */
@Composable
private fun rememberCheck(rules: List<CallerRule>, contactsRead: Int, checkOf: suspend (List<CallerRule>) -> RulesCheck?): RulesCheck? {
    val check by produceState<Pair<Any, RulesCheck?>?>(null, rules, contactsRead) { value = (rules to contactsRead) to checkOf(rules) }
    return check?.takeIf { it.first == (rules to contactsRead) }?.second
}

/** Says which of the [rules] keep a rule from ever deciding, or null if [by] is none. */
@Composable
private fun shadowText(by: List<Int>, rules: List<CallerRule>, check: RulesCheck): String? = when (by.size) {
    0 -> null
    1 -> stringResource(R.string.shadowed_one, by[0] + 1, ruleMention(rules[by[0]].callers, check))
    else -> stringResource(R.string.shadowed_two, by[0] + 1, by[1] + 1)
}

/** A key for the rule at [index] that follows the rule while the list is reordered. */
private fun ruleKey(rules: List<CallerRule>, index: Int): String {
    val callers = rules[index].callers
    return "$callers#${rules.take(index).count { it.callers == callers }}"
}

/**
 * The rules in the order Padla checks them, ending in everyone else, whom the SIM decides. A rule that earlier rules
 * always pre-empt shows which ones, as [checkOf] finds them with the contacts as read [contactsRead]. A swipe either way
 * deletes a rule, and [snackbar] offers to undo it.
 */
@Composable
fun RulesScreen(
    config: Config,
    contactLabels: List<String>?,
    contactsRead: Int,
    checkOf: suspend (List<CallerRule>) -> RulesCheck?,
    update: ((Config) -> Config) -> Unit,
    contactOf: suspend (Callers) -> RuleContact?,
    snackbar: SnackbarHostState,
    onRule: (Int) -> Unit,
    onAdd: (CallerRule) -> Unit,
    onDelete: (Int) -> Unit,
    onPickContact: () -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var choosingLabel by remember { mutableStateOf(false) }
    // Undo belongs to this list; once the user leaves it, the deletion stands.
    DisposableEffect(snackbar) { onDispose { snackbar.currentSnackbarData?.dismiss() } }
    // While a rule is dragged, the list shows the order it would get, and the stored rules change on the drop.
    var shown by remember(config.rules) { mutableStateOf(config.rules) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var draggedFrom by remember { mutableIntStateOf(0) }
    var offset by remember { mutableFloatStateOf(0f) }
    val check = rememberCheck(shown, contactsRead, checkOf)
    // Keyed by the numbers alone, so that reordering the rules keeps the names of their contacts in place.
    val numbers = shown.mapNotNull { (it.callers as? Callers.Number)?.number }.toSet()
    val owners by produceState(emptyMap<String, RuleContact>(), numbers, contactsRead) {
        value = numbers.mapNotNull { number -> contactOf(Callers.Number(number))?.let { number to it } }.toMap()
    }
    val sameNumber = rememberSameNumber()
    val list = rememberLazyListState()

    fun drag(delta: Float) {
        val key = dragged ?: return
        val position = shown.indices.firstOrNull { ruleKey(shown, it) == key } ?: return
        offset += delta
        val items = list.layoutInfo.visibleItemsInfo
        val current = items.find { it.key == key } ?: return
        // Until the list is laid out in the new order, its positions would swap the rule straight back.
        if (current.index != position + 1) return
        val neighbor = if (offset > 0) position + 1 else position - 1
        if (neighbor !in shown.indices) return
        val other = items.find { it.key == ruleKey(shown, neighbor) } ?: return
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
        val to = shown.indices.firstOrNull { ruleKey(shown, it) == key }
        val from = draggedFrom
        if (to != null && to != from) update { it.copy(rules = it.rules.moved(from, to)) }
        dragged = null
        offset = 0f
    }

    ScreenScaffold(stringResource(R.string.callers_title), onBack, state = list, snackbarHost = { SnackbarHost(snackbar) }) {
        item(key = "intro") {
            Text(
                stringResource(R.string.callers_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        itemsIndexed(shown, key = { index, _ -> ruleKey(shown, index) }) { index, rule ->
            val key = ruleKey(shown, index)
            val lifted = dragged == key
            // Remembered, not saved: the list restores saved item state by key, so an undone rule would come back swiped away and delete itself again.
            val swipe = remember { AnchoredDraggableState(SwipeToDismissBoxValue.Settled) }
            // Rules for the same callers take their keys by order, so the next one would inherit a deleted one's swipe.
            LaunchedEffect(shown.size) {
                if (swipe.currentValue != SwipeToDismissBoxValue.Settled) swipe.snapTo(SwipeToDismissBoxValue.Settled)
            }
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
                shadow = check?.let { shadowText(it.shadows[index], shown, it) },
                swipe = swipe,
                onSwiped = { onDelete(index) },
                onClick = { onRule(index) },
                onMove = if (shown.size > 1) {
                    { to -> update { it.copy(rules = it.rules.moved(index, to)) } }
                } else {
                    null
                },
                count = shown.size,
                onDragStart = {
                    dragged = key
                    draggedFrom = shown.indices.first { ruleKey(shown, it) == key }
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
                    .semantics { customActions = listOf(CustomAccessibilityAction(delete) { onDelete(index); true }) },
            )
        }
        item(key = "everyone") {
            EveryoneElse(
                connected = shown.isNotEmpty(),
                shadow = check?.let { shadowText(it.shadows.last(), shown, it) },
            )
        }
        item(key = "add") {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
                Text(stringResource(R.string.add_rule), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    AddButton(R.drawable.ic_person, stringResource(R.string.add_contact), onPickContact)
                    AddButton(R.drawable.ic_number, stringResource(R.string.add_number)) { adding = true }
                    if (contactLabels != null) AddButton(R.drawable.ic_label, stringResource(R.string.add_label)) { choosingLabel = true }
                    if (shown.none { it.callers == Callers.Contacts }) {
                        AddButton(R.drawable.ic_contacts, stringResource(R.string.group_contacts)) { onAdd(CallerRule(Callers.Contacts, CallerKind.WORK)) }
                    }
                    if (shown.none { it.callers == Callers.Unknown }) {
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
            val index = shown.indexOfFirst { it.callers == Callers.Label(title) }
            if (index >= 0) onRule(index) else onAdd(CallerRule(Callers.Label(title), CallerKind.WORK))
            choosingLabel = false
        }
    }
}

/**
 * What a swipe does: deletes the rule. The slot sits at the row's [end] when swiped toward the start, else at its start,
 * and fills what the row has uncovered by its [offset], short of the row, so that its corners stay round on both sides.
 */
@Composable
private fun DeleteBehind(end: Boolean, offset: () -> Float, modifier: Modifier) {
    Box(modifier.padding(horizontal = 4.dp), contentAlignment = if (end) Alignment.CenterEnd else Alignment.CenterStart) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxHeight()
                .layout { measurable, constraints ->
                    val width = (abs(offset()) - 8.dp.toPx()).roundToInt().coerceIn(0, constraints.maxWidth)
                    val slot = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(width, slot.height) { slot.place(0, 0) }
                }
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .wrapContentWidth(if (end) Alignment.End else Alignment.Start, unbounded = true)
                .padding(horizontal = 20.dp),
        ) {
            Icon(painterResource(R.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                stringResource(R.string.delete),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(start = 8.dp),
            )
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
 * applies to, its kind and effect, and why it may never decide:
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
    swipe: AnchoredDraggableState<SwipeToDismissBoxValue>,
    onSwiped: () -> Unit,
    count: Int,
    onClick: () -> Unit,
    onMove: ((Int) -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier,
) {
    val dim = if (shadow != null) 0.55f else 1f
    LaunchedEffect(swipe.settledValue) { if (swipe.settledValue != SwipeToDismissBoxValue.Settled) onSwiped() }
    val swiped by remember(swipe) { derivedStateOf { swipe.offset.takeUnless { it.isNaN() }?.sign ?: 0f } }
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
            .anchoredDraggable(
                swipe,
                Orientation.Horizontal,
                enabled = !lifted && swipe.settledValue == SwipeToDismissBoxValue.Settled,
                flingBehavior = AnchoredDraggableDefaults.flingBehavior(swipe, SwipeToDismissBoxDefaults.positionalThreshold),
            )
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
        Box(
            Modifier
                .weight(1f)
                .clipToBounds()
                .onSizeChanged {
                    val width = it.width.toFloat()
                    swipe.updateAnchors(
                        DraggableAnchors {
                            SwipeToDismissBoxValue.Settled at 0f
                            SwipeToDismissBoxValue.StartToEnd at width
                            SwipeToDismissBoxValue.EndToStart at -width
                        },
                    )
                },
        ) {
            if (swiped != 0f) DeleteBehind(end = swiped < 0, offset = { swipe.offset }, Modifier.matchParentSize())
            Row(Modifier.offset { IntOffset(swipe.offset.takeUnless { it.isNaN() }?.roundToInt() ?: 0, 0) }.padding(vertical = 8.dp)) {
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
private fun Warning(text: String) {
    Row(Modifier.padding(top = 6.dp)) {
        Icon(painterResource(R.drawable.ic_warning), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 1.dp).size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 6.dp))
    }
}

/**
 * The fixed end of the list: everyone no rule matches, whom the SIM's role decides. The rail ends in its mark when
 * rules are [connected] above it; a [shadow] says which rules leave no one else.
 */
@Composable
private fun EveryoneElse(connected: Boolean, shadow: String?) {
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
                if (shadow != null) Box(Modifier.padding(start = 52.dp)) { Warning(shadow) }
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

fun Config.withRule(index: Int, change: (CallerRule) -> CallerRule): Config =
    copy(rules = rules.mapIndexed { i, it -> if (i == index) change(it) else it })

/** Adds [rule] where a rule for its callers goes, and returns where that is. */
fun Config.withNewRule(rule: CallerRule): Pair<Config, Int> {
    val index = rules.insertionIndex(rule.callers)
    return copy(rules = rules.toMutableList().apply { add(index, rule) }) to index
}

/**
 * A [rule] being edited before it is stored: a new rule while [index] is null, else the rule at [index] in
 * [Config.rules], which was [initial] when editing began.
 */
@Serializable
data class RuleDraft(val index: Int?, val initial: CallerRule, val rule: CallerRule) {
    val changed: Boolean get() = rule != initial
}

/** Stores [draft], and returns where its rule is. */
fun Config.withDraft(draft: RuleDraft): Pair<Config, Int> =
    if (draft.index == null) withNewRule(draft.rule) else withRule(draft.index) { draft.rule } to draft.index

/** A deleted [rule] with the rules [next] to it and [previous] to it, which place it back. */
data class DeletedRule(val rule: CallerRule, val next: CallerRule?, val previous: CallerRule?)

/** Removes the rule at [index], and returns what restores it. */
fun Config.withoutRule(index: Int): Pair<Config, DeletedRule?> =
    copy(rules = rules.filterIndexed { i, _ -> i != index }) to rules.getOrNull(index)?.let { DeletedRule(it, rules.getOrNull(index + 1), rules.getOrNull(index - 1)) }

/** Puts a deleted rule back before the rule that followed it, else after the one before it, else last. */
fun Config.withRestoredRule(deleted: DeletedRule): Config {
    val index = deleted.next?.let(rules::indexOf)?.takeIf { it >= 0 }
        ?: deleted.previous?.let(rules::indexOf)?.takeIf { it >= 0 }?.plus(1)
        ?: rules.size
    return copy(rules = rules.toMutableList().apply { add(index, deleted.rule) })
}

/**
 * Edits [draft]: who its callers are, and their own hours. Nothing is stored before [onSave], and closing with unsaved
 * changes asks first. It shows where the rule goes and what pre-empts it there.
 */
@Composable
fun RuleScreen(
    config: Config,
    draft: RuleDraft,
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
    fun close() = if (draft.changed) discarding = true else onClose()
    BackHandler(draft.changed) { discarding = true }
    val source = when (rule.callers) {
        is Callers.Number -> if (contact == null) null else stringResource(R.string.source_number)
        is Callers.Contact -> stringResource(R.string.source_contact)
        is Callers.Label -> stringResource(R.string.source_label)
        Callers.Contacts -> stringResource(R.string.source_contacts)
        Callers.Unknown -> stringResource(R.string.source_unknown)
    }
    val title = (rule.callers as? Callers.Label)?.title ?: contact?.name ?: ruleName(rule.callers, check)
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
                    onSave()
                },
                enabled = draft.index == null || draft.changed,
                modifier = Modifier.padding(start = 4.dp, end = if (draft.index == null) 12.dp else 0.dp),
            ) {
                Text(stringResource(if (draft.index == null) R.string.add else R.string.save))
            }
            if (draft.index != null) {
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
                                onDelete()
                            },
                        )
                    }
                }
            }
        },
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    stringResource(if (draft.index == null) R.string.rule_new_position else R.string.rule_position, index + 1, rules.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (source != null && (contact?.numbers?.size ?: 0) < 2) {
                    Row(Modifier.padding(top = 4.dp)) {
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
                missing(rule.callers, null, check)?.let { Warning(it) }
                if (shadow != null) Warning(shadow)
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
                    WeekChart(rule.hours, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
    if (number != null && editing) {
        NumberDialog(stringResource(R.string.edit_number), number.number, onDismiss = { editing = false }) { changed ->
            onChange(rule.copy(callers = number.copy(number = changed)))
            editing = false
        }
    }
    if (discarding) DiscardDialog(onDiscard = { discarding = false; onClose() }, onKeep = { discarding = false })
}

@Composable
fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.discard_title)) },
        confirmButton = { TextButton(onDiscard) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onKeep) { Text(stringResource(R.string.keep_editing)) } },
    )
}

@Composable
fun NumberDialog(title: String, initial: String, onDismiss: () -> Unit, allowEmpty: Boolean = false, onConfirm: (String) -> Unit) {
    var number by rememberSaveable { mutableStateOf(initial) }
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
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton({ onConfirm(number.trim()) }, enabled = allowEmpty || number.isNotBlank()) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
