package io.github.lechaosx.padla.ui

import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.Manifest.permission.WRITE_CALL_LOG
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telephony.TelephonyManager.CALL_STATE_OFFHOOK
import android.telephony.TelephonyManager.CALL_STATE_RINGING
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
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
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Detection
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.activeSims
import io.github.lechaosx.padla.config
import io.github.lechaosx.padla.journal
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val PERMISSIONS = arrayOf(READ_CONTACTS, READ_PHONE_STATE, READ_CALL_LOG, WRITE_CALL_LOG)

private data class Setup(val screening: Boolean, val permissions: Boolean, val sims: List<Sim>) {
    val complete get() = screening && permissions

    companion object {
        fun of(context: Context) = Setup(
            screening = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING),
            permissions = PERMISSIONS.all { context.checkSelfPermission(it) == PERMISSION_GRANTED },
            sims = context.activeSims(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by context.config.data.collectAsStateWithLifecycle(Config())
    val journal by context.journal.data.collectAsStateWithLifecycle(Journal())

    // Granting a role or permission pauses this activity, so resuming re-reads the setup.
    var setup by remember { mutableStateOf(Setup.of(context)) }
    LifecycleResumeEffect(Unit) {
        setup = Setup.of(context)
        onPauseOrDispose {}
    }
    val roleRequest = rememberLauncherForActivityResult(StartActivityForResult()) {}
    val permissionRequest = rememberLauncherForActivityResult(RequestMultiplePermissions()) {}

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
            if (!setup.complete) {
                item {
                    SetupCard(
                        setup = setup,
                        onScreening = {
                            roleRequest.launch(
                                context.getSystemService(RoleManager::class.java)
                                    .createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                            )
                        },
                        onPermissions = { permissionRequest.launch(PERMISSIONS) },
                    )
                }
            }
            item {
                WorkSimCard(setup.sims, config.workSubId) { subId ->
                    scope.launch { context.config.updateData { it.copy(workSubId = subId) } }
                }
            }
            item {
                RejectCard(
                    checked = config.rejecting,
                    enabled = setup.complete && config.workSubId != null,
                ) { rejecting ->
                    scope.launch { context.config.updateData { it.copy(rejecting = rejecting) } }
                }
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
private fun SetupCard(setup: Setup, onScreening: () -> Unit, onPermissions: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                stringResource(R.string.setup_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (!setup.screening) SetupStep(stringResource(R.string.setup_screening), onScreening)
            if (!setup.permissions) SetupStep(stringResource(R.string.setup_permissions), onPermissions)
        }
    }
}

@Composable
private fun SetupStep(text: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(text) },
        trailingContent = { FilledTonalButton(onClick) { Text(stringResource(R.string.setup_allow)) } },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private fun WorkSimCard(sims: List<Sim>, selected: Int?, onSelect: (Int) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp).selectableGroup()) {
            Text(
                stringResource(R.string.work_sim_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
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
private fun RejectCard(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.reject_title)) },
            supportingContent = { Text(stringResource(R.string.reject_summary)) },
            trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        )
    }
}

private val timeFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault())

@Composable
private fun ScreenedCallCard(call: ScreenedCall, sims: List<Sim>) {
    val resources = LocalResources.current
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
            overlineContent = { Text(timeFormat.format(Instant.ofEpochMilli(call.at))) },
            headlineContent = { Text(call.number.ifEmpty { stringResource(R.string.number_withheld) }) },
            supportingContent = { Text("$sim · $detection\n$states") },
            trailingContent = {
                Text(
                    stringResource(if (call.rejected) R.string.call_rejected else R.string.call_allowed),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (call.rejected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}
