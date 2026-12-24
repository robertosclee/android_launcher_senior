package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** Texts for the photo library and for choosing a photo per contact. */
data class ContactPhotoStrings(
    val title: String,
    val help: String,
    val noContacts: String,
    val fromContacts: String,
    val fromLibrary: String,
    /** %s = name of the contact */
    val photoFor: String,
    val library: String,
    val libraryHelp: String,
    val empty: String,
    val add: String,
    val working: String,
    /** %d = number of photos found on the sheet */
    val sheetFound: String,
    val addSeparately: String,
    val addWhole: String,
    /** %d = number of new photos */
    val added: String,
    val alreadyThere: String,
    val cannotRead: String,
    val remove: String,
    /** %s = names of the contacts */
    val usedBy: String,
    val cannotSave: String,
    val repo: String,
    val repoHelp: String,
    val repoName: String,
    val repoToken: String,
    val repoWrong: String,
    val repoDownload: String,
) {
    companion object {
        fun of(locale: Locale): ContactPhotoStrings = when {
            locale.language == "nl" -> NL
            locale.language != "zh" -> EN
            locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> HANT
            else -> HANS
        }
    }
}

private val EN = ContactPhotoStrings(
    title = "Contact photos",
    help = "Tap a contact to choose its photo: the one from the phone's contacts, or one from the library below. It is also shown for missed calls and on the big call screen.",
    noContacts = "No contacts yet: switch on favourite contacts, or add a contact under Buttons.",
    fromContacts = "From contacts",
    fromLibrary = "From library",
    photoFor = "Photo for %s",
    library = "Photo library",
    libraryHelp = "A picture with several photos on it is cut into separate photos automatically. The photos stay on this phone. Tap a photo to remove it.",
    empty = "No photos yet",
    add = "Add photos",
    working = "Cutting…",
    sheetFound = "%d photos found in this picture",
    addSeparately = "Add separately",
    addWhole = "Add as one photo",
    added = "Photos added: %d",
    alreadyThere = "Already in the library",
    cannotRead = "This picture could not be opened",
    remove = "Remove photo",
    usedBy = "Used for %s. After removing it, the photo from contacts is shown.",
    cannotSave = "The photos could not be saved",
    repo = "Photos from GitHub",
    repoHelp = "New photos in a GitHub repository are downloaded by themselves, a few times a day. Photos you remove there stay on this phone. The button also brings back photos you removed here. For a private repository, make a token on GitHub that can only read the contents of that repository.",
    repoName = "Repository (owner/name)",
    repoToken = "Token",
    repoWrong = "Write it as owner/name",
    repoDownload = "Save and download now",
)

private val NL = ContactPhotoStrings(
    title = "Contactfoto's",
    help = "Tik op een contact om de foto te kiezen: die uit de contacten van de telefoon, of een uit de bibliotheek hieronder. De foto staat ook bij gemiste oproepen en op het grote belscherm.",
    noContacts = "Nog geen contacten: zet favoriete contacten aan, of voeg een contact toe bij Knoppen.",
    fromContacts = "Uit contacten",
    fromLibrary = "Uit bibliotheek",
    photoFor = "Foto voor %s",
    library = "Fotobibliotheek",
    libraryHelp = "Een afbeelding met meerdere foto's wordt automatisch in losse foto's geknipt. De foto's blijven op deze telefoon. Tik op een foto om die te verwijderen.",
    empty = "Nog geen foto's",
    add = "Foto's toevoegen",
    working = "Bezig met knippen…",
    sheetFound = "%d foto's gevonden in deze afbeelding",
    addSeparately = "Los toevoegen",
    addWhole = "Als één foto toevoegen",
    added = "Foto's toegevoegd: %d",
    alreadyThere = "Staat al in de bibliotheek",
    cannotRead = "Deze afbeelding kon niet worden geopend",
    remove = "Foto verwijderen",
    usedBy = "Gebruikt voor %s. Na verwijderen wordt de foto uit de contacten getoond.",
    cannotSave = "De foto's konden niet worden opgeslagen",
    repo = "Foto's van GitHub",
    repoHelp = "Nieuwe foto's in een GitHub-repository worden vanzelf gedownload, een paar keer per dag. Foto's die je daar verwijdert, blijven op deze telefoon. De knop haalt ook foto's terug die je hier hebt verwijderd. Maak voor een privérepository op GitHub een token dat alleen de inhoud van die repository kan lezen.",
    repoName = "Repository (eigenaar/naam)",
    repoToken = "Token",
    repoWrong = "Schrijf het als eigenaar/naam",
    repoDownload = "Opslaan en nu downloaden",
)

