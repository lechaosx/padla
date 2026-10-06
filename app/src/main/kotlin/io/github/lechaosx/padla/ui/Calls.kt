package io.github.lechaosx.padla.ui

import android.telephony.TelephonyManager.CALL_STATE_OFFHOOK
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import android.text.format.DateFormat
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Decision
import io.github.lechaosx.padla.Detection
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.ScreenedCall
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun ScreenedCall.time(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault())

@Composable
fun CallsScreen(calls: List<ScreenedCall>, simName: (Int) -> String, showSim: Boolean, onBack: () -> Unit) {
    val locale = LocalLocale.current.platformLocale
    val dateFormat = remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMEEEEd"), locale) }
    ScreenScaffold(stringResource(R.string.journal_title), onBack) {
        calls.groupBy { it.time().toLocalDate() }.forEach { (date, day) ->
            item(key = date.toString()) {
                Text(
                    dateFormat.format(date).replaceFirstChar { it.titlecase(locale) },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).semantics { heading() },
                )
            }
            items(day, key = { it.at }) { CallRow(it, simName, showSim, withDay = false) }
        }
    }
}

/** A screened call with its outcome, and with [showSim] its SIM; tapping it shows how Padla identified the SIM. */
@Composable
fun CallRow(call: ScreenedCall, simName: (Int) -> String, showSim: Boolean, withDay: Boolean) {
    var expanded by rememberSaveable(call.at) { mutableStateOf(false) }
    val colors = LocalPadlaColors.current
    val look = if (call.decision.reject) colors.off else colors.work
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.call_details)) { expanded = !expanded }
            .animateContentSize()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).background(look.container, CircleShape)) {
            Icon(
                painterResource(if (call.decision.reject) R.drawable.ic_rejecting else R.drawable.ic_ringing),
                null,
                tint = look.content,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    call.name ?: call.number.ifEmpty { stringResource(R.string.number_withheld) },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (withDay) moment(call.time()) else rememberTimeFormat().format(call.time()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                reason(call),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showSim && call.subId != null) {
                Text(simName(call.subId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (expanded) Diagnostics(call, simName)
        }
    }
}

@Composable
private fun Diagnostics(call: ScreenedCall, simName: (Int) -> String) {
    val resources = LocalResources.current
    val sim = call.subId?.let(simName) ?: stringResource(R.string.sim_unknown)
    val detection = stringResource(
        when (call.detection) {
            Detection.ACCOUNT_HANDLE -> R.string.detection_account_handle
            Detection.CALL_STATE -> R.string.detection_call_state
            Detection.UNKNOWN -> R.string.detection_unknown
        },
    )
    val states = call.callStates.entries.joinToString { (subId, state) ->
        val name = when (state) {
            CALL_STATE_RINGING -> R.string.state_ringing
            CALL_STATE_OFFHOOK -> R.string.state_offhook
            else -> R.string.state_idle
        }
        "${simName(subId)}: ${resources.getString(name)}"
    }
    Text(
        listOfNotNull(call.number.takeIf { call.name != null }, "$sim · $detection", states.ifEmpty { null }).joinToString("\n"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

/** The decisions of the working hours and the state, which apply to work callers. */
private val BY_STATE = setOf(Decision.WORK, Decision.BREAK, Decision.OFF_DUTY, Decision.OVERTIME)

/** The outcome, why, and the rule that decided, or for everyone else the SIM role that did. */
@Composable
private fun reason(call: ScreenedCall): String {
    val reason = stringResource(
        when (call.decision) {
            Decision.PADLA_OFF -> R.string.decision_padla_off
            Decision.SIM_UNKNOWN -> R.string.decision_sim_unknown
            Decision.NEW_SIM -> R.string.decision_new_sim
            Decision.PERSONAL_SIM -> R.string.decision_personal_sim
            Decision.WORK -> R.string.decision_work
            Decision.BREAK -> R.string.decision_break
            Decision.OFF_DUTY -> R.string.decision_off_duty
            Decision.OVERTIME -> R.string.decision_overtime
            Decision.OWN_HOURS -> R.string.decision_own_hours
            Decision.OUTSIDE_OWN_HOURS -> R.string.decision_outside_own_hours
            Decision.PERSONAL -> R.string.decision_personal
            Decision.BLOCKED -> R.string.decision_blocked
        },
    )
    val rule = when (val callers = call.rule) {
        null -> null
        is Callers.Number, is Callers.Contact -> stringResource(R.string.by_number)
        is Callers.Label -> stringResource(R.string.by_label, callers.title)
        Callers.Contacts -> stringResource(R.string.by_contacts)
        Callers.Unknown -> stringResource(R.string.by_unknown)
    }
    val by = when {
        rule != null && call.decision in BY_STATE -> stringResource(R.string.by_work, rule)
        rule != null -> rule
        call.decision in BY_STATE -> stringResource(R.string.by_work_sim)
        call.decision == Decision.PERSONAL -> stringResource(R.string.by_mixed_sim)
        else -> null
    }
    return if (by == null) reason else stringResource(R.string.decision_by, reason, by)
}
