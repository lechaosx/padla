package io.github.lechaosx.padla.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Availability
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.R

@Composable
fun ruleName(callers: Callers): String = when (callers) {
    Callers.Contacts -> stringResource(R.string.group_contacts)
    Callers.Unknown -> stringResource(R.string.group_unknown)
    is Callers.Label -> callers.title
    is Callers.Number -> callers.name ?: callers.number
}

@Composable
fun RulesScreen(
    config: Config,
    contactLabels: List<String>,
    onRule: (Int) -> Unit,
    onGroup: (Callers) -> Unit,
    onAdd: (CallerRule) -> Unit,
    onPickContact: () -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var choosingLabel by remember { mutableStateOf(false) }
    val rules = config.rules.withIndex()
    val numbers = rules.filter { it.value.callers is Callers.Number }
    val labelRules = rules.filter { it.value.callers is Callers.Label }
    ScreenScaffold(stringResource(R.string.callers_title), onBack) {
        item {
            Text(
                stringResource(R.string.callers_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        item { SectionTitle(stringResource(R.string.callers_numbers)) }
        if (numbers.isEmpty()) item { EmptyText(stringResource(R.string.callers_numbers_empty)) }
        numbers.forEach { (index, rule) -> item { RuleRow(rule) { onRule(index) } } }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                OutlinedButton(onPickContact) {
                    Icon(painterResource(R.drawable.ic_person), null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.add_from_contacts), modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton({ adding = true }) {
                    Icon(painterResource(R.drawable.ic_keyboard), null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.add_number), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        item { SectionTitle(stringResource(R.string.callers_labels)) }
        if (labelRules.isEmpty()) item { EmptyText(stringResource(R.string.callers_labels_empty)) }
        labelRules.forEach { (index, rule) ->
            item { RuleRow(rule, missing = (rule.callers as Callers.Label).title !in contactLabels) { onRule(index) } }
        }
        item {
            OutlinedButton({ choosingLabel = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                Icon(painterResource(R.drawable.ic_add), null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.add_label), modifier = Modifier.padding(start = 8.dp))
            }
        }
        item { SectionTitle(stringResource(R.string.callers_others)) }
        listOf(Callers.Contacts, Callers.Unknown).forEach { callers ->
            item {
                val existing = rules.find { it.value.callers == callers }
                RuleRow(existing?.value ?: CallerRule(callers, Availability()), withoutRule = existing == null) { onGroup(callers) }
            }
        }
    }
    if (adding) {
        NumberDialog(stringResource(R.string.add_number), "", onDismiss = { adding = false }) {
            onAdd(CallerRule(Callers.Number(it), Availability(Mode.ALWAYS_ALLOWED)))
            adding = false
        }
    }
    if (choosingLabel) {
        val taken = labelRules.map { (it.value.callers as Callers.Label).title }
        LabelDialog(contactLabels.filter { it !in taken }, onDismiss = { choosingLabel = false }) {
            onAdd(CallerRule(Callers.Label(it), Availability()))
            choosingLabel = false
        }
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).semantics { heading() },
    )
}

/**
 * A rule with its effect, or [withoutRule] the callers it would apply to, which the SIM's role decides. A label rule is
 * [missing] while no contact label has its title.
 */
@Composable
private fun RuleRow(rule: CallerRule, withoutRule: Boolean = false, missing: Boolean = false, onClick: () -> Unit) {
    val availability = rule.availability
    val number = rule.callers as? Callers.Number
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (withoutRule) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)) {
            EffectMark(availability.mode.takeUnless { withoutRule })
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(ruleName(rule.callers), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (missing) {
                    Text(stringResource(R.string.label_missing), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                if (number?.name != null) {
                    Text(number.number, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (withoutRule) stringResource(R.string.no_rule) else effectLabel(availability),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (!withoutRule && availability.mode == Mode.OWN_HOURS) {
                    Text(scheduleLabel(availability.hours), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(
                painterResource(R.drawable.ic_chevron),
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
            )
        }
    }
}

/**
 * A rule's effect at a glance, or a mode of null for no rule. Only "always rings" borrows a duty color (Work); the
 * other marks avoid the four duty colors so they don't read as a state.
 */
@Composable
private fun EffectMark(mode: Mode?) {
    if (mode == null) {
        Box(Modifier.size(40.dp).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        return
    }
    val colors = LocalPadlaColors.current
    val (look, icon) = when (mode) {
        Mode.ALWAYS_ALLOWED -> colors.work to R.drawable.ic_ringing
        Mode.ALWAYS_REJECTED -> StateColors(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer) to R.drawable.ic_close
        Mode.WORKING_HOURS -> colors.inactive to R.drawable.ic_hours
        Mode.OWN_HOURS -> StateColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) to R.drawable.ic_clock
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).background(look.container, CircleShape)) {
        Icon(painterResource(icon), null, tint = look.content, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun effectLabel(availability: Availability): String = when (availability.mode) {
    Mode.WORKING_HOURS -> stringResource(R.string.mode_working_hours)
    Mode.ALWAYS_ALLOWED -> stringResource(R.string.mode_always_allowed)
    Mode.ALWAYS_REJECTED -> stringResource(R.string.mode_always_rejected)
    Mode.OWN_HOURS -> stringResource(R.string.mode_own_hours)
}

/**
 * Sets the [mode] of the one rule for all contacts or for unknown numbers ([callers]), adding the rule if there is
 * none, or with a null [mode] removes it.
 */
fun Config.withGroupMode(callers: Callers, mode: Mode?): Config = when {
    mode == null -> copy(rules = rules.filter { it.callers != callers })
    rules.none { it.callers == callers } -> copy(rules = rules + CallerRule(callers, Availability(mode)))
    else -> copy(rules = rules.map { if (it.callers == callers) it.copy(availability = it.availability.copy(mode = mode)) else it })
}

/**
 * Edits the rule at [index] for [callers]. All contacts and unknown numbers may have no rule, a null [index], and then
 * the SIM's role decides.
 */
@Composable
fun RuleScreen(config: Config, index: Int?, callers: Callers, update: ((Config) -> Config) -> Unit, onHours: (Int) -> Unit, onBack: () -> Unit) {
    val rule = index?.let { config.rules.getOrNull(it) }
    val group = callers == Callers.Contacts || callers == Callers.Unknown
    if (rule == null && !group) return
    val number = callers as? Callers.Number
    var editing by remember { mutableStateOf(false) }
    ScreenScaffold(
        ruleName(callers),
        onBack,
        actions = {
            if (number != null) {
                IconButton({ editing = true }) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_number)) }
            }
            if (!group) {
                IconButton({
                    onBack()
                    update { it.copy(rules = it.rules.filterIndexed { i, _ -> i != index }) }
                }) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete)) }
            }
        },
    ) {
        if (number?.name != null) {
            item {
                Text(
                    number.number,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        item {
            Column(Modifier.selectableGroup().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (group) listOf(null) + Mode.entries else Mode.entries).forEach { mode ->
                    val selected = rule?.availability?.mode == mode
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                            update { current ->
                                when {
                                    group -> current.withGroupMode(callers, mode)
                                    index != null && mode != null -> current.withAvailability(index) { it.copy(mode = mode) }
                                    else -> current
                                }
                            }
                        },
                    ) {
                        Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
                            RadioButton(selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (mode == null) stringResource(R.string.mode_no_rule) else effectLabel(Availability(mode)), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(
                                        when (mode) {
                                            null -> R.string.mode_no_rule_summary
                                            Mode.WORKING_HOURS -> R.string.mode_working_hours_summary
                                            Mode.ALWAYS_ALLOWED -> R.string.mode_always_allowed_summary
                                            Mode.ALWAYS_REJECTED -> R.string.mode_always_rejected_summary
                                            Mode.OWN_HOURS -> R.string.mode_own_hours_summary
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
        if (rule != null && rule.availability.mode == Mode.OWN_HOURS) {
            item {
                Entry(stringResource(R.string.mode_own_hours), { onHours(index) }) {
                    WeekChart(rule.availability.hours, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
    if (number != null && editing) {
        NumberDialog(stringResource(R.string.edit_number), number.number, onDismiss = { editing = false }) { changed ->
            update { current ->
                current.copy(rules = current.rules.mapIndexed { i, it -> if (i == index) it.copy(callers = number.copy(number = changed)) else it })
            }
            editing = false
        }
    }
}

@Composable
private fun NumberDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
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
            TextButton({ onConfirm(number.trim()) }, enabled = number.isNotBlank()) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun LabelDialog(labels: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_label)) },
        text = {
            if (labels.isEmpty()) {
                Text(stringResource(R.string.labels_none))
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    labels.forEach { label ->
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(label) }.padding(vertical = 14.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
