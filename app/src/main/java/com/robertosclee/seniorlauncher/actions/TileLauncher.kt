package com.robertosclee.seniorlauncher.actions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.background.Events
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.ui.WebPageActivity

/** Starts whatever a tile stands for. Returns an error text to show, or null on success. */
object TileLauncher {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    private const val MIME_WA_CALL = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
    private const val MIME_WA_VIDEO = "vnd.android.cursor.item/vnd.com.whatsapp.video.call"
    private const val MIME_WA_PROFILE = "vnd.android.cursor.item/vnd.com.whatsapp.profile"

    fun launch(context: Context, tile: Tile, s: Strings): String? = when (tile.type) {
        TileType.APP -> launchApp(context, tile.packageName, s)
        TileType.WEB -> {
            val url = tile.url?.trim()?.takeIf { it.isNotEmpty() }
            if (url == null) s.appMissing else start(context, WebPageActivity.intent(context, url, tile.label), s.appMissing)
        }
        TileType.SOS -> {
            // Tell the family first (with location), then call the help number.
            Events.send(context, "sos", mapOf("label" to tile.label), retries = 5)
            if (tile.phoneNumber.isNullOrBlank()) null else phoneCall(context, tile, s)
        }
        TileType.CONTACT -> when (tile.action) {
            ContactAction.PHONE_CALL -> phoneCall(context, tile, s)
            ContactAction.WHATSAPP_CALL -> whatsappData(context, tile, MIME_WA_CALL, s)
            ContactAction.WHATSAPP_VIDEO -> whatsappData(context, tile, MIME_WA_VIDEO, s)
            ContactAction.WHATSAPP_MESSAGE -> whatsappMessage(context, tile, s)
        }
    }

    fun launchApp(context: Context, packageName: String?, s: Strings): String? {
        val intent = packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?: return s.appMissing
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent, s.appMissing)
    }

    private fun phoneCall(context: Context, tile: Tile, s: Strings): String? {
        val number = tile.phoneNumber?.takeIf { it.isNotBlank() } ?: return s.noNumber
        val canCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        // ACTION_CALL dials straight away (one tap = call); ACTION_DIAL is the fallback.
        val intent = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent, s.noNumber)
    }

    /**
     * WhatsApp has no official "start a call" intent. It does add rows to the contacts
     * database for each WhatsApp contact; opening such a row starts the call directly.
     */
    private fun whatsappData(context: Context, tile: Tile, mime: String, s: Strings): String? {
        val waPackage = installedWhatsapp(context) ?: return s.whatsappMissing
        val contactId = tile.contactId ?: return s.notOnWhatsapp
        val dataId = findDataId(context, contactId, mime) ?: return s.notOnWhatsapp
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.withAppendedPath(ContactsContract.Data.CONTENT_URI, dataId.toString()), mime)
            .setPackage(waPackage)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent, s.notOnWhatsapp)
    }

    /**
     * Opens the WhatsApp chat via a wa.me link (WhatsApp's contact-row screen for messages opens
     * and closes without doing anything on current versions). The number comes from WhatsApp's
     * own contact row (always international), else from the tile's phone number.
     */
    private fun whatsappMessage(context: Context, tile: Tile, s: Strings): String? {
        val waPackage = installedWhatsapp(context) ?: return s.whatsappMissing
        val fromJid = tile.contactId?.let { whatsappJid(context, it) }?.substringBefore('@')?.filter { it.isDigit() }
        val digits = fromJid?.takeIf { it.isNotEmpty() } ?: internationalDigits(tile.phoneNumber) ?: return s.noNumber
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
            .setPackage(waPackage)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent, s.notOnWhatsapp)
    }

    /** "+31 6 1234", "0031 6 1234" and Dutch "06 1234" all become "3161234". */
    fun internationalDigits(number: String?): String? {
        val n = number?.trim().orEmpty()
        if (n.isEmpty()) return null
        val digits = n.filter { it.isDigit() }
        return when {
            n.startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> "31" + digits.drop(1)
            else -> digits
        }.takeIf { it.isNotEmpty() }
    }

    /** WhatsApp's id for the contact, e.g. "31612345678@s.whatsapp.net". */
    private fun whatsappJid(context: Context, contactId: Long): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data.DATA1),
            "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(contactId.toString(), MIME_WA_PROFILE),
            null,
        )?.use { c -> if (c.moveToFirst()) return c.getString(0) }
        return null
    }

    private fun installedWhatsapp(context: Context): String? =
        WHATSAPP_PACKAGES.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    private fun findDataId(context: Context, contactId: Long, mime: String): Long? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID),
            "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(contactId.toString(), mime),
            null,
        )?.use { c -> if (c.moveToFirst()) return c.getLong(0) }
        return null
    }

    private fun start(context: Context, intent: Intent, error: String?): String? = try {
        context.startActivity(intent)
        null
    } catch (e: ActivityNotFoundException) {
        error ?: "Activity not found"
    } catch (e: SecurityException) {
        error ?: "Not allowed"
    }
}
