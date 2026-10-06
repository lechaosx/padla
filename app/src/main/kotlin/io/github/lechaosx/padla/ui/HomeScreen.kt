package io.github.lechaosx.padla.ui

import android.animation.ValueAnimator
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.GlobalState
import io.github.lechaosx.padla.MINUTES_PER_DAY
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Readiness
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.SimCards
import io.github.lechaosx.padla.dutyName
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.ringing
import io.github.lechaosx.padla.simCards
import io.github.lechaosx.padla.simName
import io.github.lechaosx.padla.slotName
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

private const val RECENT_CALLS = 3

@Composable
fun HomeScreen(
    config: Config,
    calls: List<ScreenedCall>,
    setup: Setup,
    now: LocalDateTime,
    notificationsDenied: Boolean,
    update: ((Config) -> Config) -> Unit,
    onToggle: (seen: Duty) -> Unit,
    onScreening: () -> Unit,
    onPermissions: () -> Unit,
    onNotifications: () -> Unit,
    onNotificationSettings: () -> Unit,
    navigate: (NavKey) -> Unit,
) {
    val readiness = setup.readiness(config.sims)
    val cards = simCards(config.sims, setup.sims)
    // Without a SIM to screen, Padla shows that it is inactive rather than a state that rejects nothing.
    val state = if (readiness == Readiness.READY) config.globalState(now) else GlobalState(Duty.INACTIVE, null)
    val showSetup = !setup.complete || !setup.notifications || cards.new.isNotEmpty()
    val hero = LocalPadlaColors.current.of(state.duty).container
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, hero) {
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val light = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = hero.luminance() > 0.5f
        onDispose { if (light != null) bars.isAppearanceLightStatusBars = light }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val simName = simNamer(setup.sims, config.sims)
    val showSim = knowsSeveralSims(setup.sims, config.sims)
    var removedShown by rememberSaveable { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
            ) {
                item {
                    Hero(
                        config = config,
                        state = state,
                        now = now,
                        readiness = readiness,
                        onEnabled = { enabled -> update { it.copy(enabled = enabled, override = null) } },
                        onToggle = onToggle,
                        // The SIM cards are the last item.
                        onSimRoles = if (readiness == Readiness.NO_WORK_SIM && cards.new.isEmpty()) {
                            { scope.launch { list.animateScrollToItem(list.layoutInfo.totalItemsCount - 1) } }
                        } else {
                            null
                        },
                    )
                }
                if (showSetup) {
                    item {
                        SetupSteps(
                            setup = setup,
                            newSims = cards.new,
                            notificationsDenied = notificationsDenied,
                            onScreening = onScreening,
                            onPermissions = onPermissions,
                            onNotifications = onNotifications,
                            onNotificationSettings = onNotificationSettings,
                            onSim = { navigate(SimDetail(it)) },
                        )
                    }
                }
                item {
                    Entry(stringResource(R.string.hours_title), { navigate(Hours()) }) {
                        WeekChart(config.hours, modifier = Modifier.padding(top = 10.dp))
                    }
                }
                item { HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant) }
                item {
                    Entry(stringResource(R.string.callers_title), { navigate(Rules) }) {
                        Text(rulesSummary(config), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 28.dp, bottom = 4.dp),
                    ) {
                        Text(
                            stringResource(R.string.journal_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        if (calls.size > RECENT_CALLS) TextButton({ navigate(Calls) }) { Text(stringResource(R.string.journal_all)) }
                    }
                }
                if (calls.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.journal_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
                items(calls.take(RECENT_CALLS)) { CallRow(it, simName, showSim, withDay = true) }
                if (setup.permissions) {
                    item {
                        SimCards(
                            cards,
                            removedShown,
                            onRemovedShown = { removedShown = it },
                            onSim = { navigate(SimDetail(it)) },
                            onPhoneNumbers = onPermissions.takeUnless { setup.phoneNumbers },
                        )
                    }
                }
            }
            // The status bar keeps the state's color while the hero scrolls away under it.
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(hero))
        }
    }
}

