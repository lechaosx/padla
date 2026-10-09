package io.github.lechaosx.padla.ui

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CONTACTS
import android.app.role.RoleManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.provider.ContactsContract.Contacts
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.telephony.PhoneNumberUtils
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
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
import io.github.lechaosx.padla.EXTRA_RULES
import io.github.lechaosx.padla.EXTRA_SIMS
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Readiness
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.config
import io.github.lechaosx.padla.caller
import io.github.lechaosx.padla.contact
import io.github.lechaosx.padla.contactLabels
import io.github.lechaosx.padla.contactsWith
import io.github.lechaosx.padla.journal
import io.github.lechaosx.padla.labels
import io.github.lechaosx.padla.numbers
import io.github.lechaosx.padla.observed
import io.github.lechaosx.padla.seenUnscreened
import io.github.lechaosx.padla.stored
import io.github.lechaosx.padla.toggle
import io.github.lechaosx.padla.unreachable
import io.github.lechaosx.padla.updateConfig
import io.github.lechaosx.padla.withCalls
import io.github.lechaosx.padla.withoutCalls
import io.github.lechaosx.padla.withSeen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

@Serializable
data object Home : NavKey

/** The working hours, or the own hours of the rule being edited, titled [rule]. */
@Serializable
data class Hours(val rule: String? = null) : NavKey

@Serializable
data object Rules : NavKey

/** The rule being edited. */
@Serializable
data object RuleEditor : NavKey

/** The hour rule being edited. */
@Serializable
data object HourRuleEditor : NavKey

@Serializable
data class SimDetail(val subId: Int) : NavKey

@Serializable
data object Calls : NavKey

@Serializable
data object Sims : NavKey

/**
 * Opens the screen [key]: back to it with the screens above it gone while it is on the back stack, else on top. While a
 * rule's editor lies above it, the back stack stays, as only closing the editor, which asks first, may discard its draft.
 */
internal fun MutableList<NavKey>.open(key: NavKey) {
    val at = lastIndexOf(key)
    when {
        at < 0 -> add(key)
        drop(at + 1).none { it == RuleEditor || it == HourRuleEditor } -> while (lastIndex > at) removeAt(lastIndex)
    }
}

/** Leaves the screen [key] while it is on top, so that a second tap during its exit leaves no other screen. */
internal fun MutableList<NavKey>.back(key: NavKey) {
    if (lastOrNull() == key) removeAt(lastIndex)
}

/** Where the user chooses the roles of the SIM cards with [subIds]: the card itself, or all SIM cards when several need one. */
fun chooseRoles(subIds: List<Int>): NavKey = subIds.singleOrNull()?.let(::SimDetail) ?: Sims

/** The screen an intent that opens Padla leads to, or null for the main screen. */
fun Intent.destination(): NavKey? = getIntArrayExtra(EXTRA_SIMS)?.let { chooseRoles(it.toList()) } ?: Rules.takeIf { getBooleanExtra(EXTRA_RULES, false) }

internal val DraftSaver = Saver<RuleDraft?, String>({ it?.let(Json::encodeToString) }, { Json.decodeFromString(it) })
private val HourDraftSaver = Saver<HourDraft?, String>({ it?.let(Json::encodeToString) }, { Json.decodeFromString(it) })

/**
 * Padla's screens, with [opened] added on top of them until [onOpened] says it is, and the calls Padla could not screen
 * until [seenUnscreened] noted as seen until [onSeen] says they are.
 */
