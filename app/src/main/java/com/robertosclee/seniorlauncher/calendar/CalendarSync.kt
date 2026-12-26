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
    OFFLINE,
}

/** Lets Android fetch the calendars and their events from the server (Google, ...) right away. */
object CalendarSync {

    const val MAX_WAIT = 45_000L

    /** How long Android gets to start after it was asked. */
    private const val START_WAIT = 3_000L

    /** Returns when the phone has the latest events, as far as it lets us know. */
    suspend fun sync(context: Context): SyncResult = withContext(Dispatchers.IO) {
        val accounts = runCatching { accounts(context) }.getOrDefault(emptyList())
        val online = isOnline(context)
        if (online) request()
        when {
            accounts.isEmpty() -> SyncResult.DONE // only calendars that live on the phone itself
            !online -> SyncResult.OFFLINE
            withTimeoutOrNull(MAX_WAIT) { awaitIdle(accounts) } == null -> SyncResult.BUSY
            else -> SyncResult.DONE
        }
    }

    private fun request() {
        val now = Bundle().apply {
            putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true) // also when automatic sync is off
            putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
        }
        // No account = all accounts, so also one that has no calendars on the phone yet.
        runCatching { ContentResolver.requestSync(null, CalendarContract.AUTHORITY, now) }
    }

    private suspend fun awaitIdle(accounts: List<Account>) {
        withTimeoutOrNull(START_WAIT) { while (!isBusy(accounts)) delay(100) }
        while (isBusy(accounts)) delay(300)
    }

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
