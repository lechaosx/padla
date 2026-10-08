package io.github.lechaosx.padla

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Icon
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private const val STATUS_CHANNEL = "status"
private const val SUMMARY_CHANNEL = "summary"
private const val SIMS_CHANNEL = "sims"
private const val STATUS_ID = 1
private const val SUMMARY_ID = 2
private const val NEW_SIMS_ID = 3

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

/** Opens Padla where the user chooses the roles of the [sims]. */
fun Context.newSimsIntent(sims: List<Sim>): Intent = Intent(this, MainActivity::class.java)
    .putExtra(EXTRA_SIMS, sims.map { it.subId }.toIntArray())
    // An open Padla receives the intent rather than only coming to the front as it was left; screens started above it,
    // such as the contact picker, close.
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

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
    notifications.createNotificationChannel(
        NotificationChannel(STATUS_CHANNEL, getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW),
    )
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

/** Lists rejected [calls], newest first, with their times as of [now]. */
fun Context.showSummary(calls: List<ScreenedCall>, now: LocalDateTime) {
    val notifications = getSystemService(NotificationManager::class.java)
    notifications.createNotificationChannel(
        NotificationChannel(SUMMARY_CHANNEL, getString(R.string.channel_summary), NotificationManager.IMPORTANCE_DEFAULT),
    )
    val lines = calls.map {
        val caller = it.name ?: it.number.ifEmpty { getString(R.string.number_withheld) }
        "$caller · ${moment(LocalDateTime.ofInstant(Instant.ofEpochMilli(it.at), ZoneId.systemDefault()), now)}"
    }
    val notification = Notification.Builder(this, SUMMARY_CHANNEL)
        .setSmallIcon(R.drawable.ic_ringing)
        // The time it was posted dates the times of its calls, which name no day on that day.
        .setShowWhen(true)
        .setWhen(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        .setContentTitle(resources.getQuantityString(R.plurals.summary_title, calls.size, calls.size))
        .setContentText(lines.joinToString())
        .setStyle(Notification.InboxStyle().also { style -> lines.forEach(style::addLine) })
        .setContentIntent(openPadla())
        .setAutoCancel(true)
        .build()
    // Each summary lists other calls, so a new one must not replace one still unread.
    notifications.notify(calls.first().at.toString(), SUMMARY_ID, notification)
}

/** Asks for the role of the [sims] that have none; returns whether the user can see the notification. */
fun Context.showNewSims(sims: List<Sim>): Boolean {
    val notifications = getSystemService(NotificationManager::class.java)
    notifications.createNotificationChannel(
        NotificationChannel(SIMS_CHANNEL, getString(R.string.channel_sims), NotificationManager.IMPORTANCE_DEFAULT),
    )
    if (!notifications.areNotificationsEnabled() || notifications.getNotificationChannel(SIMS_CHANNEL).importance == NotificationManager.IMPORTANCE_NONE) {
        return false
    }
    val notification = Notification.Builder(this, SIMS_CHANNEL)
        .setSmallIcon(R.drawable.ic_sim_new)
        .setContentTitle(resources.getQuantityString(R.plurals.new_sims_title, sims.size))
        // The number last, so that it is what a short line cuts off.
        .setContentText(sims.joinToString { sim -> sim.number?.let { getString(R.string.sim_name_number, simName(sim, null), it) } ?: simName(sim, null) })
        // Its own request code and the current extras, as a pending intent that differs from another only in its extras is the same one.
        .setContentIntent(PendingIntent.getActivity(this, NEW_SIMS_ID, newSimsIntent(sims), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setAutoCancel(true)
        .build()
    notifications.notify(NEW_SIMS_ID, notification)
    return true
}

fun Context.cancelNewSims() = getSystemService(NotificationManager::class.java).cancel(NEW_SIMS_ID)