/** The SIM cards in the phone, then those out of it, which [removedShown] expands; [onPhoneNumbers] asks to show their numbers. */
@Composable
private fun SimCards(cards: SimCards, removedShown: Boolean, onRemovedShown: (Boolean) -> Unit, onSim: (Int) -> Unit, onPhoneNumbers: (() -> Unit)?) {
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(R.string.sims_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp).semantics { heading() },
        )
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (cards.present.isEmpty()) {
                Text(
                    stringResource(R.string.sims_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            cards.present.forEach { (sim, card) -> SimRow(sim, card) { onSim(sim.subId) } }
            if (onPhoneNumbers != null && cards.present.isNotEmpty()) {
                TextButton(onPhoneNumbers) { Text(stringResource(R.string.show_sim_numbers)) }
            }
        }
        if (cards.absent.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable { onRemovedShown(!removedShown) }
                    .semantics {
                        if (removedShown) collapse { onRemovedShown(false); true } else expand { onRemovedShown(true); true }
                    }
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            ) {
                Text(
                    LocalResources.current.getQuantityString(R.plurals.sims_removed, cards.absent.size, cards.absent.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painterResource(R.drawable.ic_chevron),
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(if (removedShown) 270f else 90f),
                )
            }
            if (removedShown) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards.absent.forEach { card -> SimRow(null, card) { onSim(card.subId) } }
                }
            }
        }
    }
}

@Composable
private fun Hero(
    config: Config,
    state: GlobalState,
    now: LocalDateTime,
    readiness: Readiness,
    onEnabled: (Boolean) -> Unit,
    onToggle: (seen: Duty) -> Unit,
    onSimRoles: (() -> Unit)?,
) {
    val colors = LocalPadlaColors.current.of(state.duty)
    val content = colors.content
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.container, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .padding(WindowInsets.statusBars.asPaddingValues())
            .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    ) {
        val canEnable = readiness == Readiness.READY
        val switchEnabled = config.enabled || canEnable
        val attention = !config.enabled && canEnable
        val accent = LocalPadlaColors.current.work
        val glow = if (attention) pulse() else null
        val padla = stringResource(R.string.app_name)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.toggleable(config.enabled, enabled = switchEnabled, role = Role.Switch, onValueChange = onEnabled)
                .semantics { contentDescription = padla },
        ) {
            Text(padla, style = MaterialTheme.typography.titleLarge, color = content, modifier = Modifier.weight(1f))
            Switch(
                checked = config.enabled,
                onCheckedChange = null,
                enabled = switchEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.container,
                    checkedTrackColor = content,
                    checkedBorderColor = content,
                    uncheckedThumbColor = content.copy(alpha = 0.7f),
                    uncheckedTrackColor = Color.Transparent,
                    uncheckedBorderColor = content.copy(alpha = 0.7f),
                    disabledUncheckedThumbColor = content.copy(alpha = 0.3f),
                    disabledUncheckedTrackColor = Color.Transparent,
                    disabledUncheckedBorderColor = content.copy(alpha = 0.3f),
                ),
                modifier = Modifier.padding(vertical = 8.dp).drawBehind {
                    if (glow != null) {
                        val spread = 4.dp.toPx()
                        drawRoundRect(
                            accent.container.copy(alpha = glow.value),
                            topLeft = Offset(-spread, -spread),
                            size = Size(size.width + 2 * spread, size.height + 2 * spread),
                            cornerRadius = CornerRadius(size.height / 2 + spread),
                            style = Stroke(3.dp.toPx()),
                        )
                    }
                },
            )
        }
        Text(
            stringResource(R.string.state_name, stringResource(if (config.enabled && readiness != Readiness.READY) R.string.status_not_screening else dutyName(state.duty))),
            style = StateNameStyle,
            color = content,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 40.sp, maxFontSize = StateNameStyle.fontSize),
            modifier = Modifier.padding(top = 20.dp),
        )
        val fate = when {
            state.duty == Duty.INACTIVE -> stringResource(R.string.status_inactive_summary)
            state.until == null -> stringResource(if (state.duty.ringing) R.string.notification_ringing else R.string.notification_rejected)
            else -> stringResource(
                if (state.duty.ringing) R.string.notification_ringing_until else R.string.notification_rejected_until,
                moment(state.until),
            )
        }
        Text(fate, style = MaterialTheme.typography.titleMedium, color = content, modifier = Modifier.padding(top = 8.dp, end = 8.dp))
        val context = when {
            state.duty != Duty.INACTIVE -> stringResource(
                when (state.duty) {
                    Duty.WORK -> R.string.duty_work_summary
                    Duty.BREAK -> R.string.duty_break_summary
                    Duty.OFF -> R.string.duty_off_summary
                    else -> R.string.duty_overtime_summary
                },
            )
            readiness == Readiness.SETUP -> stringResource(R.string.inactive_setup)
            readiness == Readiness.NO_SIM -> stringResource(R.string.inactive_no_sim)
            readiness == Readiness.NO_WORK_SIM -> stringResource(R.string.inactive_no_work_sim)
            else -> stringResource(R.string.master_summary)
        }
        Text(context, style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp, end = 8.dp))

        val action = when (state.duty) {
            Duty.INACTIVE -> null
            Duty.WORK -> R.string.override_break
            Duty.OFF -> R.string.override_overtime
            Duty.BREAK, Duty.OVERTIME -> R.string.override_cancel
        }?.takeIf { state.until != null }
        if (onSimRoles != null) {
            Button(
                onClick = onSimRoles,
                colors = ButtonDefaults.buttonColors(containerColor = content, contentColor = colors.container),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                Text(stringResource(R.string.choose_sim_roles), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (action != null) {
            Button(
                onClick = { onToggle(state.duty) },
                colors = ButtonDefaults.buttonColors(containerColor = content, contentColor = colors.container),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                Text(stringResource(action), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (state.duty != Duty.INACTIVE) {
            val minute = now.hour * 60 + now.minute
            val override = state.takeIf { it.duty == Duty.BREAK || it.duty == Duty.OVERTIME }?.until?.let { until ->
                minute to (minute + Duration.between(now, until).toMinutes().toInt()).coerceAtMost(MINUTES_PER_DAY)
            }
            DayBar(
                spans = config.hours.workedMinutes(now.toLocalDate()),
                color = content,
                track = content.copy(alpha = 0.16f),
                now = minute,
                gap = colors.container,
                description = dayLabel(config.hours, now.dayOfWeek),
                override = override,
                axis = content.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 28.dp, end = 8.dp),
            )
        }
    }
}

/** A slow glow for an element that waits for the user, steady when the system turns animations off; read it while drawing. */
@Composable
private fun pulse(): State<Float> {
    if (!ValueAnimator.areAnimatorsEnabled()) return rememberUpdatedState(1f)
    return rememberInfiniteTransition("pulse").animateFloat(1f, 0.3f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), "glow")
}

@Composable
fun Entry(title: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 18.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            content()
        }
        Icon(painterResource(R.drawable.ic_chevron), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun rulesSummary(config: Config): String {
    val resources = LocalResources.current
    fun effect(callers: Callers) = config.rules.find { it.callers == callers }?.let {
        resources.getString(
            when (it.availability.mode) {
                Mode.WORKING_HOURS -> R.string.effect_working_hours
                Mode.ALWAYS_ALLOWED -> R.string.effect_always_allowed
                Mode.ALWAYS_REJECTED -> R.string.effect_always_rejected
                Mode.OWN_HOURS -> R.string.effect_own_hours
            },
        )
    }
    val labels = config.rules.count { it.callers is Callers.Label }
    val numbers = config.rules.count { it.callers is Callers.Number }
    return listOfNotNull(
        listOfNotNull(
            effect(Callers.Contacts)?.let { resources.getString(R.string.summary_contacts, it) },
            effect(Callers.Unknown)?.let { resources.getString(R.string.summary_unknown, it) },
        ).joinToString(" ").ifEmpty { null },
        labels.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.labels_count, it, it) },
        numbers.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.numbers_count, it, it) },
    ).joinToString("\n").ifEmpty { resources.getString(R.string.callers_none) }
}

