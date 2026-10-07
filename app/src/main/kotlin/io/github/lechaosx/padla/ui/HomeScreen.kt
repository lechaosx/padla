package io.github.lechaosx.padla.ui

import android.animation.ValueAnimator
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavKey
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.GlobalState
import io.github.lechaosx.padla.MINUTES_PER_DAY
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Readiness
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.Sim
import io.github.lechaosx.padla.SimCard
import io.github.lechaosx.padla.SimCards
import io.github.lechaosx.padla.canToggle
import io.github.lechaosx.padla.covers
import io.github.lechaosx.padla.dutyName
import io.github.lechaosx.padla.fateChange
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.noWorkSimReason
import io.github.lechaosx.padla.recent
import io.github.lechaosx.padla.ringing
import io.github.lechaosx.padla.simCards
import io.github.lechaosx.padla.simName
import io.github.lechaosx.padla.slotName
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/** A Monday at a time with a two-digit hour in either clock format, as long as a time gets. */
private val WIDEST_MOMENT: LocalDateTime = LocalDateTime.of(2026, 10, 5, 22, 58)

@Composable
fun HomeScreen(
    config: Config,
    journal: Journal,
    setup: Setup,
    now: LocalDateTime,
    notificationsDenied: Boolean,
    permissionsDenied: Boolean,
    update: ((Config) -> Config) -> Unit,
    onToggle: (seen: Duty) -> Unit,
    onScreening: () -> Unit,
    onPermissions: () -> Unit,
    onNotifications: () -> Unit,
    onNotificationSettings: () -> Unit,
    onAppSettings: () -> Unit,
    snackbar: SnackbarHostState,
    onDeleteOverride: (id: Long) -> Unit,
    navigate: (NavKey) -> Unit,
) {
    // Undo belongs to this screen; once the user leaves it, the deletion stands.
    DisposableEffect(snackbar) { onDispose { snackbar.currentSnackbarData?.dismiss() } }
    val readiness = setup.readiness(config.sims)
    val cards = simCards(config.sims, setup.sims)
    // Without a SIM to screen, Padla shows that it is inactive rather than a state that rejects nothing.
    val state = if (readiness == Readiness.READY) config.globalState(now) else GlobalState(Duty.INACTIVE, null)
    val showSetup = !setup.complete || !setup.phoneNumbers || !setup.notifications || cards.new.isNotEmpty()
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
    val simDetail = simDescriber(setup.sims, config.sims)
    val recent = journal.recent(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
    var removedShown by rememberSaveable { mutableStateOf(false) }
    val simsHeading = remember { FocusRequester() }
    val simsEmphasis = remember { Animatable(0f) }
    var simsLit by remember { mutableStateOf(false) }
    var simsHighlight by remember { mutableStateOf<Job?>(null) }
    val onSimRoles: (() -> Unit)? = when {
        readiness != Readiness.NO_WORK_SIM || cards.new.isNotEmpty() -> null
        cards.present.size == 1 -> fun() = navigate(SimDetail(cards.present.single().first.subId))
        else -> fun() {
            val previous = simsHighlight
            simsHighlight = scope.launch {
                previous?.cancelAndJoin()
                // The SIM cards are the last item, so the list scrolls only as far as it takes to show them whole.
                list.animateScrollToItem(list.layoutInfo.totalItemsCount - 1)
                simsHeading.requestFocus()
                // They may have been in view already, so they light up to show where to choose.
                simsLit = true
                try {
                    if (ValueAnimator.areAnimatorsEnabled()) {
                        simsEmphasis.animateTo(1f, tween(250))
                        simsEmphasis.animateTo(0f, tween(900, delayMillis = 600))
                    } else {
                        simsEmphasis.snapTo(1f)
                        delay(1500)
                        simsEmphasis.snapTo(0f)
                    }
                } finally {
                    simsLit = false
                }
            }
        }
    }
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
                        noWorkSim = if (config.enabled && readiness.withoutWorkSim) LocalResources.current.noWorkSimReason(cards) else null,
                        onEnabled = { enabled -> update { it.copy(enabled = enabled) } },
                        onToggle = onToggle,
                        onPlan = { navigate(OverrideEditor) },
                        onSimRoles = onSimRoles,
                    )
                }
                val covers = config.overrides.covers(now)
                val current = config.overrides.indices.filter { config.overrides[it].until > now }.sortedBy { config.overrides[it].from }
                if (current.isNotEmpty()) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp).padding(top = 28.dp, bottom = 4.dp)) {
                            Text(stringResource(R.string.overrides_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                            OverrideTimeline(config.overrides, covers, now, Modifier.padding(top = 12.dp))
                        }
                    }
                    items(current, key = { config.overrides[it].id }) { index ->
                        val delete = stringResource(R.string.delete)
                        OverrideRow(
                            config.overrides,
                            index,
                            covers[index],
                            now,
                            onDelete = { onDeleteOverride(config.overrides[index].id) },
                            Modifier
                                .animateItem(fadeOutSpec = null)
                                .semantics { customActions = listOf(CustomAccessibilityAction(delete) { onDeleteOverride(config.overrides[index].id); true }) },
                        )
                    }
                }
                if (showSetup) {
                    item {
                        SetupSteps(
                            setup = setup,
                            newSims = cards.new,
                            stored = config.sims,
                            notificationsDenied = notificationsDenied,
                            permissionsDenied = permissionsDenied,
                            onScreening = onScreening,
                            onPermissions = onPermissions,
                            onNotifications = onNotifications,
                            onNotificationSettings = onNotificationSettings,
                            onAppSettings = onAppSettings,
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
                    Entry(stringResource(R.string.callers_title), { navigate(Rules) }) { RulesPreview(config.rules) }
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 28.dp),
                    ) {
                        Text(
                            stringResource(R.string.journal_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        if (journal.calls.isNotEmpty()) TextButton({ navigate(Calls) }) { Text(stringResource(R.string.journal_all)) }
                    }
                }
                item {
                    val since = recent.since
                    val line = when {
                        recent.calls.isEmpty() && (since == null || journal.calls.isEmpty()) -> stringResource(R.string.journal_empty)
                        since == null -> null
                        recent.calls.isEmpty() -> stringResource(R.string.nothing_since, moment(localTime(since), now))
                        else -> span(since, recent.until, now)
                    }
                    val spoken = if (since != null && recent.calls.isNotEmpty()) span(since, recent.until, now, spoken = true) else line
                    if (line != null) {
                        Text(
                            line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 4.dp).semantics { contentDescription = spoken ?: line },
                        )
                    }
                }
                items(recent.calls, key = ::callKey) { CallRow(it, moment(localTime(it.at), now), simDetail) }
                if (setup.permissions) {
                    item {
                        SimCards(cards, removedShown, onRemovedShown = { removedShown = it }, onSim = { navigate(SimDetail(it)) }, simsHeading, simsLit, { simsEmphasis.value })
                    }
                }
            }
            // The status bar keeps the state's color while the hero scrolls away under it.
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(hero))
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars))
        }
    }
}

