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

/** What keeps Padla from screening calls, in a few words. */
fun readinessName(readiness: Readiness) = when (readiness) {
    Readiness.READY, Readiness.SETUP -> R.string.setup_title
    Readiness.NO_SIM -> R.string.no_sim_short
    Readiness.NO_WORK_SIM -> R.string.choose_sim_roles
}

/** Why no SIM card in the phone is Work or Mixed. */
fun Resources.noWorkSimReason(cards: SimCards): String = when {
    cards.present.isEmpty() -> getString(R.string.sims_none)
    cards.new.isNotEmpty() -> getString(R.string.no_work_sim_new)
    cards.present.size == 1 -> getString(R.string.no_work_sim_personal_one)
    else -> getString(R.string.no_work_sim_personal)
}

fun dutyIcon(duty: Duty) = when {
    duty == Duty.INACTIVE -> R.drawable.ic_not_screening
    duty.ringing -> R.drawable.ic_ringing
    else -> R.drawable.ic_rejecting
}

fun Context.openPadla(): PendingIntent =
    PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)

/**
 * Shows the global state, and until when work calls keep ringing or being rejected as of [now], as an ongoing
 * notification while Padla is active, or what keeps it from screening calls. It offers the toggle while [togglable].
 */
fun Context.showStatus(state: GlobalState, fateUntil: LocalDateTime?, now: LocalDateTime, togglable: Boolean, readiness: Readiness, cards: SimCards) {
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
    if (readiness.withoutWorkSim) {
        notification
            .setSmallIcon(dutyIcon(Duty.INACTIVE))
            .setContentTitle(getString(R.string.status_no_work_sim))
            .setContentText(resources.noWorkSimReason(cards))
    } else if (!ready) {
        notification
            .setSmallIcon(dutyIcon(Duty.INACTIVE))
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(readinessName(readiness)))
    } else {
        val ringing = state.duty.ringing
        notification
            .setSmallIcon(dutyIcon(state.duty))
            .setContentTitle(getString(dutyName(state.duty)))
            .setContentText(
                if (fateUntil == null) {
                    getString(if (ringing) R.string.notification_ringing else R.string.notification_rejected)
                } else {
                    getString(if (ringing) R.string.notification_ringing_until else R.string.notification_rejected_until, moment(fateUntil, now))
                },
            )
    }
    if (ready && togglable) {
        val action = when (state.duty) {
            Duty.WORK -> R.string.override_break
            Duty.OFF -> R.string.override_overtime
            else -> R.string.override_cancel
        }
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
        .setContentText(sims.joinToString { simName(it, null) })
        .setContentIntent(openPadla())
        .setAutoCancel(true)
        .build()
    notifications.notify(NEW_SIMS_ID, notification)
    return true
}

fun Context.cancelNewSims() = getSystemService(NotificationManager::class.java).cancel(NEW_SIMS_ID)
