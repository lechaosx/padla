package io.github.lechaosx.padla

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Icon
import androidx.core.app.NotificationCompat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private const val STATUS_CHANNEL = "status"
private const val SUMMARY_CHANNEL = "summary"
private const val ATTENTION_CHANNEL = "attention"
private const val STATUS_ID = 1
private const val SUMMARY_ID = 2
private const val ATTENTION_ID = 3

/**
 * Creates a channel for each meaning: the state, the summaries of rejected calls, and what needs attention, which alerts
 * without a sound or vibration. None bypasses Do Not Disturb. Any other channel is one Padla no longer uses, so it is
 * deleted to keep it out of the system settings.
 */
fun Context.createChannels() {
    val notifications = getSystemService(NotificationManager::class.java)
    val channels = listOf(
        NotificationChannel(STATUS_CHANNEL, getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW),
        NotificationChannel(SUMMARY_CHANNEL, getString(R.string.channel_summary), NotificationManager.IMPORTANCE_LOW),
        NotificationChannel(ATTENTION_CHANNEL, getString(R.string.channel_attention), NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null)
            enableVibration(false)
        },
    )
    channels.forEach { it.setBypassDnd(false) }
    notifications.createNotificationChannels(channels)
    notifications.notificationChannels.filter { channel -> channels.none { it.id == channel.id } }.forEach { notifications.deleteNotificationChannel(it.id) }
}

fun dutyName(duty: Duty) = when (duty) {
    Duty.INACTIVE -> R.string.status_inactive
    Duty.WORK -> R.string.duty_work
    Duty.BREAK -> R.string.duty_break
    Duty.OFF -> R.string.duty_off
    Duty.OVERTIME -> R.string.duty_overtime
}

/** Why Padla is inactive, see [inactiveReason], with the [step] of first setup it is; null while it screens calls. */
fun Resources.inactiveText(enabled: Boolean, readiness: Readiness, cards: SimCards, step: Int?): String? {
    val reason = getString(inactiveReason(enabled, readiness, cards) ?: return null)
    return if (step == null) reason else getString(R.string.setup_progress, reason, step)
}

/**
 * What the toggle does for a user who sees [duty] at [now], or null while it has nothing to toggle: stop or allow work
 * calls, and from a break or overtime back to the working hours. Where the working hours do not apply, as without a
 * plan change or under an exception without an end, it is named by its outcome or as switching back.
 */
fun toggleAction(config: Config, duty: Duty, now: LocalDateTime): Int? = when (duty) {
    Duty.INACTIVE -> null
    Duty.WORK -> R.string.calls_stop
    Duty.OFF -> R.string.calls_allow
    Duty.BREAK, Duty.OVERTIME -> when {
        config.untilSwitchedBack(now) -> R.string.calls_switch_back
        config.hours.plan.nextChangeAfter(now) == null -> if (duty == Duty.BREAK) R.string.calls_allow else R.string.calls_stop
        else -> R.string.calls_back
    }
}

fun dutyIcon(duty: Duty) = when {
    duty == Duty.INACTIVE -> R.drawable.ic_not_screening
    duty.ringing -> R.drawable.ic_ringing
    else -> R.drawable.ic_rejecting
}

/** The extra of an intent that opens Padla where the roles of the SIM cards with these subscription IDs are chosen. */
const val EXTRA_SIMS = "io.github.lechaosx.padla.extra.SIMS"

/** The extra of an intent that opens Padla on the caller rules. */
const val EXTRA_RULES = "io.github.lechaosx.padla.extra.RULES"

/** The extra of an intent that opens Padla on the main screen. */
const val EXTRA_HOME = "io.github.lechaosx.padla.extra.HOME"

fun Context.openPadla(): PendingIntent =
    PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)

/**
 * Shows the global state, and until when work calls keep ringing or being rejected as of [now], as an ongoing
 * notification while Padla is active, or what keeps it from screening calls with the [step] of first setup it is, which
 * lasts [untilSwitchedBack] when an exception without an end decides it. It offers the toggle by its [action] while Padla can screen calls.
 */
fun Context.showStatus(state: GlobalState, fateUntil: LocalDateTime?, untilSwitchedBack: Boolean, action: Int?, now: LocalDateTime, readiness: Readiness, cards: SimCards, step: Int?) {
    val ready = readiness == Readiness.READY
    val notifications = getSystemService(NotificationManager::class.java)
    if (state.duty == Duty.INACTIVE) {
        notifications.cancel(STATUS_ID)
        return
    }
    val notification = Notification.Builder(this, STATUS_CHANNEL)
        .setContentIntent(openPadla())
        .setOngoing(true)
        .setShowWhen(false)
        .setCategory(Notification.CATEGORY_STATUS)
    if (!ready) {
        notification
            .setSmallIcon(dutyIcon(Duty.INACTIVE))
            .setContentTitle(getString(R.string.status_inactive))
            .setContentText(getString(inactiveConsequence(enabled = true)))
            .setStyle(Notification.BigTextStyle().bigText("${getString(inactiveConsequence(enabled = true))}\n${resources.inactiveText(true, readiness, cards, step)}"))
    } else {
        val ringing = state.duty.ringing
        notification
            .setSmallIcon(dutyIcon(state.duty))
            .setContentTitle(getString(dutyName(state.duty)))
            .setContentText(
                if (untilSwitchedBack) {
                    getString(if (ringing) R.string.notification_ringing_switch else R.string.notification_rejected_switch)
                } else if (fateUntil == null) {
                    getString(if (ringing) R.string.notification_ringing else R.string.notification_rejected)
                } else {
                    getString(if (ringing) R.string.notification_ringing_until else R.string.notification_rejected_until, moment(fateUntil, now, end = true))
                },
            )
    }
    if (ready && action != null) {
        notification.addAction(
            Notification.Action.Builder(Icon.createWithResource(this, dutyIcon(state.duty)), getString(action), RefreshReceiver.toggle(this, state.duty))
                .setAuthenticationRequired(true)
                .build(),
        )
    }
    notifications.notify(STATUS_ID, notification.build())
}

