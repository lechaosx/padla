package io.github.lechaosx.padla.ui

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.Shift
import io.github.lechaosx.padla.moment
import io.github.lechaosx.padla.timeFormat
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun rememberTimeFormat(date: String = ""): DateTimeFormatter {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val locale = LocalLocale.current.platformLocale
    return remember(date, is24Hour, locale) { timeFormat(locale, is24Hour, date) }
}

fun weekDays(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0L..6L).map(first::plus)
}

fun dayName(day: DayOfWeek, style: TextStyle): String =
    day.getDisplayName(style, Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }

@Composable
fun moment(time: LocalDateTime) = LocalContext.current.moment(time)

/** One row per weekday; tapping a row edits that day's shift. */
@Composable
fun ScheduleRows(schedule: Schedule, onChange: (Schedule) -> Unit) {
    var editing by remember { mutableStateOf<DayOfWeek?>(null) }
    val timeFormat = rememberTimeFormat()
    weekDays().forEach { day ->
        val shift = schedule.shifts[day]
        ListItem(
            headlineContent = { Text(dayName(day, TextStyle.FULL)) },
            trailingContent = {
                Text(
                    when {
                        shift == null -> stringResource(R.string.day_off)
                        shift.end > shift.start -> stringResource(R.string.shift_range, timeFormat.format(shift.start), timeFormat.format(shift.end))
                        else -> stringResource(R.string.shift_overnight, timeFormat.format(shift.start), timeFormat.format(shift.end))
                    },
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable { editing = day },
        )
    }
    editing?.let { day ->
        DayDialog(day, schedule.shifts[day], onDismiss = { editing = null }) { shift ->
            onChange(Schedule(if (shift == null) schedule.shifts - day else schedule.shifts + (day to shift)))
            editing = null
        }
    }
}

@Composable
private fun DayDialog(day: DayOfWeek, shift: Shift?, onDismiss: () -> Unit, onConfirm: (Shift?) -> Unit) {
    var working by remember { mutableStateOf(shift != null) }
    var start by remember { mutableStateOf(shift?.start ?: LocalTime.of(9, 0)) }
    var end by remember { mutableStateOf(shift?.end ?: LocalTime.of(17, 0)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dayName(day, TextStyle.FULL)) },
        text = {
            Column {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.day_working)) },
                    trailingContent = { Switch(checked = working, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.toggleable(value = working, role = Role.Switch) { working = it },
                )
                if (working) {
                    TimeRow(stringResource(R.string.shift_start), start) { start = it }
                    TimeRow(stringResource(R.string.shift_end), end) { end = it }
                }
            }
        },
        confirmButton = {
            TextButton({ onConfirm(if (working) Shift(start, end) else null) }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeRow(label: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = { Text(rememberTimeFormat().format(time)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { picking = true },
    )
    if (picking) {
        val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
        AlertDialog(
            onDismissRequest = { picking = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton({
                    onChange(LocalTime.of(state.hour, state.minute))
                    picking = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}
