package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** Texts for changed events in the agenda (%s = the old value) and for refreshing the calendars. */
data class CalendarStrings(
    val recentlyChanged: String,
    val isNew: String,
    val cancelled: String,
    val time: String,
    val title: String,
    val place: String,
    val placeAdded: String,
    val description: String,
    val repeat: String,
    val repeats: String,
    val refresh: String,
    val refreshing: String,
    /** %s = the time. */
    val refreshed: String,
    /** %s = the time. */
    val refreshAsked: String,
    val refreshBusy: String,
    val refreshOffline: String,
    val noCalendars: String,
) {
    companion object {
        fun of(locale: Locale): CalendarStrings = when {
            locale.language == "nl" -> NL
            locale.language != "zh" -> EN
            locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> HANT
            else -> HANS
        }
    }
}

private val EN = CalendarStrings(
    recentlyChanged = "Recently changed",
    isNew = "New",
    cancelled = "Cancelled",
    time = "Time changed, was: %s",
    title = "Name changed, was: %s",
    place = "Place changed, was: %s",
    placeAdded = "Place added",
    description = "Description changed",
    repeat = "Repeats differently",
    repeats = "Repeats",
    refresh = "Refresh",
    refreshing = "Refreshing…",
    refreshed = "Refreshed at %s",
    refreshAsked = "Checked at %s. Changes appear by themselves.",
    refreshBusy = "Still refreshing. New appointments appear by themselves.",
    refreshOffline = "No internet. This is what the phone already had.",
    noCalendars = "No calendars on this phone",
)

private val NL = CalendarStrings(
    recentlyChanged = "Pas gewijzigd",
    isNew = "Nieuw",
    cancelled = "Vervallen",
    time = "Tijd gewijzigd, was: %s",
    title = "Naam gewijzigd, was: %s",
    place = "Plaats gewijzigd, was: %s",
    placeAdded = "Plaats toegevoegd",
    description = "Beschrijving gewijzigd",
    repeat = "Herhaling gewijzigd",
    repeats = "Herhaalt",
    refresh = "Vernieuwen",
    refreshing = "Bezig met vernieuwen…",
    refreshed = "Vernieuwd om %s",
    refreshAsked = "Gecontroleerd om %s. Wijzigingen verschijnen vanzelf.",
    refreshBusy = "Nog bezig met vernieuwen. Nieuwe afspraken verschijnen vanzelf.",
    refreshOffline = "Geen internet. Dit is wat de telefoon al had.",
    noCalendars = "Geen agenda's op deze telefoon",
)

private val HANT = CalendarStrings(
    recentlyChanged = "最近更改",
    isNew = "新增",
    cancelled = "已取消",
    time = "時間已更改，原本是：%s",
    title = "名稱已更改，原本是：%s",
    place = "地點已更改，原本是：%s",
    placeAdded = "已加入地點",
    description = "說明已更改",
    repeat = "重複方式已更改",
    repeats = "重複",
    refresh = "重新整理",
    refreshing = "正在重新整理…",
    refreshed = "已於 %s 重新整理",
    refreshAsked = "已於 %s 檢查，更改會自動出現。",
    refreshBusy = "仍在重新整理，新的約會會自動出現。",
    refreshOffline = "沒有網絡，這是手機原有的內容。",
    noCalendars = "這部手機沒有日曆",
)

private val HANS = CalendarStrings(
    recentlyChanged = "最近更改",
    isNew = "新增",
    cancelled = "已取消",
    time = "时间已更改，原来是：%s",
    title = "名称已更改，原来是：%s",
    place = "地点已更改，原来是：%s",
    placeAdded = "已添加地点",
    description = "说明已更改",
    repeat = "重复方式已更改",
    repeats = "重复",
    refresh = "刷新",
    refreshing = "正在刷新…",
    refreshed = "已于 %s 刷新",
    refreshAsked = "已于 %s 检查，更改会自动出现。",
    refreshBusy = "仍在刷新，新的约会会自动出现。",
    refreshOffline = "没有网络，这是手机原有的内容。",
    noCalendars = "这部手机没有日历",
)
