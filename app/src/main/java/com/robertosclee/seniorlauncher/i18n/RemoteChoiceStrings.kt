package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** Texts for the settings as JSON and for choosing what the remote settings may change. */
data class RemoteChoiceStrings(
    val jsonTitle: String,
    val jsonHelp: String,
    val show: String,
    val showSecrets: String,
    val title: String,
    val help: String,
    val switchedOff: String,
    val photoFolders: String,
    val updateHours: String,
    val phoneOnly: String,
    val alertTitle: String,
    /** %s = name of the setting */
    val alertText: String,
    val leaveUnticked: String,
    val tickAnyway: String,
    val updateNow: String,
    val changes: String,
    val noChanges: String,
) {
    companion object {
        fun of(locale: Locale): RemoteChoiceStrings = when {
            locale.language == "nl" -> NL
            locale.language != "zh" -> EN
            locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> HANT
            else -> HANS
        }
    }
}

private val EN = RemoteChoiceStrings(
    jsonTitle = "Settings as JSON",
    jsonHelp = "All settings in one text: to look at, to keep as a backup, or to use as the remote settings file. The copy contains the PIN and all keys, so keep it secret.",
    show = "Show settings (JSON)",
    showSecrets = "Show PIN and keys",
    title = "What remote settings may change",
    help = "Ticked: follows the remote settings file. Not ticked: stays as it is on this phone, whatever the file says. The file cannot change these choices. Tap a group to choose per setting.",
    switchedOff = "Remote settings are switched off now (Remote tab), so nothing is changed.",
    photoFolders = "Photo folders",
    updateHours = "Hours between update checks",
    phoneOnly = "Best left unticked",
    alertTitle = "Better leave this unticked",
    alertText = "“%s” belongs to this phone, like its contacts, keys and addresses. With an old or wrong value in the remote file, calling, SOS or the connection with the family can stop working. Normally this stays unticked.",
    leaveUnticked = "Leave unticked",
    tickAnyway = "Tick anyway",
    updateNow = "Update from remote now",
    changes = "Changes by remote settings",
    noChanges = "The remote settings have not changed anything yet.",
)

private val NL = RemoteChoiceStrings(
    jsonTitle = "Instellingen als JSON",
    jsonHelp = "Alle instellingen in één tekst: om te bekijken, als back-up, of als bestand voor de instellingen van internet. De kopie bevat de pincode en alle sleutels, dus houd die geheim.",
    show = "Instellingen tonen (JSON)",
    showSecrets = "Pincode en sleutels tonen",
    title = "Wat instellingen van internet mogen wijzigen",
    help = "Aangevinkt: volgt het instellingenbestand van internet. Niet aangevinkt: blijft zoals het op deze telefoon staat, wat er ook in het bestand staat. Het bestand kan deze keuzes niet wijzigen. Tik op een groep om per instelling te kiezen.",
    switchedOff = "Instellingen van internet staan nu uit (tab Op afstand), dus er wordt niets gewijzigd.",
    photoFolders = "Fotomappen",
    updateHours = "Uren tussen controles op updates",
    phoneOnly = "Beter niet aanvinken",
    alertTitle = "Beter niet aanvinken",
    alertText = "“%s” hoort bij deze telefoon, net als de contacten, sleutels en adressen. Met een oude of verkeerde waarde in het bestand van internet kunnen bellen, SOS of de verbinding met de familie uitvallen. Normaal blijft dit uitgevinkt.",
    leaveUnticked = "Niet aanvinken",
    tickAnyway = "Toch aanvinken",
    updateNow = "Nu bijwerken van internet",
    changes = "Wijzigingen door instellingen van internet",
    noChanges = "De instellingen van internet hebben nog niets gewijzigd.",
)

private val HANT = RemoteChoiceStrings(
    jsonTitle = "JSON 格式的設定",
    jsonHelp = "所有設定合成一段文字：可以查看、備份，或用作遙距設定檔。複製的內容包括密碼和所有金鑰，請保密。",
    show = "顯示設定 (JSON)",
    showSecrets = "顯示密碼和金鑰",
    title = "遙距設定可以更改的項目",
    help = "已勾選：跟隨遙距設定檔。未勾選：無論檔案內容如何，都保留這部手機上的設定。檔案不能更改這些選擇。按一下組別可逐項選擇。",
    switchedOff = "遙距設定現已關閉（「遙距」分頁），所以不會更改任何項目。",
    photoFolders = "相片資料夾",
    updateHours = "檢查更新的間隔（小時）",
    phoneOnly = "建議不要勾選",
    alertTitle = "建議不要勾選",
    alertText = "「%s」屬於這部手機，就像聯絡人、金鑰和網址一樣。如果遙距設定檔的內容過時或有錯，通話、SOS 或與家人的連繫可能會失效。通常不應勾選。",
    leaveUnticked = "不勾選",
    tickAnyway = "仍要勾選",
    updateNow = "立即從遙距更新",
    changes = "遙距設定的更改記錄",
    noChanges = "遙距設定尚未更改任何項目。",
)

private val HANS = RemoteChoiceStrings(
    jsonTitle = "JSON 格式的设置",
    jsonHelp = "所有设置合成一段文字：可以查看、备份，或用作远程设置文件。复制的内容包括密码和所有密钥，请保密。",
    show = "显示设置 (JSON)",
    showSecrets = "显示密码和密钥",
    title = "远程设置可以更改的项目",
    help = "已勾选：跟随远程设置文件。未勾选：无论文件内容如何，都保留这部手机上的设置。文件不能更改这些选择。点一下组别可逐项选择。",
    switchedOff = "远程设置现已关闭（“远程”标签页），所以不会更改任何项目。",
    photoFolders = "照片文件夹",
    updateHours = "检查更新的间隔（小时）",
    phoneOnly = "建议不要勾选",
    alertTitle = "建议不要勾选",
    alertText = "“%s”属于这部手机，就像联系人、密钥和网址一样。如果远程设置文件的内容过时或有错，通话、SOS 或与家人的联系可能会失效。通常不应勾选。",
    leaveUnticked = "不勾选",
    tickAnyway = "仍要勾选",
    updateNow = "立即从远程更新",
    changes = "远程设置的更改记录",
    noChanges = "远程设置尚未更改任何项目。",
)
