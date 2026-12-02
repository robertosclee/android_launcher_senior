package com.robertosclee.seniorlauncher.i18n

import com.robertosclee.seniorlauncher.config.ContactAction
import com.robertosclee.seniorlauncher.config.Language
import java.util.Locale

/**
 * All launcher texts, per language. Kept in code (not values-xx/strings.xml) so the
 * language can be chosen in the launcher's settings, independent of the phone's language.
 */
data class Strings(
    val locale: Locale,
    val settings: String,
    val enterPin: String,
    val wrongPin: String,
    val ok: String,
    val cancel: String,
    val save: String,
    val delete: String,
    val back: String,
    val addApp: String,
    val addContact: String,
    val tiles: String,
    val language: String,
    val columns: String,
    val pin: String,
    val label: String,
    val phoneNumber: String,
    val tapAction: String,
    val color: String,
    val phoneCall: String,
    val whatsappCall: String,
    val whatsappVideo: String,
    val whatsappMessage: String,
    val noTilesYet: String,
    val chooseApp: String,
    val editTile: String,
    val whatsappMissing: String,
    val notOnWhatsapp: String,
    val noNumber: String,
    val appMissing: String,
    val setAsHome: String,
    val copyConfig: String,
    val pasteConfig: String,
    val configCopied: String,
    val configImported: String,
    val configInvalid: String,
) {
    fun action(a: ContactAction): String = when (a) {
        ContactAction.PHONE_CALL -> phoneCall
        ContactAction.WHATSAPP_CALL -> whatsappCall
        ContactAction.WHATSAPP_VIDEO -> whatsappVideo
        ContactAction.WHATSAPP_MESSAGE -> whatsappMessage
    }

    companion object {
        fun forLanguage(language: Language): Strings = when (language) {
            Language.EN -> EN
            Language.NL -> NL
            Language.ZH_HANS -> ZH_HANS
            Language.ZH_HANT -> ZH_HANT
        }

        fun languageName(language: Language): String = when (language) {
            Language.EN -> "English"
            Language.NL -> "Nederlands"
            Language.ZH_HANS -> "简体中文"
            Language.ZH_HANT -> "繁體中文"
        }
    }
}

private val EN = Strings(
    locale = Locale.ENGLISH,
    settings = "Settings",
    enterPin = "Enter PIN",
    wrongPin = "Wrong PIN",
    ok = "OK",
    cancel = "Cancel",
    save = "Save",
    delete = "Delete",
    back = "Back",
    addApp = "Add app",
    addContact = "Add contact",
    tiles = "Buttons",
    language = "Language",
    columns = "Buttons per row",
    pin = "Settings PIN",
    label = "Name on button",
    phoneNumber = "Phone number (+31…)",
    tapAction = "When tapped",
    color = "Colour",
    phoneCall = "Phone call",
    whatsappCall = "WhatsApp call",
    whatsappVideo = "WhatsApp video",
    whatsappMessage = "WhatsApp message",
    noTilesYet = "No buttons yet.\nHold the clock for 3 seconds to open settings.",
    chooseApp = "Choose an app",
    editTile = "Edit button",
    whatsappMissing = "WhatsApp is not installed",
    notOnWhatsapp = "This contact is not on WhatsApp",
    noNumber = "No phone number",
    appMissing = "This app is not installed",
    setAsHome = "Make this the home screen",
    copyConfig = "Copy settings (JSON)",
    pasteConfig = "Paste settings (JSON)",
    configCopied = "Settings copied to clipboard",
    configImported = "Settings imported",
    configInvalid = "Clipboard does not contain valid settings",
)

