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
    fun `screening needs access to the contacts as well as to the phone`() {
        shadowOf(context).denyPermissions(READ_CONTACTS)
        shadowOf(context).grantPermissions(READ_PHONE_STATE)

        assertEquals(false, Setup.of(context, emptyList()).access)
        shadowOf(context).grantPermissions(READ_CONTACTS)
        assertEquals(true, Setup.of(context, emptyList()).access)
    }
}