@Composable
fun PadlaApp(opened: NavKey? = null, seenUnscreened: Long? = null, onOpened: () -> Unit = {}, onSeen: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by context.config.data.collectAsStateWithLifecycle(null)
    val journal by context.journal.data.collectAsStateWithLifecycle(Journal())
    val observed by context.observed.data.collectAsStateWithLifecycle(null)
    fun update(change: (Config) -> Config) {
        scope.launch { context.updateConfig(change) }
    }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // The rules change what work calls do on whole minutes.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = LocalDateTime.now()
        }
    }

    // Granting a role or permission pauses this activity, so resuming re-reads the setup and refreshes what depends on it.
    var setup by remember { mutableStateOf(Setup.of(context)) }
    var contactLabels by remember { mutableStateOf(context.contactLabels()) }
    fun notifying() = context.checkSelfPermission(POST_NOTIFICATIONS) == PERMISSION_GRANTED
    var notifications by remember { mutableStateOf(notifying()) }
    // Contacts change while Padla is in the background, so who calls from a number is looked up again after each resume.
    var contactsRead by remember { mutableIntStateOf(0) }
    fun reread() {
        setup = Setup.of(context)
        contactLabels = context.contactLabels()
        notifications = notifying()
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
    // What Android showed before the pending request: the permissions it had a rationale for, and when it was asked. They
    // outlive a recreated activity, as the request's result does.
    val activity = LocalActivity.current
    fun rationale(permission: String) = activity?.shouldShowRequestPermissionRationale(permission) == true
    var rationaleBefore by rememberSaveable { mutableStateOf("") }
    var askedAt by rememberSaveable { mutableLongStateOf(0L) }
    fun asking(permissions: List<String>) {
        rationaleBefore = permissions.filter(::rationale).joinToString(",")
        askedAt = SystemClock.elapsedRealtime()
    }
    // A person takes longer than this to answer a dialog, so an answer this quick came without one.
    fun atOnce() = SystemClock.elapsedRealtime() - askedAt < 500
    fun deniedForGood(permission: String, granted: Boolean) =
        deniedForGood(!granted, permission in rationaleBefore.split(","), rationale(permission), atOnce())
    var screeningDenied by rememberSaveable { mutableStateOf(false) }
    val roleRequest = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val held = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        screeningDenied = deniedForGood(result.resultCode == Activity.RESULT_CANCELED && !held, before = false, after = false, atOnce = atOnce())
    }
    var accessDenied by rememberSaveable { mutableStateOf(false) }
    val accessRequest = rememberLauncherForActivityResult(RequestMultiplePermissions()) { results ->
        accessDenied = results.any { (permission, granted) -> deniedForGood(permission, granted) }
    }
    val notificationRequest = rememberLauncherForActivityResult(RequestPermission()) {}
    fun appSettings() = context.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))

    // Contact lookups would block the main thread, so the rules are checked on the IO dispatcher. Contacts that cannot be
    // read tell nothing, as without access to them.
    val byNumber = remember(contactsRead) { ConcurrentHashMap<String, Pair<Set<Long>, Set<String>>>() }
    val country = remember { context.getSystemService(TelephonyManager::class.java).networkCountryIso }
    val sameNumber = { a: String, b: String -> PhoneNumberUtils.areSamePhoneNumber(a, b, country) }
    val checkOf: suspend (List<CallerRule>) -> RulesCheck? = { rules ->
        if (context.checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) null else withContext(Dispatchers.IO) {
            try {
                val found = rules.mapNotNull { (it.callers as? Callers.Contact)?.key }.distinct().mapNotNull { key -> context.contact(key)?.let { key to it } }.toMap()
                val contacts = found.mapValues { (key, contact) -> RuleContact(key, contact.name, context.numbers(contact.id)) }
                val ruleIds = found.mapValues { it.value.id }
                val shadows = unreachable(
                    rules,
                    { number ->
                        val (ids, labels) = byNumber.getOrPut(number) { context.contactsWith(number).map { it.id }.toSet().let { it to context.labels(it) } }
                        caller(ids, labels, ruleIds)
                    },
                    { key -> contacts[key]?.numbers.orEmpty().map { it.number } },
                    sameNumber,
                )
                RulesCheck(contacts, shadows)
            } catch (_: IllegalStateException) {
                null
            }
        }
    }

    val contactOf: suspend (Callers) -> RuleContact? = { callers ->
        withContext(Dispatchers.IO) {
            try {
                when (callers) {
                    is Callers.Contact -> context.contact(callers.key)?.let { RuleContact(callers.key, it.name, context.numbers(it.id)) }
                    // The provider's lookup is looser than screening, so only a contact with the number by screening's measure counts.
                    is Callers.Number -> context.contactsWith(callers.number).firstNotNullOfOrNull { contact ->
                        context.numbers(contact.id).takeIf { numbers -> numbers.any { sameNumber(it.number, callers.number) } }
                            ?.let { RuleContact(contact.key, contact.name, it) }
                    }
                    else -> null
                }
            } catch (_: IllegalStateException) {
                null
            }
        }
    }

    val backStack = rememberNavBackStack(Home)
    LaunchedEffect(opened) {
        if (opened == null) return@LaunchedEffect
        backStack.open(opened)
        onOpened()
    }
    LaunchedEffect(seenUnscreened) {
        if (seenUnscreened == null) return@LaunchedEffect
        context.seenUnscreened(seenUnscreened)
        onSeen()
    }
    // The rule editor and the own-hours editor it opens share the draft. A closed editor leaves it behind, so that the
    // screen still has it while it animates away.
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<RuleDraft?>(null) }
    fun edit(rule: RuleDraft) {
        // A second tap before the dialog opens would stack another one over it.
        if (backStack.lastOrNull() == RuleEditor) return
        draft = rule
        backStack.add(RuleEditor)
    }
    fun addRule(rule: CallerRule) = edit(RuleDraft(rule, rule))
    // The hour rule editor keeps its draft beside the back stack like the caller rule editor.
    var hourDraft by rememberSaveable(stateSaver = HourDraftSaver) { mutableStateOf<HourDraft?>(null) }
    // A new hour rule that the Working hours screen scrolls to and lights up once it is stored.
    var revealHourRule by rememberSaveable { mutableStateOf<Long?>(null) }
    val pickContact = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        context.contentResolver.query(uri, arrayOf(Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) addRule(CallerRule(Callers.Contact(it.getString(0), it.getString(1).orEmpty()), CallerKind.PERSONAL))
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    /** Says [message] about a deletion and offers to [undo] it, which only the latest deletion can. */
    suspend fun offerUndo(message: Int, undo: suspend () -> Unit) {
        snackbar.currentSnackbarData?.dismiss()
        val result = snackbar.showSnackbar(resources.getString(message), resources.getString(R.string.undo), duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) undo()
    }
    fun deleteRule(id: Long) {
        scope.launch {
            var deleted: DeletedRule? = null
            context.updateConfig {
                val (without, rule) = it.withoutRule(id)
                deleted = rule
                without
            }
            val rule = deleted ?: return@launch
            offerUndo(R.string.rule_deleted) { context.updateConfig { it.withRestoredRule(rule) } }
        }
    }
    fun deleteHourRule(id: Long) {
        scope.launch {
            var deleted: DeletedHourRule? = null
            context.updateConfig {
                val (without, rule) = it.withoutHourRule(id)
                deleted = rule
                without
            }
            val rule = deleted ?: return@launch
            offerUndo(R.string.rule_deleted) { context.updateConfig { it.withRestoredHourRule(rule) } }
        }
    }
    /** Stores [draft] with its callers as a rule stores them, which reads the contacts. */
    fun saveDraft(draft: RuleDraft) {
        scope.launch {
            val callers = withContext(Dispatchers.IO) { context.stored(draft.rule.callers) }
            context.updateConfig { it.withDraft(draft.copy(rule = draft.rule.copy(callers = callers))).first }
        }
    }
    /** Stores [draft], and a new rule is shown where it went. */
    fun saveHourDraft(draft: HourDraft) {
        scope.launch {
            var id: Long? = null
            context.updateConfig {
                val (saved, index) = it.withHourDraft(draft)
                id = saved.hours[index].id
                saved
            }
            if (draft.new) revealHourRule = id
        }
    }
    fun deleteCalls(calls: List<ScreenedCall>, message: Int) {
        scope.launch {
            var removed = emptyList<ScreenedCall>()
            context.journal.updateData {
                val (without, deleted) = it.withoutCalls(calls)
                removed = deleted
                without
            }
            offerUndo(message) { context.journal.updateData { it.withCalls(removed) } }
        }
    }

    // The configuration loads within moments; showing a default one first would flash a wrong state.
    val loaded = config ?: return
    val setUp = observed?.setUp ?: return
    // Padla asks to notify when it starts screening in front of the user, as then the status shows what it does. Android
    // shows the dialog only until the user denies it twice, so asking at each start never turns into nagging.
    val screening = loaded.enabled && setup.readiness(loaded.sims) == Readiness.READY
    var screened by remember { mutableStateOf(screening) }
    LaunchedEffect(screening) {
        if (screening && !screened && context.checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED) {
            notificationRequest.launch(POST_NOTIFICATIONS)
            context.observed.updateData { it.copy(askedToNotify = true) }
        }
        screened = screening
    }
    /** Opens [draft] in the hour rule editor. */
    fun editHours(draft: HourDraft) {
        // A second tap before the editor opens would stack another one over it.
        if (backStack.lastOrNull() == HourRuleEditor) return
        now = LocalDateTime.now()
        hourDraft = draft
        backStack.add(HourRuleEditor)
    }
    fun editHourRule(id: Long) {
        loaded.hours.find { it.id == id }?.let { editHours(loaded.hourDraft(it, LocalDateTime.now())) }
    }
    NavDisplay(
        backStack = backStack,
        entryProvider = entryProvider {
            entry<Home> {
                HomeScreen(
                    config = loaded,
                    journal = journal,
                    setup = setup,
                    setUp = setUp,
                    now = now,
                    deniedForGood = when (setup.readiness(loaded.sims)) {
                        Readiness.SCREENING -> screeningDenied
                        Readiness.ACCESS -> accessDenied
                        else -> false
                    },
                    update = ::update,
                    onToggle = { seen ->
                        now = LocalDateTime.now()
                        update { it.toggle(now, seen) }
                    },
                    onScreening = {
                        asking(emptyList())
                        roleRequest.launch(context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    },
                    onAccess = {
                        asking(Setup.ACCESS_PERMISSIONS.toList())
                        accessRequest.launch(Setup.ACCESS_PERMISSIONS)
                    },
                    // The call-screening role is chosen among the default apps.
                    onSettings = {
                        if (setup.readiness(loaded.sims) == Readiness.SCREENING) context.startActivity(Intent(ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) else appSettings()
                    },
                    notificationsOff = !notifications && observed?.askedToNotify == true,
                    onNotificationSettings = {
                        context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
                    },
                    snackbar = snackbar,
                    navigate = { backStack.add(it) },
                    contactsRead = contactsRead,
                    checkOf = checkOf,
                    contactOf = contactOf,
                )
            }
            entry<HourRuleEditor> { key ->
                val edited = hourDraft ?: return@entry
                HourRuleScreen(
                    loaded,
                    edited,
                    now,
                    onChange = { hourDraft = it },
                    onSave = {
                        saveHourDraft(edited)
                        backStack.back(key)
                    },
                    onDelete = {
                        if (!edited.new) deleteHourRule(edited.initial.id)
                        backStack.back(key)
                    },
                    onClose = { backStack.back(key) },
                )
            }
            entry<Hours> { key ->
                if (key.rule != null) {
                    val rule = draft?.rule ?: return@entry
                    OwnHoursScreen(
                        title = key.rule,
                        hours = rule.hours,
                        onChange = { change -> draft = draft?.let { it.copy(rule = it.rule.copy(hours = change(it.rule.hours))) } },
                        onBack = { backStack.back(key) },
                    )
                } else {
                    WorkingHoursScreen(
                        config = loaded,
                        now = now,
                        update = ::update,
                        snackbar = snackbar,
                        onRule = ::editHourRule,
                        onNew = ::editHours,
                        onDelete = ::deleteHourRule,
                        onBack = { backStack.back(key) },
                        reveal = revealHourRule,
                        onRevealed = { revealHourRule = null },
                    )
                }
            }
            entry<Rules> { key ->
                RulesScreen(
                    config = loaded,
                    now = now,
                    contactLabels = contactLabels,
                    contactsRead = contactsRead,
                    checkOf = checkOf,
                    update = { change ->
                        // Undo restores into the list as the deletion left it, so any other change to the rules ends the offer.
                        snackbar.currentSnackbarData?.dismiss()
                        update(change)
                    },
                    contactOf = contactOf,
                    snackbar = snackbar,
                    onRule = { id -> loaded.rules.find { it.id == id }?.let { edit(RuleDraft(it, it)) } },
                    onAdd = ::addRule,
                    onDelete = ::deleteRule,
                    onPickContact = { pickContact.launch(Intent(Intent.ACTION_PICK, Contacts.CONTENT_URI)) },
                    onBack = { backStack.back(key) },
                )
            }
            entry<RuleEditor> { key ->
                val edited = draft ?: return@entry
                RuleScreen(
                    loaded,
                    edited,
                    now,
                    contactsRead,
                    checkOf,
                    contactOf,
                    onChange = { rule -> draft = edited.copy(rule = rule) },
                    onHours = { backStack.add(Hours(it)) },
                    onSave = {
                        saveDraft(edited)
                        backStack.back(key)
                    },
                    onDelete = {
                        if (!edited.new) deleteRule(edited.initial.id)
                        backStack.back(key)
                    },
                    onClose = { backStack.back(key) },
                )
            }
            entry<Sims> { key ->
                SimsScreen(loaded, setup.sims, onSim = { backStack.add(SimDetail(it)) }, onBack = { backStack.back(key) })
            }
            entry<SimDetail> { key ->
                SimScreen(loaded, setup.sims, key.subId, ::update, onBack = { backStack.back(key) })
            }
            entry<Calls> { key ->
                CallsScreen(
                    journal = journal,
                    now = now,
                    simDetail = simDescriber(setup.sims, loaded.sims),
                    snackbar = snackbar,
                    onDelete = { deleteCalls(listOf(it), R.string.call_deleted) },
                    onClear = { deleteCalls(journal.calls, R.string.calls_cleared) },
                    onBack = { backStack.back(key) },
                )
            }
        },
    )
}

/**
 * Whether Android no longer asks for a permission or role that it [denied]: it denied it again after showing a rationale
 * [before] and has none to show [after], or it answered [atOnce], without a dialog. A first dialog that is dismissed
 * counts as neither.
 */
internal fun deniedForGood(denied: Boolean, before: Boolean, after: Boolean, atOnce: Boolean) = denied && !after && (before || atOnce)
