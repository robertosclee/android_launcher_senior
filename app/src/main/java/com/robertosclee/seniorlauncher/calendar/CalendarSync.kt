package com.robertosclee.seniorlauncher.calendar

import android.accounts.Account
import android.content.ContentResolver
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class SyncResult {
    DONE,

    /** Still busy after [CalendarSync.MAX_WAIT]; Android goes on with it. */
    BUSY,

    /** Android was asked, but does not tell this app how it goes. */
    ASKED,
    OFFLINE,
}

/** Lets Android fetch the calendars and their events from the server (Google, ...) right away. */
object CalendarSync {

    const val MAX_WAIT = 45_000L

    /** How long Android gets to start after it was asked. */
    private const val START_WAIT = 3_000L

    /** How long to wait when the progress is hidden; most syncs are finished by then. */
    private const val BLIND_WAIT = 10_000L

    /** Returns when the phone has the latest events, or after a while when Android doesn't tell. */
    suspend fun sync(context: Context): SyncResult = withContext(Dispatchers.IO) {
        if (!isOnline(context)) return@withContext SyncResult.OFFLINE
        val accounts = runCatching { accounts(context) }.getOrDefault(emptyList())
        request()
        withTimeoutOrNull(MAX_WAIT) { awaitIdle(accounts) } ?: SyncResult.BUSY
    }

    private fun request() {
        val now = Bundle().apply {
            putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true) // also when automatic sync is off
            putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
        }
        // No account = all accounts, so also one that has no calendars on the phone yet.
        runCatching { ContentResolver.requestSync(null, CalendarContract.AUTHORITY, now) }
    }

    private suspend fun awaitIdle(accounts: List<Account>): SyncResult {
        val started = withTimeoutOrNull(START_WAIT) { while (!isBusy(accounts)) delay(100) } != null
        if (!started) {
            delay(BLIND_WAIT - START_WAIT)
            return SyncResult.ASKED
        }
        while (isBusy(accounts)) delay(300)
        return SyncResult.DONE
    }

    /** Since Android 13 this is always false for accounts that this app may not see, such as Google's. */
    private fun isBusy(accounts: List<Account>): Boolean = accounts.any {
        ContentResolver.isSyncActive(it, CalendarContract.AUTHORITY) || ContentResolver.isSyncPending(it, CalendarContract.AUTHORITY)
    }

    /** The accounts of the calendars, without those that are only on the phone. */
    private fun accounts(context: Context): List<Account> {
        if (!CalendarSource.hasPermission(context)) return emptyList()
        return context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.ACCOUNT_TYPE),
            "${CalendarContract.Calendars.ACCOUNT_TYPE} != ?",
            arrayOf(CalendarContract.ACCOUNT_TYPE_LOCAL),
            null,
        )?.use { c ->
            buildSet {
                while (c.moveToNext()) {
                    val name = c.getString(0)
                    val type = c.getString(1)
                    if (!name.isNullOrEmpty() && !type.isNullOrEmpty()) add(Account(name, type))
                }
            }.toList()
        }.orEmpty()
    }

    private fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }
}