@Composable
private fun SetupSteps(
    setup: Setup,
    newSims: List<Sim>,
    notificationsDenied: Boolean,
    onScreening: () -> Unit,
    onPermissions: () -> Unit,
    onNotifications: () -> Unit,
    onNotificationSettings: () -> Unit,
    onSim: (Int) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    ) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(
                stringResource(R.string.setup_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 4.dp).semantics { heading() },
            )
            SetupStep(1, stringResource(R.string.setup_screening), setup.screening, onScreening)
            SetupStep(2, stringResource(R.string.setup_permissions), setup.permissions, onPermissions)
            SetupStep(3, stringResource(R.string.setup_notifications), setup.notifications, onNotifications) {
                if (notificationsDenied) {
                    Text(stringResource(R.string.setup_notifications_denied), style = MaterialTheme.typography.bodySmall)
                    TextButton(onNotificationSettings, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.setup_app_settings)) }
                }
            }
            if (setup.permissions && setup.sims.isNotEmpty()) {
                SetupStep(4, stringResource(R.string.setup_sims), newSims.isEmpty(), null) {
                    val context = LocalContext.current
                    newSims.forEach { sim ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onSim(sim.subId) },
                        ) {
                            SimMark(null)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(context.simName(sim, null), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (sim.number != null) {
                                    Text(context.slotName(sim), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Icon(painterResource(R.drawable.ic_chevron), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStep(number: Int, text: String, done: Boolean, onClick: (() -> Unit)?, details: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(vertical = 10.dp)
                .size(28.dp)
                .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        ) {
            if (done) {
                Icon(painterResource(R.drawable.ic_check), stringResource(R.string.setup_done), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            } else {
                Text("$number", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (!done && onClick != null) {
                    FilledTonalButton(onClick, modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(R.string.setup_allow)) }
                }
            }
            if (!done) details()
        }
    }
}