/** Whether the SIM cards are lit up to show where to choose their roles. */
internal val SimCardsLit = SemanticsPropertyKey<Boolean>("SimCardsLit")
private var SemanticsPropertyReceiver.simCardsLit by SimCardsLit

/**
 * The SIM cards in the phone, while [lit] with their borders lit by [emphasis] from 0 to 1, then those out of it,
 * which [removedShown] expands.
 */
@Composable
private fun SimCards(
    cards: SimCards,
    removedShown: Boolean,
    onRemovedShown: (Boolean) -> Unit,
    onSim: (Int) -> Unit,
    heading: FocusRequester,
    lit: Boolean,
    emphasis: () -> Float,
) {
    Column(Modifier.padding(top = 16.dp).semantics { simCardsLit = lit }) {
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(R.string.sims_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)
                .semantics { heading() }
                .focusRequester(heading)
                .focusable(),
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
            cards.present.forEach { (sim, card) -> SimRow(sim, card, emphasis) { onSim(sim.subId) } }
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
                    painterResource(R.drawable.ic_expand),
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
    noWorkSim: String?,
    onEnabled: (Boolean) -> Unit,
    onToggle: (seen: Duty) -> Unit,
    onPlan: () -> Unit,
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
        var nameSize by remember { mutableFloatStateOf(0f) }
        // One line at the largest size, so that whatever the name, everything below it stays in place.
        val nameHeight = with(LocalDensity.current) { (StateNameStyle.fontSize * StateNameStyle.lineHeight.value).toDp() }
        Row(Modifier.padding(top = 16.dp)) {
            Box(Modifier.weight(1f).height(nameHeight).alignBy(FirstBaseline), contentAlignment = Alignment.BottomStart) {
                Text(
                    stringResource(
                        R.string.state_name,
                        stringResource(
                            when {
                                noWorkSim != null -> R.string.status_no_work_sim
                                config.enabled && readiness != Readiness.READY -> R.string.status_not_screening
                                else -> dutyName(state.duty)
                            },
                        ),
                    ),
                    style = StateNameStyle,
                    color = content,
                    maxLines = 2,
                    autoSize = StateNameSize(min = 24.sp, wrap = 48.sp, max = StateNameStyle.fontSize),
                    onTextLayout = { nameSize = with(it.layoutInput.density) { it.layoutInput.style.fontSize.toPx() } },
                )
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = onEnabled,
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
                modifier = Modifier
                    .padding(start = 12.dp)
                    // Centers the switch on the capitals of the name's first line, which reach 0.8 em above its baseline.
                    .alignBy { it.measuredHeight / 2 + (nameSize * 0.4f).roundToInt() }
                    .semantics { contentDescription = padla }
                    .drawBehind {
                        if (glow != null) {
                            val spread = 4.dp.toPx()
                            // The switch's touch target is taller than its track, which the ring follows.
                            val track = 32.dp.toPx()
                            drawRoundRect(
                                accent.container.copy(alpha = glow.value),
                                topLeft = Offset(-spread, (size.height - track) / 2 - spread),
                                size = Size(size.width + 2 * spread, track + 2 * spread),
                                cornerRadius = CornerRadius(track / 2 + spread),
                                style = Stroke(3.dp.toPx()),
                            )
                        }
                    },
            )
        }
        val fateUntil = config.fateChange(now)
        val fate = when {
            noWorkSim != null -> noWorkSim
            state.duty == Duty.INACTIVE -> stringResource(R.string.status_inactive_summary)
            fateUntil == null -> stringResource(if (state.duty.ringing) R.string.notification_ringing else R.string.notification_rejected)
            else -> stringResource(if (state.duty.ringing) R.string.notification_ringing_until else R.string.notification_rejected_until, moment(fateUntil, now))
        }
        val context = when {
            noWorkSim != null -> null
            state.duty == Duty.WORK || state.duty == Duty.BREAK -> stringResource(R.string.duty_work_summary)
            state.duty == Duty.OFF || state.duty == Duty.OVERTIME -> stringResource(R.string.duty_off_summary)
            readiness == Readiness.SETUP -> stringResource(R.string.inactive_setup)
            readiness == Readiness.NO_SIM -> stringResource(R.string.inactive_no_sim)
            readiness == Readiness.NO_WORK_SIM -> stringResource(R.string.inactive_no_work_sim)
            else -> stringResource(R.string.master_summary)
        }
        val type = MaterialTheme.typography
        // Room for the tallest fate, with its time on any weekday, and the tallest context of the states that follow the
        // working hours, measured at this width, keeps the button and the day in place across those states.
        val fates = listOf(R.string.notification_ringing, R.string.notification_rejected, R.string.status_inactive_summary).map { stringResource(it) } +
            (0L..6L).map { moment(WIDEST_MOMENT.plusDays(it), WIDEST_MOMENT.minusDays(1)) }.flatMap {
                listOf(stringResource(R.string.notification_ringing_until, it), stringResource(R.string.notification_rejected_until, it))
            }
        val contexts = listOf(stringResource(R.string.duty_work_summary), stringResource(R.string.duty_off_summary))
        BoxWithConstraints(Modifier.padding(end = 8.dp)) {
            val measurer = rememberTextMeasurer()
            val width = constraints.maxWidth
            val reserve = remember(measurer, width, fates, contexts, type) {
                fun tallest(texts: List<String>, style: TextStyle) = texts.maxOf { measurer.measure(it, style, constraints = Constraints(maxWidth = width)).size.height }
                tallest(fates, type.titleMedium) + tallest(contexts, type.bodyMedium)
            }
            val density = LocalDensity.current
            // Without the day or a button below, nothing needs to stay in place, so the hero ends after its text.
            val steady = state.duty != Duty.INACTIVE || onSimRoles != null
            Column(Modifier.heightIn(min = if (steady) with(density) { (reserve + 8.dp.roundToPx() + 2.dp.roundToPx()).toDp() } else 0.dp)) {
                Text(fate, style = type.titleMedium, color = content, modifier = Modifier.padding(top = 8.dp))
                if (context != null) Text(context, style = type.bodyMedium, color = content.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp))
            }
        }

        val action = when (state.duty) {
            Duty.INACTIVE -> null
            Duty.WORK -> R.string.override_break
            Duty.OFF -> R.string.override_overtime
            Duty.BREAK, Duty.OVERTIME -> R.string.override_cancel
        }?.takeIf { config.canToggle(state.duty, now) }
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
        if (state.duty != Duty.INACTIVE) {
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 20.dp)) {
                if (action != null) {
                    Button(
                        onClick = { onToggle(state.duty) },
                        colors = ButtonDefaults.buttonColors(containerColor = content, contentColor = colors.container),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    ) {
                        Text(stringResource(action), style = MaterialTheme.typography.titleMedium)
                    }
                }
                TextButton(onPlan, colors = ButtonDefaults.textButtonColors(contentColor = content)) {
                    Text(stringResource(R.string.override_plan), style = MaterialTheme.typography.titleMedium)
                }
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

/**
 * The largest size from [max] down to [wrap] at which the text fits its box on one line, or else the largest size from
 * [wrap] down to [min] at which it fits the box and wraps only between words.
 */
private data class StateNameSize(val min: TextUnit, val wrap: TextUnit, val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = max.value
        while (size > min.value) {
            val layout = performLayout(constraints, text, size.sp)
            val fits = if (size > wrap.value) layout.lineCount == 1 else (0 until layout.lineCount - 1).all { text[layout.getLineEnd(it) - 1].isWhitespace() }
            if (fits && !layout.hasVisualOverflow) return size.sp
            size -= 2
        }
        return min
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
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        content()
    }
}

