package io.github.lechaosx.padla.ui

import android.content.Intent
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Availability
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.NumberRule
import io.github.lechaosx.padla.R
import java.time.format.TextStyle

@Composable
fun ExceptionsCard(config: Config, update: ((Config) -> Config) -> Unit) {
    val context = LocalContext.current
    var adding by remember { mutableStateOf<NumberRule?>(null) }
    val pickContact = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        context.contentResolver.query(uri, arrayOf(Phone.NUMBER, Phone.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) adding = NumberRule(it.getString(0), it.getString(1), Availability(Mode.ALWAYS_ALLOWED))
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            CardTitle(stringResource(R.string.exceptions_title))
            AvailabilityRow(stringResource(R.string.group_contacts), config.contacts) { contacts ->
                update { it.copy(contacts = contacts) }
            }
            AvailabilityRow(stringResource(R.string.group_unknown), config.unknownNumbers) { unknown ->
                update { it.copy(unknownNumbers = unknown) }
            }
            config.numbers.forEachIndexed { index, rule ->
                NumberRow(rule) { changed ->
                    update {
                        it.copy(numbers = it.numbers.toMutableList().apply { if (changed == null) removeAt(index) else set(index, changed) })
                    }
                }
            }
            Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ pickContact.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) }) {
                    Text(stringResource(R.string.add_from_contacts))
                }
                TextButton({ adding = NumberRule("", availability = Availability(Mode.ALWAYS_ALLOWED)) }) {
                    Text(stringResource(R.string.add_number))
                }
            }
        }
    }
    adding?.let { rule ->
        NumberDialog(rule, onDelete = null, onDismiss = { adding = null }) { added ->
            update { it.copy(numbers = it.numbers + added) }
            adding = null
        }
    }
}

@Composable
private fun AvailabilityRow(title: String, availability: Availability, onChange: (Availability) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary(availability), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        modifier = Modifier.clickable { editing = true },
    )
    if (editing) {
        AvailabilityDialog(title, availability, onDismiss = { editing = false }, onConfirm = {
            onChange(it)
            editing = false
        })
    }
}

/** A number's row; [onChange] receives null when the rule is deleted. */
@Composable
private fun NumberRow(rule: NumberRule, onChange: (NumberRule?) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(rule.name ?: rule.number) },
        supportingContent = {
            Text(
                listOfNotNull(rule.number.takeIf { rule.name != null }, summary(rule.availability)).joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        modifier = Modifier.clickable { editing = true },
    )
    if (editing) {
        NumberDialog(
            rule,
            onDelete = {
                onChange(null)
                editing = false
            },
            onDismiss = { editing = false },
        ) {
            onChange(it)
            editing = false
        }
    }
}

@Composable
private fun NumberDialog(rule: NumberRule, onDelete: (() -> Unit)?, onDismiss: () -> Unit, onSave: (NumberRule) -> Unit) {
    var number by remember { mutableStateOf(rule.number) }
    AvailabilityDialog(
        title = rule.name ?: stringResource(R.string.number_title),
        availability = rule.availability,
        confirmEnabled = number.isNotBlank(),
        onDelete = onDelete,
        onDismiss = onDismiss,
        onConfirm = { onSave(rule.copy(number = number.trim(), availability = it)) },
    ) {
        OutlinedTextField(
            value = number,
            onValueChange = { number = it },
            label = { Text(stringResource(R.string.number_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun AvailabilityDialog(
    title: String,
    availability: Availability,
    onDismiss: () -> Unit,
    onConfirm: (Availability) -> Unit,
    confirmEnabled: Boolean = true,
    onDelete: (() -> Unit)? = null,
    header: @Composable () -> Unit = {},
) {
    var mode by remember { mutableStateOf(availability.mode) }
    var hours by remember { mutableStateOf(availability.hours) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                header()
                Column(Modifier.selectableGroup()) {
                    Mode.entries.forEach { option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = mode == option, role = Role.RadioButton) { mode = option }
                                .padding(vertical = 8.dp),
                        ) {
                            RadioButton(selected = mode == option, onClick = null)
                            Text(modeLabel(option), modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
                if (mode == Mode.OWN_HOURS) ScheduleRows(hours) { hours = it }
            }
        },
        confirmButton = {
            TextButton({ onConfirm(Availability(mode, hours)) }, enabled = confirmEnabled) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(it) { Text(stringResource(R.string.delete)) } }
                TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun modeLabel(mode: Mode) = stringResource(
    when (mode) {
        Mode.WORKING_HOURS -> R.string.mode_working_hours
        Mode.ALWAYS_ALLOWED -> R.string.mode_always_allowed
        Mode.OWN_HOURS -> R.string.mode_own_hours
    },
)

@Composable
private fun summary(availability: Availability): String {
    if (availability.mode != Mode.OWN_HOURS) return modeLabel(availability.mode)
    val days = weekDays().filter { it in availability.hours.shifts }
    if (days.isEmpty()) return stringResource(R.string.own_hours_never)
    return stringResource(R.string.own_hours_summary, days.joinToString { dayName(it, TextStyle.SHORT) })
}
