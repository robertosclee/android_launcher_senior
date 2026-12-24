package com.robertosclee.seniorlauncher.i18n

import com.robertosclee.seniorlauncher.photos.AlbumError
import java.util.Locale

/** Texts for the shared Google Photos albums in the slideshow. */
data class SharedAlbumStrings(
    val title: String,
    val help: String,
    val link: String,
    val add: String,
    val wrongLink: String,
    val refresh: String,
    val reading: String,
    val waiting: String,
    /** %d = number of photos */
    val count: String,
    val preferRecent: String,
    val noInternet: String,
    val notShared: String,
    val consent: String,
    val notUnderstood: String,
) {
    fun error(error: AlbumError): String = when (error) {
        AlbumError.NO_INTERNET -> noInternet
        AlbumError.NOT_SHARED -> notShared
        AlbumError.CONSENT -> consent
        AlbumError.NOT_UNDERSTOOD -> notUnderstood
    }

    companion object {
        fun of(locale: Locale): SharedAlbumStrings = when {
            locale.language == "nl" -> NL
            locale.language != "zh" -> EN
            locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> HANT
            else -> HANS
        }
    }
}

private val EN = SharedAlbumStrings(
    title = "Shared Google Photos albums",
    help = "In Google Photos, open the album, choose Share and then Create link, and paste the link here. Anyone who has the link can see the album. Photos are downloaded on Wi-Fi only.",
    link = "Link of the album",
    add = "Add album",
    wrongLink = "This is not a link of a Google Photos album",
    refresh = "Read the albums now",
    reading = "Reading…",
    waiting = "Not read yet, waiting for Wi-Fi",
    count = "%d photos",
    preferRecent = "Show recently added more often",
    noInternet = "Could not reach Google Photos",
    notShared = "Google does not show this album. Is its link still switched on?",
    consent = "Google asks for cookie consent instead of showing the album",
    notUnderstood = "The photos were not found on the page of this album",
)

private val NL = SharedAlbumStrings(
    title = "Gedeelde Google Foto's-albums",
    help = "Open het album in Google Foto's, kies Delen en dan Link maken, en plak de link hier. Iedereen die de link heeft, kan het album zien. Foto's worden alleen via wifi gedownload.",
    link = "Link van het album",
    add = "Album toevoegen",
    wrongLink = "Dit is geen link van een Google Foto's-album",
    refresh = "Albums nu lezen",
    reading = "Bezig met lezen…",
    waiting = "Nog niet gelezen, wacht op wifi",
    count = "%d foto's",
    preferRecent = "Pas toegevoegde foto's vaker tonen",
    noInternet = "Google Foto's was niet bereikbaar",
    notShared = "Google toont dit album niet. Staat de link nog aan?",
    consent = "Google vraagt om cookietoestemming in plaats van het album te tonen",
    notUnderstood = "Er zijn geen foto's gevonden op de pagina van dit album",
)

private val HANT = SharedAlbumStrings(
    title = "Google 相簿共享相簿",
    help = "在 Google 相簿開啟相簿，選「分享」再選「建立連結」，然後把連結貼到這裡。任何有連結的人都能看到這本相簿。只會用 Wi-Fi 下載相片。",
    link = "相簿連結",
    add = "加入相簿",
    wrongLink = "這不是 Google 相簿的連結",
    refresh = "立即讀取相簿",
    reading = "讀取中…",
    waiting = "尚未讀取，等待 Wi-Fi",
    count = "%d 張相片",
    preferRecent = "較常顯示最近加入的相片",
    noInternet = "無法連接 Google 相簿",
    notShared = "Google 沒有顯示這本相簿。連結仍然開啟嗎？",
    consent = "Google 要求同意 Cookie，沒有顯示相簿",
    notUnderstood = "在這本相簿的網頁上找不到相片",
)

private val HANS = SharedAlbumStrings(
    title = "Google 相册共享影集",
    help = "在 Google 相册中打开影集，选择“分享”再选择“创建链接”，然后把链接粘贴到这里。任何有链接的人都能看到这个影集。只会用 Wi-Fi 下载照片。",
    link = "影集链接",
    add = "添加影集",
    wrongLink = "这不是 Google 相册影集的链接",
    refresh = "立即读取影集",
    reading = "读取中…",
    waiting = "尚未读取，等待 Wi-Fi",
    count = "%d 张照片",
    preferRecent = "更常显示最近添加的照片",
    noInternet = "无法连接 Google 相册",
    notShared = "Google 没有显示这个影集。链接仍然开启吗？",
    consent = "Google 要求同意 Cookie，没有显示影集",
    notUnderstood = "在这个影集的网页上找不到照片",
)
