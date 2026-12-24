package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** Texts for saving the settings to GitHub. The repository fields use [ContactPhotoStrings]. */
data class SettingsBackupStrings(val title: String, val help: String, val save: String) {
    companion object {
        fun of(locale: Locale): SettingsBackupStrings = when {
            locale.language == "nl" -> NL
            locale.language != "zh" -> EN
            locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> HANT
            else -> HANS
        }
    }
}

private val EN = SettingsBackupStrings(
    title = "Save settings to GitHub",
    help = "Saves the settings as a file in a private GitHub repository. The PIN, tokens, access keys, webhook addresses and shared album links are left out. Names, phone numbers and the location are included, so a public repository is refused. Make a token on GitHub for only that repository, with Contents: read and write. To put the settings back, copy the text of the file and use Paste settings; this phone keeps its own PIN and keys.",
    save = "Save to GitHub now",
)

private val NL = SettingsBackupStrings(
    title = "Instellingen opslaan op GitHub",
    help = "Slaat de instellingen op als bestand in een privérepository op GitHub. De pincode, tokens, toegangssleutels, webhookadressen en links van gedeelde albums worden weggelaten. Namen, telefoonnummers en de locatie staan er wel in, daarom wordt een openbare repository geweigerd. Maak op GitHub een token voor alleen die repository, met Contents: read and write. Terugzetten: kopieer de tekst van het bestand en gebruik Instellingen plakken; deze telefoon houdt zijn eigen pincode en sleutels.",
    save = "Nu opslaan op GitHub",
)

private val HANT = SettingsBackupStrings(
    title = "將設定儲存到 GitHub",
    help = "把設定儲存為私人 GitHub 儲存庫中的檔案。PIN 碼、權杖、存取金鑰、webhook 網址和共享相簿連結不會儲存。檔案包含姓名、電話號碼和位置，因此不接受公開的儲存庫。請在 GitHub 建立只限該儲存庫的權杖，權限為 Contents: read and write。如要還原，請複製檔案的文字，再按「貼上設定」；這部手機會保留自己的 PIN 碼和金鑰。",
    save = "立即儲存到 GitHub",
)

private val HANS = SettingsBackupStrings(
    title = "将设置保存到 GitHub",
    help = "把设置保存为私有 GitHub 仓库中的文件。PIN 码、令牌、访问密钥、webhook 网址和共享相册链接不会保存。文件包含姓名、电话号码和位置，因此不接受公开的仓库。请在 GitHub 创建仅限该仓库的令牌，权限为 Contents: read and write。如要还原，请复制文件的文字，再点按“粘贴设置”；这部手机会保留自己的 PIN 码和密钥。",
    save = "立即保存到 GitHub",
)
