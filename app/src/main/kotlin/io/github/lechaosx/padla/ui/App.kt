package io.github.lechaosx.padla.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.role.RoleManager
import android.content.Intent
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.lechaosx.padla.Availability
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.NumberRule
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.config
import io.github.lechaosx.padla.journal
import io.github.lechaosx.padla.refresh
import io.github.lechaosx.padla.toggle
import io.github.lechaosx.padla.updateConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
data object Home : NavKey

/** The working hours, or the own hours of [rule]. */
@Serializable
data class Hours(val rule: Rule? = null) : NavKey

@Serializable
data object Exceptions : NavKey

@Serializable
data class RuleDetail(val rule: Rule) : NavKey

@Serializable
data object Calls : NavKey

/** A group of callers or the number rule at [Number.index] of [Config.numbers]. */
@Serializable
sealed interface Rule {
    @Serializable
    data object Contacts : Rule

    @Serializable
    data object Unknown : Rule

    @Serializable
    data class Number(val index: Int) : Rule
}

fun Config.availability(rule: Rule): Availability? = when (rule) {
    Rule.Contacts -> contacts
    Rule.Unknown -> unknownNumbers
    is Rule.Number -> numbers.getOrNull(rule.index)?.availability
}

fun Config.withAvailability(rule: Rule, availability: Availability): Config = when (rule) {
    Rule.Contacts -> copy(contacts = availability)
    Rule.Unknown -> copy(unknownNumbers = availability)
    is Rule.Number -> copy(numbers = numbers.mapIndexed { i, it -> if (i == rule.index) it.copy(availability = availability) else it })
}

@Composable
fun PadlaApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by context.config.data.collectAsStateWithLifecycle(null)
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
    // After repeated denials, Android denies notifications without a dialog.
    var notificationsDenied by rememberSaveable { mutableStateOf(false) }
    val notificationRequest = rememberLauncherForActivityResult(RequestPermission()) { granted -> notificationsDenied = !granted }

    val backStack = rememberNavBackStack(Home)
    fun addNumber(rule: NumberRule) {
        scope.launch {
            var index = 0
            context.updateConfig {
                index = it.numbers.size
                it.copy(numbers = it.numbers + rule)
            }
            backStack.add(RuleDetail(Rule.Number(index)))
        }
    }
    val pickContact = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        context.contentResolver.query(uri, arrayOf(Phone.NUMBER, Phone.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) addNumber(NumberRule(it.getString(0), it.getString(1), Availability(Mode.ALWAYS_ALLOWED)))
        }
    }

    // The configuration loads within moments; showing a default one first would flash a wrong state.
    val loaded = config ?: return
    NavDisplay(
        backStack = backStack,
        entryProvider = entryProvider {
            entry<Home> {
                HomeScreen(
                    config = loaded,
                    calls = journal.calls,
                    setup = setup,
                    now = now,
                    notificationsDenied = notificationsDenied,
                    update = ::update,
                    onToggle = { seen ->
                        now = LocalDateTime.now()
                        update { it.toggle(now, seen) }
                    },
                    onScreening = {
                        roleRequest.launch(context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    },
                    onPermissions = { permissionRequest.launch(Setup.PERMISSIONS) },
                    onNotifications = { notificationRequest.launch(POST_NOTIFICATIONS) },
                    onNotificationSettings = {
                        context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
                    },
                    navigate = backStack::add,
                )
            }
            entry<Hours> { key ->
                val rule = key.rule
                val schedule = (if (rule == null) loaded.hours else loaded.availability(rule)?.hours) ?: return@entry
                HoursScreen(
                    title = if (rule == null) stringResource(R.string.hours_title) else ruleName(loaded, rule),
                    subtitle = if (rule == null) null else stringResource(R.string.mode_own_hours),
                    schedule = schedule,
                    onChange = { change ->
                        update { config ->
                            when (rule) {
                                null -> config.copy(hours = change(config.hours))
                                else -> config.availability(rule)?.let { config.withAvailability(rule, it.copy(hours = change(it.hours))) } ?: config
                            }
                        }
                    },
                    onBack = { backStack.remove(key) },
                )
            }
            entry<Exceptions> { key ->
                ExceptionsScreen(
                    config = loaded,
                    onRule = { backStack.add(RuleDetail(it)) },
                    onPickContact = { pickContact.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) },
                    onAddNumber = { addNumber(NumberRule(it, availability = Availability(Mode.ALWAYS_ALLOWED))) },
                    onBack = { backStack.remove(key) },
                )
            }
            entry<RuleDetail> { key ->
                RuleScreen(
                    config = loaded,
                    rule = key.rule,
                    update = ::update,
                    onHours = { backStack.add(Hours(key.rule)) },
                    onBack = { backStack.remove(key) },
                )
            }
            entry<Calls> { key ->
                CallsScreen(journal.calls, setup.sims, onBack = { backStack.remove(key) })
            }
        },
    )
}