private val NL = EN.copy(
    locale = Locale("nl", "NL"),
    settings = "Instellingen",
    enterPin = "Voer pincode in",
    wrongPin = "Verkeerde pincode",
    cancel = "Annuleren",
    save = "Opslaan",
    delete = "Verwijderen",
    back = "Terug",
    addApp = "App toevoegen",
    addContact = "Contact toevoegen",
    tiles = "Knoppen",
    language = "Taal",
    columns = "Knoppen per rij",
    pin = "Pincode instellingen",
    label = "Naam op knop",
    phoneNumber = "Telefoonnummer (+31…)",
    tapAction = "Bij aantikken",
    color = "Kleur",
    phoneCall = "Bellen",
    whatsappCall = "WhatsApp bellen",
    whatsappVideo = "WhatsApp video",
    whatsappMessage = "WhatsApp bericht",
    noTilesYet = "Nog geen knoppen.\nHoud de klok 3 seconden vast voor instellingen.",
    chooseApp = "Kies een app",
    editTile = "Knop bewerken",
    whatsappMissing = "WhatsApp is niet geïnstalleerd",
    notOnWhatsapp = "Dit contact heeft geen WhatsApp",
    noNumber = "Geen telefoonnummer",
    appMissing = "Deze app is niet geïnstalleerd",
    setAsHome = "Maak dit het startscherm",
    copyConfig = "Instellingen kopiëren (JSON)",
    pasteConfig = "Instellingen plakken (JSON)",
    configCopied = "Instellingen gekopieerd",
    configImported = "Instellingen geïmporteerd",
    configInvalid = "Klembord bevat geen geldige instellingen",
)

private val ZH_HANT = EN.copy(
    locale = Locale.TRADITIONAL_CHINESE,
    settings = "設定",
    enterPin = "輸入密碼",
    wrongPin = "密碼錯誤",
    ok = "確定",
    cancel = "取消",
    save = "儲存",
    delete = "刪除",
    back = "返回",
    addApp = "加入應用程式",
    addContact = "加入聯絡人",
    tiles = "按鈕",
    language = "語言",
    columns = "每行按鈕數",
    pin = "設定密碼",
    label = "按鈕名稱",
    phoneNumber = "電話號碼 (+31…)",
    tapAction = "按下時",
    color = "顏色",
    phoneCall = "打電話",
    whatsappCall = "WhatsApp 通話",
    whatsappVideo = "WhatsApp 視像",
    whatsappMessage = "WhatsApp 訊息",
    noTilesYet = "尚未有按鈕。\n按住時鐘三秒以開啟設定。",
    chooseApp = "選擇應用程式",
    editTile = "編輯按鈕",
    whatsappMissing = "未安裝 WhatsApp",
    notOnWhatsapp = "此聯絡人沒有 WhatsApp",
    noNumber = "沒有電話號碼",
    appMissing = "未安裝此應用程式",
    setAsHome = "設為主畫面",
    copyConfig = "複製設定 (JSON)",
    pasteConfig = "貼上設定 (JSON)",
    configCopied = "設定已複製",
    configImported = "設定已匯入",
    configInvalid = "剪貼簿內容不是有效的設定",
)

private val ZH_HANS = EN.copy(
    locale = Locale.SIMPLIFIED_CHINESE,
    settings = "设置",
    enterPin = "输入密码",
    wrongPin = "密码错误",
    ok = "确定",
    cancel = "取消",
    save = "保存",
    delete = "删除",
    back = "返回",
    addApp = "添加应用",
    addContact = "添加联系人",
    tiles = "按钮",
    language = "语言",
    columns = "每行按钮数",
    pin = "设置密码",
    label = "按钮名称",
    phoneNumber = "电话号码 (+31…)",
    tapAction = "点击时",
    color = "颜色",
    phoneCall = "打电话",
    whatsappCall = "WhatsApp 通话",
    whatsappVideo = "WhatsApp 视频",
    whatsappMessage = "WhatsApp 消息",
    noTilesYet = "还没有按钮。\n按住时钟三秒打开设置。",
    chooseApp = "选择应用",
    editTile = "编辑按钮",
    whatsappMissing = "未安装 WhatsApp",
    notOnWhatsapp = "此联系人没有 WhatsApp",
    noNumber = "没有电话号码",
    appMissing = "未安装此应用",
    setAsHome = "设为主屏幕",
    copyConfig = "复制设置 (JSON)",
    pasteConfig = "粘贴设置 (JSON)",
    configCopied = "设置已复制",
    configImported = "设置已导入",
    configInvalid = "剪贴板内容不是有效的设置",
)
