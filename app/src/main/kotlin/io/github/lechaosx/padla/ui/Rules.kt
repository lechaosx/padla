package io.github.lechaosx.padla.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.insertionIndex
import io.github.lechaosx.padla.moved

/** A contact rule's contact as the phone has it now. */
class RuleContact(val name: String, val numbers: List<String>)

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
 * The rules in the order Padla checks them, ending in everyone else, whom the SIM decides, and then the [contactLabels]
 * of the Contacts app with their rules. A rule that earlier rules always pre-empt shows which ones, as [checkOf] finds
 * them with the contacts as read [contactsRead].
 */
@Composable
fun RulesScreen(
    config: Config,
    contactLabels: List<String>?,
    contactsRead: Int,
    checkOf: suspend (List<CallerRule>) -> RulesCheck?,
    update: ((Config) -> Config) -> Unit,
    onRule: (Int) -> Unit,
    onAdd: (CallerRule) -> Unit,
    onPickContact: () -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    // While a rule is dragged, the list shows the order it would get, and the stored rules change on the drop.
    var shown by remember(config.rules) { mutableStateOf(config.rules) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var draggedFrom by remember { mutableIntStateOf(0) }
    var offset by remember { mutableFloatStateOf(0f) }
    val check = rememberCheck(shown, contactsRead, checkOf)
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

    ScreenScaffold(stringResource(R.string.callers_title), onBack, state = list) {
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
            RuleRow(
                number = index + 1,
                rule = rule,
                name = ruleName(rule.callers, check),
                first = index == 0,
                lifted = lifted,
                missing = missing(rule.callers, contactLabels, check),
                shadow = check?.let { shadowText(it.shadows[index], shown, it) },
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
                modifier = if (lifted) Modifier.zIndex(1f).graphicsLayer { translationY = offset } else Modifier.animateItem(),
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
                    AddButton(R.drawable.ic_keyboard, stringResource(R.string.add_number)) { adding = true }
                    if (shown.none { it.callers == Callers.Contacts }) {
                        AddButton(R.drawable.ic_add, stringResource(R.string.group_contacts)) { onAdd(CallerRule(Callers.Contacts, CallerKind.WORK)) }
                    }
                    if (shown.none { it.callers == Callers.Unknown }) {
                        AddButton(R.drawable.ic_add, stringResource(R.string.add_unknown)) { onAdd(CallerRule(Callers.Unknown, CallerKind.WORK)) }
                    }
                }
            }
        }
        item(key = "labels") {
            ContactLabels(contactLabels, shown, onRule = onRule) { onAdd(CallerRule(Callers.Label(it), CallerKind.WORK)) }
        }
    }
    if (adding) {
        NumberDialog(stringResource(R.string.add_number), "", onDismiss = { adding = false }) {
            onAdd(CallerRule(Callers.Number(it), CallerKind.PERSONAL))
            adding = false
        }
    }
}

/**
 * The labels of the Contacts app, which the user keeps there and Padla only reads, each with the first rule for it or a
 * way to add one.
 */