/**
 * Lists the rejected calls of the [summary], newest first, with their times as of [now], and says how many rang as Padla
 * could not screen them; without a rejected call, it says only that.
 */
fun Context.showSummary(summary: Summary, now: LocalDateTime) {
    val (calls, unscreened) = summary
    val notifications = getSystemService(NotificationManager::class.java)
    val rang = unscreened.size.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.summary_unscreened, it, it) }
    val lines = calls.map {
        val caller = it.name ?: it.number.ifEmpty { getString(R.string.number_withheld) }
        "$caller · ${moment(LocalDateTime.ofInstant(Instant.ofEpochMilli(it.at), ZoneId.systemDefault()), now)}"
    }
    val notification = Notification.Builder(this, SUMMARY_CHANNEL)
        .setSmallIcon(R.drawable.ic_ringing)
        // The time it was posted dates the times of its calls, which name no day on that day.
        .setShowWhen(true)
        .setWhen(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        .setContentIntent(openPadla())
        .setAutoCancel(true)
    if (calls.isEmpty()) {
        notification.setContentTitle(rang)
    } else {
        notification
            .setContentTitle(resources.getQuantityString(R.plurals.summary_title, calls.size, calls.size))
            .setContentText(listOfNotNull(rang, lines.joinToString()).joinToString(" · "))
            // Above the calls, as the expanded notification shows only its first few lines.
            .setStyle(Notification.InboxStyle().also { style -> (listOfNotNull(rang) + lines).forEach(style::addLine) })
    }
    // Each summary lists other calls, so a new one must not replace one still unread.
    notifications.notify((calls.map { it.at } + unscreened).max().toString(), SUMMARY_ID, notification.build())
}

/** Opens Padla where the one of the [problems] is fixed, or on the main screen for several, where each section shows its own. */
private fun Context.attentionIntent(problems: List<Problem>): Intent {
    val intent = Intent(this, MainActivity::class.java)
        // An open Padla receives the intent rather than only coming to the front as it was left; screens started above it,
        // such as the contact picker, close.
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    when (val problem = problems.singleOrNull()) {
        is Problem.NewSims -> intent.putExtra(EXTRA_SIMS, problem.sims.map { it.subId }.toIntArray())
        is Problem.LostCallers -> intent.putExtra(EXTRA_RULES, true)
        null -> intent.putExtra(EXTRA_HOME, true)
    }
    return intent
}

/** Names the [callers] within a sentence. */
internal fun Context.mention(callers: Callers): String = when (callers) {
    is Callers.Contact -> callers.name
    is Callers.Label -> getString(R.string.by_label, callers.title)
    is Callers.Number -> callers.number
    Callers.Contacts -> getString(R.string.by_contacts)
    Callers.Unknown -> getString(R.string.by_unknown)
}

/** What is wrong by the [problem]. */
private fun Context.problemTitle(problem: Problem): String = when (problem) {
    is Problem.NewSims -> resources.getQuantityString(R.plurals.new_sims_title, problem.sims.size)
    is Problem.LostCallers -> getString(R.string.lost_callers_title)
}

/** What the [problem] means for calls, or the cards it is about. */
private fun Context.problemText(problem: Problem): String = when (problem) {
    // The number last, so that it is what a short line cuts off.
    is Problem.NewSims -> problem.sims.joinToString { sim -> sim.number?.let { getString(R.string.sim_name_number, simName(sim, null), it) } ?: simName(sim, null) }
    is Problem.LostCallers -> getString(R.string.lost_callers_text, problem.callers.joinToString { mention(it) }).replaceFirstChar { it.titlecase() }
}

/**
 * Says what needs attention in one notification, once for each of the [problems], and removes it once none remains.
 * Each refresh posts it again, so it returns after the user dismissed it while a problem remains.
 */
fun Context.showAttention(problems: List<Problem>) {
    val notifications = getSystemService(NotificationManager::class.java)
    if (problems.isEmpty()) {
        notifications.cancel(ATTENTION_ID)
        return
    }
    val one = problems.singleOrNull()
    val notification = NotificationCompat.Builder(this, ATTENTION_CHANNEL)
        .setSmallIcon(R.drawable.ic_warning)
        .setContentTitle(if (one != null) problemTitle(one) else getString(R.string.attention_title))
        .setContentText(if (one != null) problemText(one) else problems.joinToString(" · ") { problemTitle(it) })
        .setStyle(
            if (one != null) {
                NotificationCompat.BigTextStyle().bigText(problemText(one))
            } else {
                NotificationCompat.InboxStyle().also { style -> problems.forEach { style.addLine(problemTitle(it)) } }
            },
        )
        // Each refresh posts it again, which must not alert again while it is shown.
        .setOnlyAlertOnce(true)
        // Its own request code and the current extras, as a pending intent that differs from another only in its extras is the same one.
        .setContentIntent(PendingIntent.getActivity(this, ATTENTION_ID, attentionIntent(problems), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    notifications.notify(ATTENTION_ID, notification.build())
}
