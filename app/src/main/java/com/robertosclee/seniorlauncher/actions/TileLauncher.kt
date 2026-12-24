package com.robertosclee.seniorlauncher.actions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.robertosclee.seniorlauncher.calls.WhatsAppCallService
import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.Tile
import com.robertosclee.seniorlauncher.config.TileType
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.sos.SosActivity
import com.robertosclee.seniorlauncher.ui.WebPageActivity

/** Starts whatever a tile stands for. Returns an error text to show, or null on success. */
object TileLauncher {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    private const val MIME_WA_PROFILE = "vnd.android.cursor.item/vnd.com.whatsapp.profile"

    fun launch(context: Context, tile: Tile, s: Strings): String? = when (tile.type) {
        TileType.APP -> launchApp(context, tile.packageName, s)
        TileType.WEB -> {
            val url = tile.url?.trim()?.takeIf { it.isNotEmpty() }
            if (url == null) s.appMissing else start(context, WebPageActivity.intent(context, url, tile.label), s.appMissing)
        }
        TileType.CALENDAR, TileType.LOG -> null // open their own screen inside the launcher (HomeScreen)
        TileType.SOS -> {
            // Alerts the family (location, photos), then calls the help number.
            start(context, SosActivity.intent(context, tile.phoneNumber), s.appMissing)
        }
        TileType.CONTACT -> when (tile.action) {
            ContactAction.PHONE_CALL -> phoneCall(context, tile, s)
            ContactAction.WHATSAPP_CALL -> whatsappCall(context, tile, WhatsAppCallService.Kind.VOICE, s)
            ContactAction.WHATSAPP_VIDEO -> whatsappCall(context, tile, WhatsAppCallService.Kind.VIDEO, s)
            ContactAction.WHATSAPP_MESSAGE -> whatsappMessage(context, tile, s)
        }
    }

    fun launchApp(context: Context, packageName: String?, s: Strings): String? {
        val intent = packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?: return s.appMissing
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent, s.appMissing)
    }

    private fun phoneCall(context: Context, tile: Tile, s: Strings): String? = callNumber(context, tile.phoneNumber, s)

    fun callNumber(context: Context, phoneNumber: String?, s: Strings): String? {
        val number = phoneNumber?.takeIf { it.isNotBlank() } ?: return s.noNumber
        val canCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        // ACTION_CALL dials straight away (one tap = call); ACTION_DIAL is the fallback.
        val intent = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent, s.noNumber)
    }

    /**
     * WhatsApp (2.26+) ignores the contacts-database "call" intent. So: open the chat and let the
     * accessibility helper press the call / video button. Without the helper the chat still
     * opens and a hint says how to turn the helper on.
     */
    private fun whatsappCall(context: Context, tile: Tile, kind: WhatsAppCallService.Kind, s: Strings): String? {
        val helper = WhatsAppCallService.isEnabled(context)
        if (helper) WhatsAppCallService.request(kind)
        val error = whatsappMessage(context, tile, s)
        return error ?: if (helper) null else s.callHelperOff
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
    internal fun whatsappJid(context: Context, contactId: Long): String? {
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

    internal fun installedWhatsapp(context: Context): String? =
        WHATSAPP_PACKAGES.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    private fun start(context: Context, intent: Intent, error: String?): String? = try {
        context.startActivity(intent)
        null
    } catch (e: ActivityNotFoundException) {
        error ?: "Activity not found"
    } catch (e: SecurityException) {
        error ?: "Not allowed"
    }
}
