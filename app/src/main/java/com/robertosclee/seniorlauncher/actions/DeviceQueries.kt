package com.robertosclee.seniorlauncher.actions

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class InstalledApp(val label: String, val packageName: String)

data class PickedContact(val contactId: Long, val name: String, val phoneNumber: String?)

data class FavoriteContact(val contactId: Long, val name: String, val phoneNumber: String?, val onWhatsapp: Boolean)

object DeviceQueries {

    fun installedApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun appIcon(context: Context, packageName: String, sizePx: Int): ImageBitmap? = try {
        context.packageManager.getApplicationIcon(packageName)
            .toBitmap(sizePx, sizePx)
            .asImageBitmap()
    } catch (e: Exception) {
        null
    }

    fun contactPhoto(context: Context, contactId: Long): ImageBitmap? = try {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        ContactsContract.Contacts.openContactPhotoInputStream(context.contentResolver, uri, true)
            ?.use { BitmapFactory.decodeStream(it) }
            ?.asImageBitmap()
    } catch (e: Exception) {
        null
    }

    /** The phone's starred ("favourite") contacts, by name. Empty without READ_CONTACTS. */
    fun favoriteContacts(context: Context): List<FavoriteContact> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) return emptyList()
        val cr = context.contentResolver
        val starred = mutableListOf<Pair<Long, String>>()
        cr.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
            "${ContactsContract.Contacts.STARRED} = 1",
            null,
            "${ContactsContract.Contacts.DISPLAY_NAME} COLLATE NOCASE",
        )?.use { c -> while (c.moveToNext()) starred += c.getLong(0) to (c.getString(1) ?: "") }
        return starred.map { (id, name) ->
            var number: String? = null
            cr.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(id.toString()),
                "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
            )?.use { c -> if (c.moveToFirst()) number = c.getString(0) }
            val onWhatsapp = cr.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} LIKE ?",
                arrayOf(id.toString(), "vnd.android.cursor.item/vnd.com.whatsapp%"),
                null,
            )?.use { it.count > 0 } ?: false
            FavoriteContact(id, name, number, onWhatsapp)
        }
    }

    /** Reads name, id and best phone number from a contact picked with ACTION_PICK. */
    fun readPickedContact(context: Context, contactUri: Uri): PickedContact? {
        val cr = context.contentResolver
        var id: Long? = null
        var name = ""
        cr.query(
            contactUri,
            arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            if (c.moveToFirst()) {
                id = c.getLong(0)
                name = c.getString(1) ?: ""
            }
        }
        val contactId = id ?: return null
        var number: String? = null
        cr.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId.toString()),
            "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
        )?.use { c -> if (c.moveToFirst()) number = c.getString(0) }
        return PickedContact(contactId, name, number)
    }
}
