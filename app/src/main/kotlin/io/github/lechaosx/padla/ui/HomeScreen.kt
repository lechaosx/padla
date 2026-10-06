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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.MINUTES_PER_DAY
import io.github.lechaosx.padla.Mode
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.ScreenedCall
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.dutyName
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.ringing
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
    val workSubId = setup.workSubId(config.workSubId)
    val setupDone = setup.ready(config.workSubId) && setup.notifications
    val selectSim = { subId: Int -> update { it.copy(workSubId = subId) } }
    val hero = LocalPadlaColors.current.of(config.globalState(now).duty).container
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, hero) {
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val light = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = hero.luminance() > 0.5f
        onDispose { if (light != null) bars.isAppearanceLightStatusBars = light }
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
            ) {
                item {
                    Hero(
                        config = config,
                        now = now,
                        setup = setup,
                        onEnabled = { enabled -> update { it.copy(enabled = enabled, override = null) } },
                        onToggle = onToggle,
                    )
                }
                if (!setupDone) {
                    item {
                        SetupSteps(
                            setup = setup,
                            workSubId = workSubId,
                            notificationsDenied = notificationsDenied,
                            onScreening = onScreening,
                            onPermissions = onPermissions,
                            onNotifications = onNotifications,
                            onNotificationSettings = onNotificationSettings,
                            onSim = selectSim,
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
                    Entry(stringResource(R.string.exceptions_title), { navigate(Exceptions) }) {
                        Text(exceptionsSummary(config), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                items(calls.take(RECENT_CALLS)) { CallRow(it, setup.sims, withDay = true) }
                if (workSubId != null && setup.sims.size > 1) {
                    item { HorizontalDivider(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp), color = MaterialTheme.colorScheme.outlineVariant) }
                    item {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                            Text(stringResource(R.string.work_sim_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                            SimChoice(setup.sims, workSubId, selectSim)
                        }
                    }
                }
            }
            // The status bar keeps the state's color while the hero scrolls away under it.
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(hero))
        }
    }
}

@Composable
private fun Hero(
    config: Config,
    now: LocalDateTime,
    setup: Setup,
    onEnabled: (Boolean) -> Unit,
    onToggle: (seen: Duty) -> Unit,
) {
    val state = config.globalState(now)
    val colors = LocalPadlaColors.current.of(state.duty)
    val content = colors.content
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.container, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .padding(WindowInsets.statusBars.asPaddingValues())
            .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    ) {
        val canEnable = setup.ready(config.workSubId)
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
            stringResource(R.string.state_name, stringResource(dutyName(state.duty))),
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
            !setup.complete -> stringResource(R.string.inactive_setup)
            setup.sims.isEmpty() -> stringResource(R.string.inactive_no_sim_card)
            !canEnable -> stringResource(R.string.inactive_no_sim)
            else -> stringResource(R.string.master_summary)
        }
        Text(context, style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp, end = 8.dp))

        val action = when (state.duty) {
            Duty.INACTIVE -> null
            Duty.WORK -> R.string.override_break
            Duty.OFF -> R.string.override_overtime
            Duty.BREAK, Duty.OVERTIME -> R.string.override_cancel
        }?.takeIf { state.until != null }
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
private fun exceptionsSummary(config: Config): String {
    fun mode(mode: Mode) = when (mode) {
        Mode.WORKING_HOURS -> R.string.effect_working_hours
        Mode.ALWAYS_ALLOWED -> R.string.effect_always_allowed
        Mode.ALWAYS_REJECTED -> R.string.effect_always_rejected
        Mode.OWN_HOURS -> R.string.effect_own_hours
    }
    val groups = stringResource(
        R.string.exceptions_summary,
        stringResource(mode(config.contacts.mode)),
        stringResource(mode(config.unknownNumbers.mode)),
    )
    if (config.numbers.isEmpty()) return groups
    return groups + "\n" + LocalResources.current.getQuantityString(R.plurals.numbers_count, config.numbers.size, config.numbers.size)
}

@Composable
private fun SetupSteps(
    setup: Setup,
    workSubId: Int?,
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
            // With exactly one SIM, that SIM is the work SIM, so there is nothing to choose.
            if (setup.permissions && setup.sims.size != 1) {
                SetupStep(4, stringResource(R.string.setup_sim), workSubId != null, null) {
                    if (setup.sims.isEmpty()) {
                        Text(stringResource(R.string.work_sim_none), style = MaterialTheme.typography.bodySmall)
                    }
                    SimChoice(setup.sims, workSubId, onSim)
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

@Composable
private fun SimChoice(sims: List<Sim>, selected: Int?, onSelect: (Int) -> Unit) {
    Column(Modifier.selectableGroup()) {
        sims.forEach { sim ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .selectable(selected = sim.subId == selected, role = Role.RadioButton) { onSelect(sim.subId) },
            ) {
                RadioButton(selected = sim.subId == selected, onClick = null)
                Text(sim.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
    Spacer(Modifier.height(4.dp))
}
