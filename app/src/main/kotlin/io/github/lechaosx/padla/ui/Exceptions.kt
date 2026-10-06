package io.github.lechaosx.padla.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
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
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.R

@Composable
fun ruleName(config: Config, rule: Rule): String = when (rule) {
    Rule.Contacts -> stringResource(R.string.group_contacts)
    Rule.Unknown -> stringResource(R.string.group_unknown)
    is Rule.Number -> config.numbers[rule.index].let { it.name ?: it.number }
}

@Composable
fun ExceptionsScreen(
    config: Config,
    onRule: (Rule) -> Unit,
    onPickContact: () -> Unit,
    onAddNumber: (String) -> Unit,
    onBack: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.exceptions_title), onBack) {
        item { SectionTitle(stringResource(R.string.exceptions_groups)) }
        item { RuleRow(config, Rule.Contacts, onRule) }
        item { RuleRow(config, Rule.Unknown, onRule) }
        item { SectionTitle(stringResource(R.string.exceptions_numbers)) }
        if (config.numbers.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.exceptions_numbers_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        config.numbers.indices.forEach { index -> item { RuleRow(config, Rule.Number(index), onRule) } }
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
    }
    if (adding) {
        NumberDialog(stringResource(R.string.add_number), "", onDismiss = { adding = false }) {
            onAddNumber(it)
            adding = false
        }
    }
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

@Composable
private fun RuleRow(config: Config, rule: Rule, onClick: (Rule) -> Unit) {
    val availability = config.availability(rule) ?: return
    val number = (rule as? Rule.Number)?.let { config.numbers[it.index] }
    Surface(
        onClick = { onClick(rule) },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)) {
            EffectMark(availability.mode)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(ruleName(config, rule), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (number?.name != null) {
                    Text(number.number, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(effectLabel(availability), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                if (availability.mode == Mode.OWN_HOURS) {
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

/** A rule's effect at a glance. Only "always rings" borrows a duty color (Práce); the other marks avoid the four duty colors so they don't read as a state. */
@Composable
private fun EffectMark(mode: Mode) {
    val colors = LocalPadlaColors.current
    val (look, icon) = when (mode) {
        Mode.ALWAYS_ALLOWED -> colors.work to R.drawable.ic_ringing
        Mode.WORKING_HOURS -> colors.inactive to R.drawable.ic_rejecting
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
    Mode.OWN_HOURS -> stringResource(R.string.mode_own_hours)
}

@Composable
fun RuleScreen(config: Config, rule: Rule, update: ((Config) -> Config) -> Unit, onHours: () -> Unit, onBack: () -> Unit) {
    val availability = config.availability(rule) ?: return
    val index = (rule as? Rule.Number)?.index
    val number = index?.let { config.numbers[it] }
    var editing by remember { mutableStateOf(false) }
    ScreenScaffold(
        ruleName(config, rule),
        onBack,
        actions = {
            if (index != null) {
                IconButton({ editing = true }) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_number)) }
                IconButton({
                    onBack()
                    update { it.copy(numbers = it.numbers.filterIndexed { i, _ -> i != index }) }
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
                Mode.entries.forEach { mode ->
                    val selected = availability.mode == mode
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                            update { current -> current.availability(rule)?.let { current.withAvailability(rule, it.copy(mode = mode)) } ?: current }
                        },
                    ) {
                        Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
                            RadioButton(selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(effectLabel(Availability(mode)), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(
                                        when (mode) {
                                            Mode.WORKING_HOURS -> R.string.mode_working_hours_summary
                                            Mode.ALWAYS_ALLOWED -> R.string.mode_always_allowed_summary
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
        if (availability.mode == Mode.OWN_HOURS) {
            item {
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.mode_own_hours),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        FilledTonalButton(onHours) {
                            Icon(painterResource(R.drawable.ic_edit), null, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.edit_hours), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    WeekChart(availability.hours, axis = true, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
    }
    if (number != null && editing) {
        NumberDialog(stringResource(R.string.edit_number), number.number, onDismiss = { editing = false }) { changed ->
            update { it.copy(numbers = it.numbers.mapIndexed { i, numberRule -> if (i == index) numberRule.copy(number = changed) else numberRule }) }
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
