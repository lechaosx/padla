package io.github.lechaosx.padla

import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric.setupContentProvider
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config as Robolectric

/** A Contacts provider that answers every query with no cursor, as one that failed does, or with an empty one. */
class FailingContacts : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? =
        if (empty) MatrixCursor(projection ?: emptyArray()) else null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        var empty = false
    }
}

/** A Contacts provider whose one contact, Jana, is in the work profile, so that only the lookups across profiles find her. */
class WorkContacts : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor =
        MatrixCursor(projection ?: emptyArray()).apply {
            if (uri.toString().startsWith(ContactsContract.PhoneLookup.ENTERPRISE_CONTENT_FILTER_URI.toString())) {
                // The provider gives work contacts ids and lookup keys of their own, apart from the personal ones.
                val row = mapOf(ContactsContract.PhoneLookup._ID to 1_000_000_001L, ContactsContract.PhoneLookup.LOOKUP_KEY to "c-jana", ContactsContract.PhoneLookup.DISPLAY_NAME to "Jana")
                addRow(projection.orEmpty().map { row[it] })
            }
        }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}

/** A Contacts provider with one contact, Jana, and her two numbers, or no cursor for them while [numbersFail]. */
class JanaContacts : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? =
        if (uri == ContactsContract.CommonDataKinds.Phone.CONTENT_URI && numbersFail) null else MatrixCursor(projection ?: emptyArray()).apply {
            val rows = when {
                uri.toString().startsWith(ContactsContract.Contacts.CONTENT_LOOKUP_URI.toString()) ->
                    listOf(mapOf(ContactsContract.Contacts._ID to 7L, ContactsContract.Contacts.LOOKUP_KEY to "jana", ContactsContract.Contacts.DISPLAY_NAME to "Jana"))
                uri == ContactsContract.CommonDataKinds.Phone.CONTENT_URI && args?.toList() == listOf("7") -> listOf("777 000 111", "+420 608 000 222").map {
                    mapOf(ContactsContract.CommonDataKinds.Phone.NUMBER to it, ContactsContract.CommonDataKinds.Phone.TYPE to ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                }
                else -> emptyList()
            }
            rows.forEach { row -> addRow(projection.orEmpty().map { row[it] }) }
        }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        var numbersFail = false
    }
}

@RunWith(RobolectricTestRunner::class)
// SDK 36 needs JDK internals that the test JVM does not open.
@Robolectric(sdk = [35])
class ContactsTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun contacts() {
        shadowOf(context).grantPermissions(READ_CONTACTS)
        setupContentProvider(FailingContacts::class.java, ContactsContract.AUTHORITY)
    }

    @Test
    fun `contacts that cannot be read fail the lookup, so that screening lets the call ring`() {
        FailingContacts.empty = false

        assertThrows(IllegalStateException::class.java) { context.contactsWith("+420 777 000 111") }
        assertThrows(IllegalStateException::class.java) { context.labels(setOf(1L)) }
        assertThrows(IllegalStateException::class.java) { context.contact("jana") }
    }

    @Test
    fun `no such contact is no contact`() {
        FailingContacts.empty = true

        assertEquals(emptyList<Contact>(), context.contactsWith("+420 777 000 111").toList())
        assertEquals(emptySet<String>(), context.labels(setOf(1L)))
        assertEquals(null, context.contact("jana"))
    }

    @Test
    fun `a contact in the work profile is a contact`() {
        setupContentProvider(WorkContacts::class.java, ContactsContract.AUTHORITY)

        assertEquals(listOf("Jana"), context.contactsWith("+420 777 000 111").map { it.name })
    }

    @Test
    fun `a rule stores its contact's numbers as they are now`() {
        setupContentProvider(JanaContacts::class.java, ContactsContract.AUTHORITY)

        assertEquals(Callers.Contact("jana", "Jana", listOf("777 000 111", "+420 608 000 222")), context.stored(Callers.Contact("jana", "Jana", listOf("+420602000333"))))
    }

    @Test
    fun `a rule keeps its contact's last known numbers while the contact cannot be read`() {
        FailingContacts.empty = false
        val jana = Callers.Contact("jana", "Jana", listOf("+420777000111"))

        assertEquals(jana, context.stored(jana))
        FailingContacts.empty = true
        assertEquals(jana, context.stored(jana))
        setupContentProvider(JanaContacts::class.java, ContactsContract.AUTHORITY)
        JanaContacts.numbersFail = true
        assertEquals(jana, context.stored(jana))
        JanaContacts.numbersFail = false
    }

    @Test
    fun `screening needs access to the contacts as well as to the phone`() {
        shadowOf(context).denyPermissions(READ_CONTACTS)
        shadowOf(context).grantPermissions(READ_PHONE_STATE)

        assertEquals(false, Setup.of(context, emptyList()).access)
        shadowOf(context).grantPermissions(READ_CONTACTS)
        assertEquals(true, Setup.of(context, emptyList()).access)
    }
}
