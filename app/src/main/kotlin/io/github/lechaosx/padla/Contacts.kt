package io.github.lechaosx.padla

import android.Manifest.permission.READ_CONTACTS
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.PhoneLookup

class Contact(val id: Long, val name: String)

/** The contact with [number], null for a withheld number or without access to contacts. */
fun Context.contact(number: String): Contact? {
    if (number.isEmpty() || checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) return null
    val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
    return contentResolver.query(uri, arrayOf(PhoneLookup._ID, PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) Contact(it.getLong(0), it.getString(1)) else null
    }
}

/** The titles of the contact labels (groups) that the contact with [contactId] belongs to in any of its accounts. */
fun Context.labels(contactId: Long): Set<String> {
    val groups = contentResolver.query(
        Data.CONTENT_URI,
        arrayOf(GroupMembership.GROUP_ROW_ID),
        "${Data.CONTACT_ID} = ? AND ${Data.MIMETYPE} = ?",
        arrayOf(contactId.toString(), GroupMembership.CONTENT_ITEM_TYPE),
        null,
    )?.use { buildList { while (it.moveToNext()) add(it.getLong(0)) } }.orEmpty()
    if (groups.isEmpty()) return emptySet()
    return contentResolver.query(Groups.CONTENT_URI, arrayOf(Groups.TITLE), "${Groups._ID} IN (${groups.joinToString()}) AND ${Groups.DELETED} = 0", null, null)
        ?.use { buildSet { while (it.moveToNext()) it.getString(0)?.let(::add) } }.orEmpty()
}
