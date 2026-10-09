package io.github.lechaosx.padla.ui

import android.animation.ValueAnimator
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import io.github.lechaosx.padla.CallerKind
import io.github.lechaosx.padla.CallerRule
import io.github.lechaosx.padla.Callers
import io.github.lechaosx.padla.Config
import io.github.lechaosx.padla.Duty
import io.github.lechaosx.padla.GlobalState
import io.github.lechaosx.padla.Journal
import io.github.lechaosx.padla.Problem
import io.github.lechaosx.padla.R
import io.github.lechaosx.padla.Readiness
import io.github.lechaosx.padla.Recent
import io.github.lechaosx.padla.Setup
import io.github.lechaosx.padla.dayPlan
import io.github.lechaosx.padla.dutyName
import io.github.lechaosx.padla.fateChange
import io.github.lechaosx.padla.globalState
import io.github.lechaosx.padla.inactiveConsequence
import io.github.lechaosx.padla.inactiveText
import io.github.lechaosx.padla.mention
import io.github.lechaosx.padla.outcomes
import io.github.lechaosx.padla.problems
import io.github.lechaosx.padla.recent
import io.github.lechaosx.padla.setupStep
import io.github.lechaosx.padla.ringing
import io.github.lechaosx.padla.simCards
import io.github.lechaosx.padla.toggleAction
import io.github.lechaosx.padla.untilSwitchedBack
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
    setUp: Boolean,
    now: LocalDateTime,
    deniedForGood: Boolean,
    update: ((Config) -> Config) -> Unit,
    onToggle: (seen: Duty) -> Unit,
    onScreening: () -> Unit,
    onAccess: () -> Unit,
    onSettings: () -> Unit,
    snackbar: SnackbarHostState,
    navigate: (NavKey) -> Unit,
    contactsRead: Int = 0,
    checkOf: suspend (List<CallerRule>) -> RulesCheck? = { null },
    contactOf: suspend (Callers) -> RuleContact? = { null },
    contactLabels: List<String>? = null,
    notificationsOff: Boolean = false,
    onNotificationSettings: () -> Unit = {},
) {
    // Undo belongs to this screen; once the user leaves it, the deletion stands.
    DisposableEffect(snackbar) { onDispose { snackbar.currentSnackbarData?.dismiss() } }
    val readiness = setup.readiness(config.sims)
    val cards = simCards(config.sims, setup.sims)
    // Without a SIM to screen, Padla shows that it is inactive rather than a state that rejects nothing.
    val state = if (readiness == Readiness.READY) config.globalState(now) else GlobalState(Duty.INACTIVE, null)
    val hero = LocalPadlaColors.current.of(state.duty).container
    val window = LocalActivity.current?.window
    val view = LocalView.current
    DisposableEffect(window, hero) {
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val light = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = hero.luminance() > 0.5f
        onDispose { if (light != null) bars.isAppearanceLightStatusBars = light }
    }
    val recent = journal.recent(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
    val check = rememberCheck(config.rules, contactsRead, checkOf)
    // Contacts that cannot be read tell of no gone contact.
    val gone = check?.let { found -> config.rules.mapNotNull { (it.callers as? Callers.Contact)?.key }.filter { it !in found.contacts }.toSet() }
    val problems = config.problems(readiness, cards.new, gone, contactLabels)
    // The one fix for what Padla lacks first; the SIM cards without a role need one before those that are Personal.
    val fix: Pair<Int, () -> Unit>? = when (readiness) {
        // Once Android no longer asks, only the settings can grant what Padla lacks.
        Readiness.SCREENING -> if (deniedForGood) R.string.setup_app_settings to onSettings else R.string.setup_allow to onScreening
        Readiness.ACCESS -> if (deniedForGood) R.string.setup_app_settings to onSettings else R.string.setup_allow to onAccess
        Readiness.NO_WORK_SIM -> R.string.choose_sim_roles to { navigate(chooseRoles(cards.new.ifEmpty { cards.present.map { it.first } }.map { it.subId })) }
        Readiness.NO_SIM, Readiness.READY -> null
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
                        state = state,
                        now = now,
                        readiness = readiness,
                        reason = LocalResources.current.inactiveText(config.enabled, readiness, cards, setupStep(readiness, setUp)),
                        fix = fix,
                        onEnabled = { enabled -> update { it.copy(enabled = enabled) } },
                        onToggle = onToggle,
                    )
                }
                item {
                    Entry(stringResource(R.string.hours_title), { navigate(Hours()) }) {
                        // One line whatever it says, so that the toggle moves nothing below it.
                        Text(
                            hoursLine(config, now),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        WeekChart(config.hours, now, Modifier.padding(top = 10.dp))
                    }
                }
                item {
                    Entry(stringResource(R.string.callers_title), { navigate(Rules) }) {
                        CallersPreview(config.rules, now, check, problems.filterIsInstance<Problem.LostCallers>().singleOrNull()?.callers, contactsRead, contactOf)
                    }
                }
                item {
                    Entry(stringResource(R.string.journal_title), { navigate(Calls) }) { RecentCalls(journal, recent, now) }
                }
                if (setup.access) {
                    item {
                        Entry(stringResource(R.string.sims_title), { navigate(Sims) }) {
                            SimsPreview(LocalContext.current.simLines(cards), missingRoles = problems.any { it is Problem.NewSims })
                        }
                    }
                }
                // Last and quiet, once Padla screens calls, so that a user who declined is offered notifications again without being pressed.
                if (notificationsOff && state.duty != Duty.INACTIVE) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp)) {
                            Text(
                                stringResource(R.string.notifications_off),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onNotificationSettings) { Text(stringResource(R.string.notifications_turn_on)) }
                        }
                    }
                }
            }
            // The status bar keeps the state's color while the hero scrolls away under it.
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(hero))
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun Hero(
    config: Config,
    state: GlobalState,
    now: LocalDateTime,
    readiness: Readiness,
    reason: String?,
    fix: Pair<Int, () -> Unit>?,
    onEnabled: (Boolean) -> Unit,
    onToggle: (seen: Duty) -> Unit,
) {
    val colors = LocalPadlaColors.current.of(state.duty)
    val content = colors.content
    Column(
        Modifier
            .fillMaxWidth()
            // Between Inactive and the states, and between the steps of setup, the hero changes its height, briefly animated.
            .animateContentSize(tween(200))
            .background(colors.container, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .padding(WindowInsets.statusBars.asPaddingValues())
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
    ) {
        // Live while Padla cannot screen calls, so the user decides whether it starts by itself once it can.
        val attention = !config.enabled && readiness == Readiness.READY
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
                        stringResource(dutyName(state.duty)),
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
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.container,
                    checkedTrackColor = content,
                    checkedBorderColor = content,
                    uncheckedThumbColor = content.copy(alpha = 0.7f),
                    uncheckedTrackColor = Color.Transparent,
                    uncheckedBorderColor = content.copy(alpha = 0.7f),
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
            state.duty == Duty.INACTIVE -> stringResource(inactiveConsequence(config.enabled))
            config.untilSwitchedBack(now, fateUntil) -> stringResource(if (state.duty.ringing) R.string.notification_ringing_switch else R.string.notification_rejected_switch)
            fateUntil == null -> stringResource(if (state.duty.ringing) R.string.notification_ringing else R.string.notification_rejected)
            else -> stringResource(if (state.duty.ringing) R.string.notification_ringing_until else R.string.notification_rejected_until, moment(fateUntil, now, end = true))
        }
        val context = when (state.duty) {
            Duty.WORK, Duty.BREAK -> stringResource(R.string.duty_work_summary)
            Duty.OFF, Duty.OVERTIME -> stringResource(R.string.duty_off_summary)
            Duty.INACTIVE -> reason.orEmpty()
        }
        val type = MaterialTheme.typography
        val screening = state.duty != Duty.INACTIVE
        // While Padla screens calls, room for the tallest fate, with its time on any weekday, and the tallest context,
        // measured at this width, keeps the button and the day in place when the toggle is used or the state changes.
        val fates = listOf(
            R.string.notification_ringing,
            R.string.notification_rejected,
            R.string.notification_ringing_switch,
            R.string.notification_rejected_switch,
        ).map { stringResource(it) } +
            (0L..6L).flatMap {
                val day = WIDEST_MOMENT.plusDays(it)
                listOf(moment(day, WIDEST_MOMENT.minusDays(1)), moment(day.toLocalDate().plusDays(1).atStartOfDay(), WIDEST_MOMENT.minusDays(1), end = true))
            }.flatMap {
                listOf(stringResource(R.string.notification_ringing_until, it), stringResource(R.string.notification_rejected_until, it))
            }
        val contexts = listOf(stringResource(R.string.duty_work_summary), stringResource(R.string.duty_off_summary))
        BoxWithConstraints {
            val measurer = rememberTextMeasurer()
            val width = constraints.maxWidth
            val reserve = remember(measurer, width, fates, contexts, type) {
                fun tallest(texts: List<String>, style: TextStyle) = texts.maxOf { measurer.measure(it, style, constraints = Constraints(maxWidth = width)).size.height }
                tallest(fates, type.titleMedium) + tallest(contexts, type.bodyMedium)
            }
            val density = LocalDensity.current
            Column(Modifier.heightIn(min = if (screening) with(density) { (reserve + 8.dp.roundToPx() + 2.dp.roundToPx()).toDp() } else 0.dp)) {
                Text(fate, style = type.titleMedium, color = content, modifier = Modifier.padding(top = 8.dp).testTag(HERO_FATE))
                Text(context, style = type.bodyMedium, color = content.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp).testTag(HERO_CONTEXT))
            }
        }

        val action = toggleAction(config, state.duty, now)
        val button = fix?.let { (label, onClick) -> stringResource(label) to onClick } ?: action?.let { stringResource(it) to { onToggle(state.duty) } }
        if (button != null) {
            Button(
                onClick = button.second,
                colors = ButtonDefaults.buttonColors(containerColor = content, contentColor = colors.container),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                Text(button.first, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }
        if (screening) {
            val today = config.dayPlan(now.toLocalDate())
            DayBar(
                today,
                track = content.copy(alpha = 0.16f),
                worked = content,
                height = 16.dp,
                now = now.hour * 60 + now.minute,
                marker = content,
                gap = colors.container,
                axis = content.copy(alpha = 0.75f),
                description = planLabel(today),
                modifier = Modifier.padding(top = 28.dp),
            )
        }
    }
}

/** Test tags of the hero's two lines: what happens to work calls, and where the plan is or why Padla is inactive. */
internal const val HERO_FATE = "hero-fate"
internal const val HERO_CONTEXT = "hero-context"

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

/**
 * How many rules there are, or the [lost] callers, and what the rules add up to as of [now]: for each kind of caller, the
 * callers of the rules that can decide, named as the list of rules names them, with the contacts of the [check] as read
 * [contactsRead].
 */
@Composable
private fun CallersPreview(
    rules: List<CallerRule>,
    now: LocalDateTime,
    check: RulesCheck?,
    lost: List<Callers>?,
    contactsRead: Int,
    contactOf: suspend (Callers) -> RuleContact?,
) {
    val style = MaterialTheme.typography.bodyMedium
    if (lost != null) {
        val line = lost.singleOrNull()?.let { callers -> stringResource(R.string.lost_caller_line, LocalContext.current.mention(callers)).replaceFirstChar { it.titlecase() } }
            ?: LocalResources.current.getQuantityString(R.plurals.lost_callers_line, lost.size, lost.size)
        // In place of the count, so that the warning takes no room of its own.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_warning), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(end = 8.dp).size(16.dp))
            Text(line, style = style, color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Text(
            if (rules.isEmpty()) stringResource(R.string.callers_none) else LocalResources.current.getQuantityString(R.plurals.rules_count, rules.size, rules.size),
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val numbers = rules.mapNotNull { (it.callers as? Callers.Number)?.number }.toSet()
    val owners by produceState(emptyMap<String, RuleContact>(), numbers, contactsRead) {
        value = numbers.mapNotNull { number -> contactOf(Callers.Number(number))?.let { number to it } }.toMap()
    }
    val sameNumber = rememberSameNumber()
    val groups = outcomes(rules, check?.shadows, now)
    if (groups.isEmpty()) return
    val labels = groups.map { (kind, _) -> stringResource(outcomeName(kind)) }
    val measurer = rememberTextMeasurer()
    val labelWidth = with(LocalDensity.current) { labels.maxOf { measurer.measure(it, style).size.width }.toDp() }
    Column(Modifier.padding(top = 6.dp)) {
        groups.zip(labels).forEach { (group, label) ->
            val (kind, kindRules) = group
            val names = kindRules.map { rule ->
                val number = (rule.callers as? Callers.Number)?.number
                val owner = number?.let { owners[it] }
                val name = when {
                    owner != null -> owner.numbers.find { sameNumber(it.number, number) }?.let { stringResource(R.string.contact_with_type, owner.name, it.type) } ?: owner.name
                    rule.callers is Callers.Label -> rule.callers.title
                    else -> ruleName(rule.callers, check)
                }
                rule.until?.let { stringResource(R.string.name_until, name, moment(it, now, end = true)) } ?: name
            }
            val spoken = "$label: ${names.joinToString()}"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp).clearAndSetSemantics { contentDescription = spoken },
            ) {
                KindMark(kind, 20.dp)
                Text(label, style = style, maxLines = 1, modifier = Modifier.padding(start = 10.dp).width(labelWidth))
                FittedNames(names, style, Modifier.weight(1f).padding(start = 12.dp))
            }
        }
    }
}

/** What callers of [kind] get, from the user's point of view. */
private fun outcomeName(kind: CallerKind) = when (kind) {
    CallerKind.PERSONAL -> R.string.outcome_personal
    CallerKind.WORK -> R.string.outcome_work
    CallerKind.WORK_OWN_HOURS -> R.string.outcome_own_hours
    CallerKind.BLOCKED -> R.string.outcome_blocked
}

/** As many of [names] as fit one line, then how many more there are. */
@Composable
private fun FittedNames(names: List<String>, style: TextStyle, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val width = constraints.maxWidth
        fun more(shown: Int) = if (shown < names.size) " +${names.size - shown}" else ""
        val shown = (names.size downTo 1).firstOrNull { count ->
            measurer.measure(names.take(count).joinToString(", ") + more(count), style, maxLines = 1, constraints = Constraints(maxWidth = Int.MAX_VALUE)).size.width <= width
        }
        if (shown != null) {
            Text(names.take(shown).joinToString(", ") + more(shown), style = style, color = color, maxLines = 1)
        } else {
            // Not even the first name fits whole, so it gives way to the count.
            Row {
                Text(names.first(), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (names.size > 1) Text(more(1), style = style, color = color, maxLines = 1)
            }
        }
    }
}

/**
 * The rejected calls the main screen shows from [recent], under a line that says since when, or since when nothing was
 * rejected, as of [now].
 */
@Composable
private fun RecentCalls(journal: Journal, recent: Recent, now: LocalDateTime) {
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
            modifier = Modifier.semantics { contentDescription = spoken ?: line },
        )
    }
    recent.calls.forEach { call ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            Text(
                call.name ?: call.number.ifEmpty { stringResource(R.string.number_withheld) },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                moment(localTime(call.at), now),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/**
 * One line for each SIM card in the phone: its mark, its slot and carrier, its number while it fits, and its role at the
 * end, where the roles line up, as a warning for a card without one while [missingRoles] are a problem.
 */
@Composable
private fun SimsPreview(lines: List<SimLine>, missingRoles: Boolean) {
    val style = MaterialTheme.typography.bodyMedium
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (lines.isEmpty()) {
        Text(stringResource(R.string.sims_none), style = style, color = muted)
        return
    }
    Column(Modifier.padding(top = 2.dp)) {
        lines.forEach { line ->
            val name = line.number?.let { stringResource(R.string.sim_name_number, line.name, it) } ?: line.name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clearAndSetSemantics { contentDescription = "$name: ${line.roleName}" },
            ) {
                SimMark(line.role, 20.dp)
                Row(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(line.name, style = style, maxLines = 1)
                    if (line.number != null) {
                        Text(
                            " · ${line.number}",
                            style = style,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                if (missingRoles && line.role == null) {
                    val warning = MaterialTheme.colorScheme.error
                    Icon(painterResource(R.drawable.ic_warning), null, tint = warning, modifier = Modifier.padding(start = 12.dp, end = 6.dp).size(16.dp))
                    Text(line.roleName, style = style, color = warning, maxLines = 1)
                } else {
                    Text(line.roleName, style = style, color = muted, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}
