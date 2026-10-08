package io.github.lechaosx.padla

import android.Manifest.permission.READ_CONTACTS
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.database.Cursor
import android.net.Uri
import android.telephony.PhoneNumberUtils
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.PhoneLookup

class Contact(val id: Long, val key: String, val name: String)

private fun Context.canReadContacts() = checkSelfPermission(READ_CONTACTS) == PERMISSION_GRANTED

/**
 * The cursor of a query of the contacts, which fails when the provider gives none: screening must not take a contact it
 * could not read for a caller without one.
 */
private fun Cursor?.read(): Cursor = checkNotNull(this) { "The contacts cannot be read" }

/** The contacts with [number]; none for a withheld number or without access to contacts. Fails if they cannot be read. */
fun Context.contactsWith(number: String): List<Contact> {
    if (number.isEmpty() || !canReadContacts()) return emptyList()
    val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
    return contentResolver.query(uri, arrayOf(PhoneLookup._ID, PhoneLookup.LOOKUP_KEY, PhoneLookup.DISPLAY_NAME), null, null, null).read()
        .use { buildList { while (it.moveToNext()) add(Contact(it.getLong(0), it.getString(1).orEmpty(), it.getString(2).orEmpty())) } }
        .distinctBy { it.id }
}

/**
 * The contact with the lookup [key] now, or null if it is gone or there is no access to contacts; fails if they cannot be
 * read. The provider resolves the key also after the contact is joined with others or split, when its id and its own
 * lookup key change.
 */
fun Context.contact(key: String): Contact? {
    if (!canReadContacts()) return null
    return contentResolver.query(Uri.withAppendedPath(Contacts.CONTENT_LOOKUP_URI, key), arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME), null, null, null).read()
        .use { if (it.moveToFirst()) Contact(it.getLong(0), it.getString(1).orEmpty(), it.getString(2).orEmpty()) else null }
}

/** A phone number of a contact with its [type] as the Contacts app names it, such as Mobile, Work, or a custom label. */
class ContactNumber(val number: String, val type: String)

/** The phone numbers of the contact with [id]. */
fun Context.numbers(id: Long): List<ContactNumber> =
    contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.NUMBER, Phone.TYPE, Phone.LABEL), "${Phone.CONTACT_ID} = ?", arrayOf(id.toString()), null)
        ?.use {
            buildList {
                while (it.moveToNext()) {
                    val number = it.getString(0) ?: continue
                    add(ContactNumber(number, Phone.getTypeLabel(resources, it.getInt(1), it.getString(2)).toString()))
                }
            }
        }
        .orEmpty()
        .distinctBy { PhoneNumberUtils.normalizeNumber(it.number) }

/** The titles of the contact labels (groups) that the contacts with [ids] belong to in any of their accounts. Fails if they cannot be read. */
fun Context.labels(ids: Set<Long>): Set<String> {
    if (ids.isEmpty()) return emptySet()
    val groups = contentResolver.query(
        Data.CONTENT_URI,
        arrayOf(GroupMembership.GROUP_ROW_ID),
        "${Data.CONTACT_ID} IN (${ids.joinToString()}) AND ${Data.MIMETYPE} = ?",
        arrayOf(GroupMembership.CONTENT_ITEM_TYPE),
        null,
    ).read().use { buildSet { while (it.moveToNext()) add(it.getLong(0)) } }
    if (groups.isEmpty()) return emptySet()
    return contentResolver.query(Groups.CONTENT_URI, arrayOf(Groups.TITLE), "${Groups._ID} IN (${groups.joinToString()}) AND ${Groups.DELETED} = 0", null, null).read()
        .use { buildSet { while (it.moveToNext()) it.getString(0)?.let(::add) } }
}

/**
 * The ids now of the contacts of the contact rules among [rules], by lookup key; a contact that is gone has none. A key
 * that one of the [known] contacts still has is theirs, and only the others are looked up.
 */
fun Context.ruleContacts(rules: List<CallerRule>, known: List<Contact>): Map<String, Long> =
    rules.mapNotNull { (it.callers as? Callers.Contact)?.key }.distinct()
        .mapNotNull { key -> (known.find { it.key == key } ?: contact(key))?.let { key to it.id } }
        .toMap()

/** Who calls from a number that the contacts with [ids] have, whose labels are [labels], for contact rules whose contacts have [ruleContacts] ids. */
fun caller(ids: Set<Long>, labels: Set<String>, ruleContacts: Map<String, Long>) =
    Caller(known = ids.isNotEmpty(), contacts = ruleContacts.filterValues { it in ids }.keys, labels = labels)