@Composable
private fun ContactLabels(labels: List<String>?, rules: List<CallerRule>, onRule: (Int) -> Unit, onAdd: (String) -> Unit) {
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(R.string.labels_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp).semantics { heading() },
        )
        Text(
            stringResource(if (labels?.isEmpty() == true) R.string.labels_none else R.string.labels_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
        )
        labels?.forEach { title ->
            val index = rules.indexOfFirst { it.callers == Callers.Label(title) }
            val rule = rules.getOrNull(index)
            MarkRow(
                leading = {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_label), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    }
                },
                trailing = {
                    if (rule != null) {
                        KindMark(rule.kind, 24.dp)
                    } else {
                        Icon(painterResource(R.drawable.ic_add), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { if (rule != null) onRule(index) else onAdd(title) }
                    .padding(start = 16.dp, end = 24.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (rule != null) stringResource(R.string.label_rule, index + 1, stringResource(kindName(rule.kind))) else stringResource(R.string.label_no_rule),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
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
 * A rule at its [number] in the order with the [name] of its callers, its kind and effect, and why it may never decide:
 * its [missing] label or contact, or the [shadow] of earlier rules. The handle reorders it by dragging, or by a menu that
 * moves it within [count].
 */
@Composable
private fun RuleRow(
    number: Int,
    rule: CallerRule,
    name: String,
    first: Boolean,
    lifted: Boolean,
    missing: String?,
    shadow: String?,
    count: Int,
    onClick: () -> Unit,
    onMove: ((Int) -> Unit)?,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier,
) {
    val dim = if (shadow != null) 0.55f else 1f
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
                    Modifier.rail(MaterialTheme.colorScheme.outlineVariant, first)
                },
            )
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 4.dp)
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
        Box(Modifier.padding(start = 8.dp).alpha(dim)) { KindMark(rule.kind) }
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 2.dp)) {
            Column(Modifier.alpha(dim)) {
                val label = rule.callers as? Callers.Label
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (label != null) {
                        Icon(painterResource(R.drawable.ic_label), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                    }
                    Text(
                        label?.title ?: name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { contentDescription = name },
                    )
                }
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
            val description = stringResource(R.string.reorder, name)
            // The gesture outlives the item's recompositions while it moves through the list, so it calls the latest callbacks.
            val start by rememberUpdatedState(onDragStart)
            val move by rememberUpdatedState(onDrag)
            val end by rememberUpdatedState(onDragEnd)
            Box {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    move(amount.y)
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
        // Equal halves put the kind marks of both rows on one column, whatever the length of the names.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(start = 8.dp)) {
            KindMark(kind, 24.dp)
            Text(stringResource(kindName(kind)), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

fun Config.withRule(index: Int, change: (CallerRule) -> CallerRule): Config =
    copy(rules = rules.mapIndexed { i, it -> if (i == index) change(it) else it })

/** Adds [rule] where a rule for its callers goes, and returns where that is. */
fun Config.withNewRule(rule: CallerRule): Pair<Config, Int> {
    val index = rules.insertionIndex(rule.callers)
    return copy(rules = rules.toMutableList().apply { add(index, rule) }) to index
}

/** Edits the rule at [index]: who its callers are, and their own hours. It shows where the rule is and what pre-empts it. */
@Composable
fun RuleScreen(
    config: Config,
    index: Int,
    contactsRead: Int,
    checkOf: suspend (List<CallerRule>) -> RulesCheck?,
    update: ((Config) -> Config) -> Unit,
    onHours: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val rule = config.rules.getOrNull(index) ?: return
    val check = rememberCheck(config.rules, contactsRead, checkOf)
    val shadow = check?.let { shadowText(it.shadows[index], config.rules, it) }
    val number = rule.callers as? Callers.Number
    var editing by remember { mutableStateOf(false) }
    val (glyph, source) = when (val callers = rule.callers) {
        is Callers.Number -> null to null
        is Callers.Contact -> R.drawable.ic_person to stringResource(R.string.source_contact)
        is Callers.Label -> R.drawable.ic_label to stringResource(R.string.source_label)
        Callers.Contacts -> null to stringResource(R.string.source_contacts)
        Callers.Unknown -> null to stringResource(R.string.source_unknown)
    }
    ScreenScaffold(
        (rule.callers as? Callers.Label)?.title ?: ruleName(rule.callers, check),
        onBack,
        actions = {
            if (number != null) {
                IconButton({ editing = true }) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_number)) }
            }
            IconButton({
                onBack()
                update { it.copy(rules = it.rules.filterIndexed { i, _ -> i != index }) }
            }) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete)) }
        },
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    stringResource(R.string.rule_position, index + 1, config.rules.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (source != null) {
                    Row(Modifier.padding(top = 4.dp)) {
                        if (glyph != null) {
                            Icon(painterResource(glyph), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 1.dp, end = 8.dp).size(20.dp))
                        }
                        Column {
                            Text(source, style = MaterialTheme.typography.bodyLarge)
                            val contact = (rule.callers as? Callers.Contact)?.let { check?.contacts[it.key] }
                            if (contact != null && contact.numbers.isNotEmpty()) {
                                Text(
                                    contact.numbers.joinToString("\n"),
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
        item {
            Column(Modifier.selectableGroup().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CallerKind.entries.forEach { kind ->
                    val selected = rule.kind == kind
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                            update { it.withRule(index) { rule -> rule.copy(kind = kind) } }
                        },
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
                Entry(stringResource(R.string.own_hours), { onHours(index) }) {
                    WeekChart(rule.hours, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
    if (number != null && editing) {
        NumberDialog(stringResource(R.string.edit_number), number.number, onDismiss = { editing = false }) { changed ->
            update { it.withRule(index) { rule -> rule.copy(callers = number.copy(number = changed)) } }
            editing = false
        }
    }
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
