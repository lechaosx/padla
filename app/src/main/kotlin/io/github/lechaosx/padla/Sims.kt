package io.github.lechaosx.padla

import android.Manifest.permission.READ_PHONE_STATE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.telephony.SubscriptionManager

data class Sim(val subId: Int, val label: String)

fun Context.activeSims(): List<Sim> {
    if (checkSelfPermission(READ_PHONE_STATE) != PERMISSION_GRANTED) return emptyList()
    return getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList.orEmpty()
        .map { Sim(it.subscriptionId, getString(R.string.sim_label, it.simSlotIndex + 1, it.displayName)) }
}