/**
 * A [leading] mark or control, a block of [text], and a [trailing] one, centered on one line through the middle of the
 * row, so that rows of any number of text lines line up with each other.
 */
@Composable
fun MarkRow(leading: @Composable () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}, text: @Composable ColumnScope.() -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        leading()
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), content = text)
        trailing()
    }
}

/** How many rules there are, and the kind of each in the order Padla checks them. */
@Composable
private fun RulesPreview(rules: List<CallerRule>) {
    Text(
        if (rules.isEmpty()) stringResource(R.string.callers_none) else LocalResources.current.getQuantityString(R.plurals.rules_count, rules.size, rules.size),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (rules.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 10.dp)) {
            rules.forEach { KindMark(it.kind, 20.dp) }
        }
    }
}

@Composable
private fun SetupSteps(
    setup: Setup,
    newSims: List<Sim>,
    stored: List<SimCard>,
    notificationsDenied: Boolean,
    permissionsDenied: Boolean,
    onScreening: () -> Unit,
    onPermissions: () -> Unit,
    onNotifications: () -> Unit,
    onNotificationSettings: () -> Unit,
    onAppSettings: () -> Unit,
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
            SetupStep(2, stringResource(R.string.setup_permissions), setup.permissions && setup.phoneNumbers, onPermissions) {
                if (permissionsDenied) {
                    Text(stringResource(R.string.setup_permissions_denied), style = MaterialTheme.typography.bodySmall)
                    TextButton(onAppSettings, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.setup_app_settings)) }
                }
            }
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
                        val card = stored.find { it.subId == sim.subId }
                        MarkRow(
                            leading = { SimMark(null) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onSim(sim.subId) },
                        ) {
                            Text(context.simName(sim, card), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if ((sim.number ?: card?.number) != null) {
                                Text(context.slotName(sim), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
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
