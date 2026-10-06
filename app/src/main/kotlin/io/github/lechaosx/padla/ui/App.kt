package io.github.lechaosx.padla.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CONTACTS
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Groups
import android.net.Uri
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.telephony.PhoneNumberUtils
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.config
import io.github.lechaosx.padla.caller
import io.github.lechaosx.padla.contact
import io.github.lechaosx.padla.contactsWith
import io.github.lechaosx.padla.journal
import io.github.lechaosx.padla.labels
import io.github.lechaosx.padla.numbers
import io.github.lechaosx.padla.toggle
import io.github.lechaosx.padla.unreachable
import io.github.lechaosx.padla.updateConfig
import io.github.lechaosx.padla.withSeen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

@Serializable
data object Home : NavKey

/** The working hours, or the own hours of the rule at [rule] in [Config.rules]. */
@Serializable
data class Hours(val rule: Int? = null) : NavKey

@Serializable
data object Rules : NavKey

/** The rule at [index] in [Config.rules]. */
@Serializable
data class RuleDetail(val index: Int) : NavKey

@Serializable
data class SimDetail(val subId: Int) : NavKey

@Serializable
data object Calls : NavKey

/** The titles of the contact labels (groups) on the phone, or null without access to contacts. */
private fun Context.contactLabels(): List<String>? {
    if (checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) return null
    return contentResolver.query(Groups.CONTENT_URI, arrayOf(Groups.TITLE), "${Groups.DELETED} = 0 AND ${Groups.AUTO_ADD} = 0", null, null)
        ?.use { buildList { while (it.moveToNext()) it.getString(0)?.let(::add) } }.orEmpty()
        .distinct()
        .sorted()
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
    var contactLabels by remember { mutableStateOf(context.contactLabels()) }
    // Contacts change while Padla is in the background, so who calls from a number is looked up again after each resume.
    var contactsRead by remember { mutableIntStateOf(0) }
    fun reread() {
        setup = Setup.of(context)
        contactLabels = context.contactLabels()
        contactsRead++
        val sims = setup.sims
        scope.launch { context.updateConfig { it.withSeen(sims) } }
    }
    LifecycleResumeEffect(Unit) {
        now = LocalDateTime.now()
        reread()
        onPauseOrDispose {}
    }
    DisposableEffect(Unit) {
        val subscriptions = context.getSystemService(SubscriptionManager::class.java)
        val listener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() = reread()
        }
        subscriptions.addOnSubscriptionsChangedListener(context.mainExecutor, listener)
        onDispose { subscriptions.removeOnSubscriptionsChangedListener(listener) }
    }
    val roleRequest = rememberLauncherForActivityResult(StartActivityForResult()) {}
    // After repeated denials, Android denies permissions without a dialog.
    var permissionsDenied by rememberSaveable { mutableStateOf(false) }
    val permissionRequest = rememberLauncherForActivityResult(RequestMultiplePermissions()) { results -> permissionsDenied = !results.values.all { it } }
    // After repeated denials, Android denies notifications without a dialog.
    var notificationsDenied by rememberSaveable { mutableStateOf(false) }
    val notificationRequest = rememberLauncherForActivityResult(RequestPermission()) { granted -> notificationsDenied = !granted }

    // Contact lookups would block the main thread, so the rules are checked on the IO dispatcher.
    val byNumber = remember(contactsRead) { ConcurrentHashMap<String, Pair<Set<Long>, Set<String>>>() }
    val country = remember { context.getSystemService(TelephonyManager::class.java).networkCountryIso }
    val checkOf: suspend (List<CallerRule>) -> RulesCheck? = { rules ->
        if (context.checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) null else withContext(Dispatchers.IO) {
            val found = rules.mapNotNull { (it.callers as? Callers.Contact)?.key }.distinct().mapNotNull { key -> context.contact(key)?.let { key to it } }.toMap()
            val contacts = found.mapValues { (_, contact) -> RuleContact(contact.name, context.numbers(contact.id)) }
            val ruleIds = found.mapValues { it.value.id }
            val shadows = unreachable(
                rules,
                { number ->
                    val (ids, labels) = byNumber.getOrPut(number) { context.contactsWith(number).map { it.id }.toSet().let { it to context.labels(it) } }
                    caller(ids, labels, ruleIds)
                },
                { key -> contacts[key]?.numbers.orEmpty() },
                { a, b -> PhoneNumberUtils.areSamePhoneNumber(a, b, country) },
            )
            RulesCheck(contacts, shadows)
        }
    }

    val backStack = rememberNavBackStack(Home)
    fun addRule(rule: CallerRule) {
        scope.launch {
            var index = 0
            context.updateConfig {
                val (added, at) = it.withNewRule(rule)
                index = at
                added
            }
            backStack.add(RuleDetail(index))
        }
    }
    val pickContact = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        context.contentResolver.query(uri, arrayOf(Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) addRule(CallerRule(Callers.Contact(it.getString(0), it.getString(1).orEmpty()), CallerKind.PERSONAL))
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
                    permissionsDenied = permissionsDenied,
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
                    onAppSettings = {
                        context.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    },
                    navigate = backStack::add,
                )
            }
            entry<Hours> { key ->
                val index = key.rule
                val rule = index?.let { loaded.rules.getOrNull(it) }
                val schedule = if (index == null) loaded.hours else rule?.hours ?: return@entry
                HoursScreen(
                    title = if (rule == null) stringResource(R.string.hours_title) else ruleName(rule.callers),
                    subtitle = if (rule == null) null else stringResource(R.string.own_hours),
                    schedule = schedule,
                    onChange = { change ->
                        update { config ->
                            if (index == null) config.copy(hours = change(config.hours)) else config.withRule(index) { it.copy(hours = change(it.hours)) }
                        }
                    },
                    onBack = { backStack.remove(key) },
                )
            }
            entry<Rules> { key ->
                RulesScreen(
                    config = loaded,
                    contactLabels = contactLabels,
                    contactsRead = contactsRead,
                    checkOf = checkOf,
                    update = ::update,
                    onRule = { backStack.add(RuleDetail(it)) },
                    onAdd = ::addRule,
                    onPickContact = { pickContact.launch(Intent(Intent.ACTION_PICK, Contacts.CONTENT_URI)) },
                    onBack = { backStack.remove(key) },
                )
            }
            entry<RuleDetail> { key ->
                RuleScreen(loaded, key.index, contactsRead, checkOf, ::update, onHours = { backStack.add(Hours(it)) }, onBack = { backStack.remove(key) })
            }
            entry<SimDetail> { key ->
                SimScreen(loaded, setup.sims, key.subId, ::update, onBack = { backStack.remove(key) })
            }
            entry<Calls> { key ->
                CallsScreen(journal.calls, simNamer(setup.sims, loaded.sims), showSim = knowsSeveralSims(setup.sims, loaded.sims), onBack = { backStack.remove(key) })
            }
        },
    )
}