private val HANT = ContactPhotoStrings(
    title = "聯絡人相片",
    help = "按聯絡人選擇相片：使用手機通訊錄的相片，或下方相片庫的相片。未接來電和大型來電畫面也會顯示這張相片。",
    noContacts = "尚未有聯絡人：請開啟常用聯絡人，或在「按鈕」中加入聯絡人。",
    fromContacts = "通訊錄相片",
    fromLibrary = "相片庫相片",
    photoFor = "%s 的相片",
    library = "相片庫",
    libraryHelp = "如一張圖片內有多張相片，會自動裁切成獨立相片。相片只保存在這部手機。按相片可將其移除。",
    empty = "尚未有相片",
    add = "加入相片",
    working = "正在裁切…",
    sheetFound = "在這張圖片中找到 %d 張相片",
    addSeparately = "分開加入",
    addWhole = "作為一張相片加入",
    added = "已加入相片：%d",
    alreadyThere = "相片庫已有此相片",
    cannotRead = "無法開啟這張圖片",
    remove = "移除相片",
    usedBy = "用於 %s。移除後會顯示通訊錄的相片。",
    cannotSave = "無法儲存相片",
    repo = "GitHub 相片",
    repoHelp = "GitHub 儲存庫中的新相片會自動下載，每天數次。在該處移除的相片會保留在這部手機。按鈕亦會取回你在這裡移除的相片。如屬私人儲存庫，請在 GitHub 建立只可讀取該儲存庫內容的權杖。",
    repoName = "儲存庫 (擁有者/名稱)",
    repoToken = "權杖",
    repoWrong = "請以「擁有者/名稱」格式輸入",
    repoDownload = "儲存並立即下載",
)

private val HANS = ContactPhotoStrings(
    title = "联系人照片",
    help = "点按联系人选择照片：使用手机通讯录的照片，或下方照片库的照片。未接来电和大型来电画面也会显示这张照片。",
    noContacts = "尚未有联系人：请开启常用联系人，或在“按钮”中添加联系人。",
    fromContacts = "通讯录照片",
    fromLibrary = "照片库照片",
    photoFor = "%s 的照片",
    library = "照片库",
    libraryHelp = "如一张图片内有多张照片，会自动裁切成独立照片。照片只保存在这部手机。点按照片可将其移除。",
    empty = "尚未有照片",
    add = "添加照片",
    working = "正在裁切…",
    sheetFound = "在这张图片中找到 %d 张照片",
    addSeparately = "分开添加",
    addWhole = "作为一张照片添加",
    added = "已添加照片：%d",
    alreadyThere = "照片库已有此照片",
    cannotRead = "无法打开这张图片",
    remove = "移除照片",
    usedBy = "用于 %s。移除后会显示通讯录的照片。",
    cannotSave = "无法保存照片",
    repo = "GitHub 照片",
    repoHelp = "GitHub 仓库中的新照片会自动下载，每天数次。在该处移除的照片会保留在这部手机。按钮也会取回你在这里移除的照片。如属私有仓库，请在 GitHub 创建只能读取该仓库内容的令牌。",
    repoName = "仓库 (所有者/名称)",
    repoToken = "令牌",
    repoWrong = "请以“所有者/名称”格式输入",
    repoDownload = "保存并立即下载",
)
