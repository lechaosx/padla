package io.github.lechaosx.padla.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.WRITE_CALL_LOG
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.telephony.TelephonyManager.CALL_STATE_OFFHOOK
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Decision
import io.github.lechaosx.padla.Detection
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Schedule
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.config
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.journal
import io.github.lechaosx.padla.refresh
import io.github.lechaosx.padla.toggleOverride
import io.github.lechaosx.padla.updateConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by context.config.data.collectAsStateWithLifecycle(Config())
    val journal by context.journal.data.collectAsStateWithLifecycle(Journal())
    fun update(change: (Config) -> Config) {
        scope.launch { context.updateConfig(change) }
    }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // Schedule transitions fall on whole minutes.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = LocalDateTime.now()
        }
    }

    // Granting a role or permission pauses this activity, so resuming re-reads the setup and refreshes what depends on it.
    var setup by remember { mutableStateOf(Setup.of(context)) }
    LifecycleResumeEffect(Unit) {
        setup = Setup.of(context)
        now = LocalDateTime.now()
        scope.launch { context.refresh() }
        onPauseOrDispose {}
    }
    val roleRequest = rememberLauncherForActivityResult(StartActivityForResult()) {}
    val permissionRequest = rememberLauncherForActivityResult(RequestMultiplePermissions()) {}
    // WRITE_CALL_LOG is hard-restricted: unless the installer exempted it, Android denies it without a dialog.
    var callLogDenied by rememberSaveable { mutableStateOf(false) }
    val callLogRequest = rememberLauncherForActivityResult(RequestPermission()) { granted -> callLogDenied = !granted }
    // After repeated denials, Android denies notifications without a dialog.
    var notificationsDenied by rememberSaveable { mutableStateOf(false) }
    val notificationRequest = rememberLauncherForActivityResult(RequestPermission()) { granted -> notificationsDenied = !granted }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { LargeTopAppBar(title = { Text(stringResource(R.string.app_name)) }, scrollBehavior = scrollBehavior) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StatusCard(
                    config = config,
                    now = now,
                    canEnable = setup.complete && config.workSubId != null,
                    onEnabled = { enabled -> update { it.copy(enabled = enabled, override = null) } },
                    onToggleOverride = { seen ->
                        now = LocalDateTime.now()
                        update { it.toggleOverride(now, seen) }
                    },
                )
            }
            if (!setup.complete || !setup.notifications) {
                item {
                    SetupCard(
                        setup = setup,
                        onScreening = {
                            roleRequest.launch(
                                context.getSystemService(RoleManager::class.java)
                                    .createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                            )
                        },
                        onPermissions = { permissionRequest.launch(Setup.PERMISSIONS) },
                        callLogDenied = callLogDenied,
                        onCallLog = { callLogRequest.launch(WRITE_CALL_LOG) },
                        onAppSettings = {
                            context.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
                        },
                        onBackground = {
                            // The Play policy behind this check does not bind a sideloaded app.
                            @SuppressLint("BatteryLife")
                            val request = Intent(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
                            context.startActivity(request)
                        },
                        notificationsDenied = notificationsDenied,
                        onNotifications = { notificationRequest.launch(POST_NOTIFICATIONS) },
                        onNotificationSettings = {
                            context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
                        },
                    )
                }
            }
            item {
                WorkSimCard(setup.sims, config.workSubId) { subId -> update { it.copy(workSubId = subId) } }
            }
            item {
                HoursCard(config.hours) { hours -> update { it.copy(hours = hours) } }
            }
            item {
                ExceptionsCard(config, ::update)
            }
            item {
                Text(
                    stringResource(R.string.journal_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp, start = 4.dp),
                )
            }
            if (journal.calls.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.journal_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            items(journal.calls) { ScreenedCallCard(it, setup.sims) }
        }
    }
}

