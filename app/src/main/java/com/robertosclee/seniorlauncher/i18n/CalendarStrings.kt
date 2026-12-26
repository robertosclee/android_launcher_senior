package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** Texts for changed events in the agenda. %s = the old value. */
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
)