@Composable
private fun SetupCard(
    setup: Setup,
    onScreening: () -> Unit,
    onPermissions: () -> Unit,
    callLogDenied: Boolean,
    onCallLog: () -> Unit,
    onAppSettings: () -> Unit,
    onBackground: () -> Unit,
    notificationsDenied: Boolean,
    onNotifications: () -> Unit,
    onNotificationSettings: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            CardTitle(stringResource(R.string.setup_title))
            if (!setup.screening) SetupStep(stringResource(R.string.setup_screening), onScreening)
            if (!setup.permissions) SetupStep(stringResource(R.string.setup_permissions), onPermissions)
            if (!setup.callLog) {
                SetupStep(
                    stringResource(R.string.setup_call_log),
                    onCallLog,
                    supporting = if (callLogDenied) {
                        {
                            Column {
                                Text(stringResource(R.string.setup_call_log_denied))
                                TextButton(onAppSettings) { Text(stringResource(R.string.setup_app_settings)) }
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            if (!setup.background) SetupStep(stringResource(R.string.setup_background), onBackground)
            if (!setup.notifications) {
                SetupStep(
                    stringResource(R.string.setup_notifications),
                    onNotifications,
                    supporting = if (notificationsDenied) {
                        {
                            Column {
                                Text(stringResource(R.string.setup_notifications_denied))
                                TextButton(onNotificationSettings) { Text(stringResource(R.string.setup_app_settings)) }
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun SetupStep(text: String, onClick: () -> Unit, supporting: (@Composable () -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(text) },
        supportingContent = supporting,
        trailingContent = { FilledTonalButton(onClick) { Text(stringResource(R.string.setup_allow)) } },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private fun WorkSimCard(sims: List<Sim>, selected: Int?, onSelect: (Int) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp).selectableGroup()) {
            CardTitle(stringResource(R.string.work_sim_title))
            if (sims.isEmpty()) {
                Text(
                    stringResource(R.string.work_sim_none),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            sims.forEach { sim ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = sim.subId == selected, role = Role.RadioButton) { onSelect(sim.subId) }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    RadioButton(selected = sim.subId == selected, onClick = null)
                    Text(sim.label, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

@Composable
fun CardTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun StatusCard(
    config: Config,
    now: LocalDateTime,
    canEnable: Boolean,
    onEnabled: (Boolean) -> Unit,
    onToggleOverride: (seen: Duty) -> Unit,
) {
    val state = config.globalState(now)
    val (title, summary) = when (state.duty) {
        Duty.INACTIVE -> R.string.status_inactive to R.string.status_inactive_summary
        Duty.WORK -> R.string.duty_work to R.string.duty_work_summary
        Duty.BREAK -> R.string.duty_break to R.string.duty_break_summary
        Duty.OFF -> R.string.duty_off to R.string.duty_off_summary
        Duty.OVERTIME -> R.string.duty_overtime to R.string.duty_overtime_summary
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val action = when (state.duty) {
                Duty.INACTIVE -> null
                Duty.WORK -> R.string.override_break
                Duty.OFF -> R.string.override_overtime
                Duty.BREAK, Duty.OVERTIME -> R.string.override_cancel
            }
            if (action != null && state.until != null) {
                Text(stringResource(R.string.status_until, moment(state.until)), style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton({ onToggleOverride(state.duty) }, modifier = Modifier.padding(top = 12.dp)) {
                    Text(stringResource(action))
                }
            }
        }
        HorizontalDivider()
        val enabled = config.enabled || canEnable
        ListItem(
            headlineContent = { Text(stringResource(R.string.app_name)) },
            supportingContent = { Text(stringResource(R.string.master_summary)) },
            trailingContent = { Switch(checked = config.enabled, onCheckedChange = null, enabled = enabled) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            modifier = Modifier.toggleable(value = config.enabled, enabled = enabled, role = Role.Switch, onValueChange = onEnabled),
        )
    }
}

@Composable
private fun HoursCard(hours: Schedule, onChange: (Schedule) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            CardTitle(stringResource(R.string.hours_title))
            ScheduleRows(hours, onChange)
        }
    }
}

@Composable
private fun ScreenedCallCard(call: ScreenedCall, sims: List<Sim>) {
    val resources = LocalResources.current
    val timeFormat = rememberTimeFormat("yMd")
    fun simName(subId: Int) = sims.find { it.subId == subId }?.label ?: "#$subId"

    val sim = call.subId?.let(::simName) ?: stringResource(R.string.sim_unknown)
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
    Card(Modifier.fillMaxWidth()) {
        ListItem(
            overlineContent = { Text(timeFormat.format(Instant.ofEpochMilli(call.at).atZone(ZoneId.systemDefault()))) },
            headlineContent = { Text(call.name ?: call.number.ifEmpty { stringResource(R.string.number_withheld) }) },
            supportingContent = {
                Column {
                    if (call.name != null) Text(call.number)
                    Text(
                        stringResource(decisionLabel(call.decision)),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (call.decision.reject) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "$sim · $detection\n$states",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}

private fun decisionLabel(decision: Decision) = when (decision) {
    Decision.PADLA_OFF -> R.string.decision_padla_off
    Decision.SIM_UNKNOWN -> R.string.decision_sim_unknown
    Decision.NOT_WORK_SIM -> R.string.decision_not_work_sim
    Decision.WORK -> R.string.decision_work
    Decision.BREAK -> R.string.decision_break
    Decision.OFF_DUTY -> R.string.decision_off_duty
    Decision.OVERTIME -> R.string.decision_overtime
    Decision.NUMBER_ALWAYS_ALLOWED -> R.string.decision_number_always_allowed
    Decision.NUMBER_OWN_HOURS -> R.string.decision_number_own_hours
    Decision.NUMBER_OUTSIDE_OWN_HOURS -> R.string.decision_number_outside_own_hours
    Decision.CONTACT_ALWAYS_ALLOWED -> R.string.decision_contact_always_allowed
    Decision.CONTACT_OWN_HOURS -> R.string.decision_contact_own_hours
    Decision.CONTACT_OUTSIDE_OWN_HOURS -> R.string.decision_contact_outside_own_hours
    Decision.UNKNOWN_ALWAYS_ALLOWED -> R.string.decision_unknown_always_allowed
    Decision.UNKNOWN_OWN_HOURS -> R.string.decision_unknown_own_hours
    Decision.UNKNOWN_OUTSIDE_OWN_HOURS -> R.string.decision_unknown_outside_own_hours
}
