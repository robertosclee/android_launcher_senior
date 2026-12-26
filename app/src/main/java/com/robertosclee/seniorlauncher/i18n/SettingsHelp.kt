package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** One-line explanations shown under each setting. Order per entry: English, Dutch, Traditional, Simplified Chinese. */
object SettingsHelp {

    fun text(locale: Locale, key: String): String? {
        val list = HELP[key] ?: return null
        return list[index(locale)]
    }

    /** Names of the settings tabs, in the order of ui.SettingsTab. Keep them short: 4 fit on a row. */
    fun tabs(locale: Locale): List<String> = when (index(locale)) {
        1 -> listOf("Uiterlijk", "Startscherm", "Knoppen", "Contacten", "Foto's", "Tijd en weer", "Geluid", "Herinneringen", "Veiligheid", "Meldingen", "Op afstand", "Systeem")
        2 -> listOf("外觀", "主畫面", "按鈕", "聯絡人", "相片", "時間和天氣", "聲音", "提醒", "安全", "報告", "遙距", "系統")
        3 -> listOf("外观", "主屏幕", "按钮", "联系人", "照片", "时间和天气", "声音", "提醒", "安全", "报告", "远程", "系统")
        else -> listOf("Look", "Home", "Buttons", "Contacts", "Photos", "Time, weather", "Sound", "Reminders", "Safety", "Reports", "Remote", "System")
    }

    private fun index(locale: Locale) = when {
        locale.language == "nl" -> 1
        locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> 2
        locale.language == "zh" -> 3
        else -> 0
    }

    private val HELP: Map<String, List<String>> = mapOf(
        "colorMode" to listOf(
            "Each theme has a dark and a light version. Follow the phone: switches together with the phone's own dark mode.",
            "Elk thema heeft een donkere en een lichte versie. Volg de telefoon: wisselt mee met de donkere modus van de telefoon.",
            "每個主題都有深色和淺色版本。跟隨手機：隨手機的深色模式一起切換。",
            "每个主题都有深色和浅色版本。跟随手机：随手机的深色模式一起切换。",
        ),
        "textSize" to listOf(
            "Size of the texts in the launcher, on top of the font size set in the phone. Small texts grow more than big ones. From 130% the rain card gets its own row.",
            "Grootte van de teksten in de launcher, bovenop de lettergrootte van de telefoon. Kleine teksten groeien meer dan grote. Vanaf 130% krijgt de regenkaart een eigen rij.",
            "啟動器文字的大小，會與手機本身的字型大小疊加。小字比大字放大得更多。130% 或以上時，降雨卡會獨佔一行。",
            "启动器文字的大小，会与手机本身的字体大小叠加。小字比大字放大得更多。130% 或以上时，降雨卡会独占一行。",
        ),
        "use24Hour" to listOf(
            "On: 14:05. Off: 2:05 PM.",
            "Aan: 14:05. Uit: 2:05 p.m.",
            "開啟：14:05。關閉：下午2:05。",
            "开启：14:05。关闭：下午2:05。",
        ),
        "tileSpacing" to listOf(
            "0 = against each other. More space makes the tiles a little smaller.",
            "0 = tegen elkaar aan. Meer ruimte maakt de tegels iets kleiner.",
            "0 = 緊貼。距離越大，方塊會稍為縮小。",
            "0 = 紧贴。距离越大，方块会稍微缩小。",
        ),
        "showFlashlight" to listOf(
            "One tap switches the light on, another tap switches it off.",
            "Eén tik zet het licht aan, nog een tik zet het uit.",
            "按一下開燈，再按一下關燈。",
            "按一下开灯，再按一下关灯。",
        ),
        "showSoundOff" to listOf(
            "One tap turns off ringing, notifications and media for an hour; the phone still vibrates. If the hour ends at night, the sound comes back at the wake time. Another tap turns it on right away.",
            "Eén tik zet beltoon, meldingen en media een uur uit; de telefoon trilt nog wel. Eindigt het uur 's nachts, dan komt het geluid terug op de opstatijd. Nog een tik zet het meteen weer aan.",
            "按一下，鈴聲、通知和媒體靜音一小時；手機仍會震動。如果一小時後是晚上，聲音會在起床時間恢復。再按一下立即恢復聲音。",
            "按一下，铃声、通知和媒体静音一小时；手机仍会震动。如果一小时后是晚上，声音会在起床时间恢复。再按一下立即恢复声音。",
        ),
        "theme" to listOf(
            "Default: flat coloured tiles. Keys: tiles with a darker edge, like buttons. HUD: glowing outlines. E-reader: soft, frosted colours. Ink: ink on paper with muted, frosted colours. They all work the same.",
            "Standaard: vlakke gekleurde tegels. Toetsen: tegels met een donkere rand, als knoppen. HUD: lichtgevende randen. E-reader: matte, zachte kleuren. Inkt: inkt op papier met gedempte, matte kleuren. Ze werken allemaal hetzelfde.",
            "預設：平面彩色方塊。按鍵：帶深色底邊的方塊，像按鈕。HUD：發光外框。電子書：柔和磨砂色。墨水：紙和墨水，配更淡的磨砂色。操作方式全部相同。",
            "默认：平面彩色方块。按键：带深色底边的方块，像按钮。HUD：发光外框。电子书：柔和磨砂色。墨水：纸和墨水，配更淡的磨砂色。操作方式全部相同。",
        ),
        "homeOrder" to listOf(
            "Move the parts of the home screen up or down. A photo slideshow narrower than the screen sits inside the first group of tiles after it. The Contacts tile always comes right after the photos.",
            "Zet de onderdelen van het startscherm hoger of lager. Een fotoshow smaller dan het scherm staat in de eerste groep tegels erna. De tegel Contacten staat altijd direct na de foto's.",
            "把主畫面的各部分向上或向下移動。比螢幕窄的相片幻燈片會放在它後面的第一組按鈕之中。「聯絡人」按鈕一定緊接在相片之後。",
            "把主屏幕的各部分向上或向下移动。比屏幕窄的照片幻灯片会放在它后面的第一组按钮之中。“联系人”按钮一定紧接在照片之后。",
        ),
        "allAppsOnlySelected" to listOf(
            "The Apps button then shows only the apps you tick, instead of every app on the phone. You can also choose them on the Apps screen: hold the icon at the top right for 3 seconds.",
            "De knop Apps toont dan alleen de apps die je aanvinkt, in plaats van alle apps op de telefoon. Kiezen kan ook in het scherm Apps: houd het icoon rechtsboven 3 seconden vast.",
            "「應用程式」按鈕只會顯示你勾選的應用程式，而不是手機上的全部應用程式。也可以在「應用程式」畫面按住右上角的圖示 3 秒來選擇。",
            "“应用”按钮只显示你勾选的应用，而不是手机上的全部应用。也可以在“应用”页面按住右上角的图标 3 秒来选择。",
        ),
        "favorites" to listOf(
            "Contacts with a star in the phone's Contacts app appear behind the Contacts tile on the home screen. Star or unstar a contact there to change the list.",
            "Contacten met een ster in de Contacten-app van de telefoon verschijnen achter de tegel Contacten op het startscherm. Geef daar een ster of haal hem weg om de lijst te veranderen.",
            "在手機「通訊錄」中加了星號的聯絡人會顯示在主畫面的「聯絡人」按鈕之內。在通訊錄中加上或移除星號即可更改列表。",
            "在手机“通讯录”中加了星标的联系人会显示在主屏幕的“联系人”按钮之内。在通讯录中加上或移除星标即可更改列表。",
        ),
        "favoriteMethods" to listOf(
            "Each chosen way becomes its own tile with a small icon (phone, WhatsApp call, video, message). WhatsApp only shows for contacts on WhatsApp. Choose nothing to hide a contact.",
            "Elke gekozen manier wordt een eigen tegel met een klein icoontje (bellen, WhatsApp-bellen, video, bericht). WhatsApp alleen bij contacten met WhatsApp. Kies niets om een contact te verbergen.",
            "每個選擇的方式會成為一個獨立按鈕，並有小圖示 (電話、WhatsApp 通話、視像、訊息)。WhatsApp 只會在有 WhatsApp 的聯絡人上顯示。全部不選即可隱藏該聯絡人。",
            "每个选择的方式会成为一个独立按钮，并有小图标 (电话、WhatsApp 通话、视频、消息)。WhatsApp 只会在有 WhatsApp 的联系人上显示。全部不选即可隐藏该联系人。",
        ),
        "calendar" to listOf(
            "Add a calendar under Buttons (2 wide, 1 high). It shows today's appointments; tapping it shows the coming days with their descriptions. A red dot means new, changed or cancelled; tapping the appointment removes it.",
            "Voeg onder Knoppen een agenda toe (2 breed, 1 hoog). Die toont de afspraken van vandaag; tikken toont de komende dagen met hun beschrijving. Een rode stip betekent nieuw, gewijzigd of vervallen; tikken op de afspraak haalt hem weg.",
            "在「按鈕」中加入日曆 (2 闊 1 高)。它會顯示今天的約會；點一下會顯示未來幾天及說明。紅點表示新增、更改或取消；點一下該約會，紅點便會消失。",
            "在“按钮”中添加日历 (2 宽 1 高)。它会显示今天的约会；点一下会显示未来几天及说明。红点表示新增、更改或取消；点一下该约会，红点就会消失。",
        ),
        "calendarExpanded" to listOf(
            "The list then shows the whole description and the end time of every appointment, without tapping.",
            "De lijst toont dan van elke afspraak de hele beschrijving en de eindtijd, zonder te tikken.",
            "列表會直接顯示每個約會的完整說明和結束時間，不用點按。",
            "列表会直接显示每个约会的完整说明和结束时间，不用点按。",
        ),
        "language" to listOf(
            "Language of all texts in the launcher. The phone's own language does not change.",
            "Taal van alle teksten in de launcher. De taal van de telefoon zelf verandert niet.",
            "啟動器所有文字的語言。手機本身的語言不會改變。",
            "启动器所有文字的语言。手机本身的语言不会改变。",
        ),
        "columns" to listOf(
            "How many tiles fit next to each other. Fewer columns = bigger tiles.",
            "Hoeveel tegels naast elkaar passen. Minder kolommen = grotere tegels.",
            "每行並排幾個圖塊。欄數越少，圖塊越大。",
            "每行并排几个图块。列数越少，图块越大。",
        ),
        "showTileLabels" to listOf(
            "Show the name under the icon on each tile.",
            "Toon de naam onder het pictogram op elke tegel.",
            "在每個圖塊的圖示下方顯示名稱。",
            "在每个图块的图标下方显示名称。",
        ),
        "showBottomButtons" to listOf(
            "The wide Apps button on the home screen (opens the list of apps).",
            "De brede knop Apps op het startscherm (opent de lijst met apps).",
            "主畫面上闊的「應用程式」按鈕 (打開應用程式列表)。",
            "主屏幕上宽的“应用”按钮 (打开应用列表)。",
        ),
        "onlineColor" to listOf(
            "Colour of the Wi-Fi and mobile icons when connected. Red always means no connection.",
            "Kleur van de wifi- en mobiel-pictogrammen als er verbinding is. Rood betekent altijd geen verbinding.",
            "已連線時 Wi-Fi 和流動數據圖示的顏色。紅色一律表示沒有連線。",
            "已连接时 Wi-Fi 和移动数据图标的颜色。红色始终表示没有连接。",
        ),
        "clockApp" to listOf(
            "App that opens when the clock card is tapped twice (alarm or clock app).",
            "App die opent als de klok twee keer wordt aangetikt (wekker- of klok-app).",
            "輕按時鐘卡兩次時開啟的應用程式（鬧鐘或時鐘）。",
            "轻按时钟卡两次时打开的应用（闹钟或时钟）。",
        ),
        "lowBatteryLevel" to listOf(
            "Below this percentage an orange warning shows and the family gets a message. – = off.",
            "Onder dit percentage verschijnt een oranje waarschuwing en krijgt de familie een bericht. – = uit.",
            "電量低於此百分比時顯示橙色警告並通知家人。– = 關閉。",
            "电量低于此百分比时显示橙色警告并通知家人。– = 关闭。",
        ),
        "tiles" to listOf(
            "The big buttons on the home screen. Contacts appear behind the Contacts tile. Use the arrows to change the order, the pencil to edit.",
            "De grote knoppen op het startscherm. Contacten staan achter de tegel Contacten. Met de pijlen verander je de volgorde, met het potlood bewerk je.",
            "主畫面上的大按鈕。聯絡人會放在「聯絡人」按鈕之內。用箭頭調整順序，用鉛筆編輯。",
            "主屏幕上的大按钮。联系人会放在“联系人”按钮之内。用箭头调整顺序，用铅笔编辑。",
        ),
        "photos" to listOf(
            "Folders the slideshow picks random photos from.",
            "Mappen waaruit de diavoorstelling willekeurige foto's kiest.",
            "幻燈片從這些資料夾隨機挑選相片。",
            "幻灯片从这些文件夹随机挑选照片。",
        ),
        "photoRecent" to listOf(
            "Photos added in the last month come by up to 5 times as often. Older ones still get at least half of the time.",
            "Foto's van de laatste maand komen tot 5 keer zo vaak langs. Oudere krijgen nog minstens de helft van de tijd.",
            "最近一個月加入的相片，出現次數最多為其他相片的 5 倍。較舊的相片仍佔至少一半時間。",
            "最近一个月添加的照片，出现次数最多为其他照片的 5 倍。较旧的照片仍占至少一半时间。",
        ),
        "photoApp" to listOf(
            "App that opens the photo when the slideshow is tapped twice.",
            "App die de foto opent als de diavoorstelling twee keer wordt aangetikt.",
            "輕按幻燈片兩次時用來開啟相片的應用程式。",
            "轻按幻灯片两次时用来打开照片的应用。",
        ),
        "photoSize" to listOf(
            "Full width puts the slideshow above the tiles; a number of columns puts tiles to its right.",
            "Volle breedte zet de diavoorstelling boven de tegels; een aantal kolommen zet tegels ernaast.",
            "全寬時幻燈片在圖塊上方；選擇欄數時圖塊會排在右邊。",
            "全宽时幻灯片在图块上方；选择列数时图块会排在右边。",
        ),
        "photoInterval" to listOf(
            "Seconds before the next photo shows.",
            "Seconden voordat de volgende foto verschijnt.",
            "每張相片顯示的秒數。",
            "每张照片显示的秒数。",
        ),
        "weather" to listOf(
            "Weather and rain cards next to the clock.",
            "Weer- en regenkaart naast de klok.",
            "時鐘旁邊的天氣和降雨卡。",
            "时钟旁边的天气和降雨卡。",
        ),
        "useDeviceLocation" to listOf(
            "On: weather for where the phone is. Off: weather for the place entered below.",
            "Aan: weer op de plek van de telefoon. Uit: weer voor de plek hieronder.",
            "開啟：顯示手機所在地天氣。關閉：顯示下面輸入地點的天氣。",
            "开启：显示手机所在地天气。关闭：显示下面输入地点的天气。",
        ),
        "weatherApp" to listOf(
            "App that opens when the weather card is tapped twice.",
            "App die opent als de weerkaart twee keer wordt aangetikt.",
            "輕按天氣卡兩次時開啟的應用程式。",
            "轻按天气卡两次时打开的应用。",
        ),
        "rainApp" to listOf(
            "App that opens when the rain card is tapped twice.",
            "App die opent als de regenkaart twee keer wordt aangetikt.",
            "輕按降雨卡兩次時開啟的應用程式。",
            "轻按降雨卡两次时打开的应用。",
        ),
        "volume" to listOf(
            "Ring, media and call volume during the day.",
            "Volume van beltoon, media en gesprekken overdag.",
            "日間的鈴聲、媒體和通話音量。",
            "白天的铃声、媒体和通话音量。",
        ),
        "autoVolume" to listOf(
            "Puts the volume back to the levels above every 15 minutes and switches between day and night.",
            "Zet het volume elke 15 minuten terug naar de waarden hierboven en wisselt tussen dag en nacht.",
            "每 15 分鐘把音量調回上面的設定，並自動切換日間/晚上。",
            "每 15 分钟把音量调回上面的设置，并自动切换白天/晚上。",
        ),
        "autoWifi" to listOf(
            "Switches Wi-Fi back on when it is turned off (not in airplane mode).",
            "Zet wifi weer aan als het is uitgezet (niet in vliegtuigmodus).",
            "Wi-Fi 被關閉時自動重新開啟（飛航模式除外）。",
            "Wi-Fi 被关闭时自动重新开启（飞行模式除外）。",
        ),
        "wifiHelper" to listOf(
            "Needed once: Android only lets this small extra app switch Wi-Fi on. It has no screen of its own.",
            "Eén keer nodig: Android laat alleen deze kleine extra app wifi aanzetten. Hij heeft geen eigen scherm.",
            "只需安裝一次：Android 只允許這個小型附加程式開啟 Wi-Fi。它沒有自己的畫面。",
            "只需安装一次：Android 只允许这个小型附加程序开启 Wi-Fi。它没有自己的界面。",
        ),
        "nightVolume" to listOf(
            "Quieter ringing between the sleep and wake times below.",
            "Zachter bellen tussen de slaap- en wektijd hieronder.",
            "在下面的睡覺和起床時間之間鈴聲較小。",
            "在下面的睡觉和起床时间之间铃声较小。",
        ),
        "statusRequest" to listOf(
            "Sends his location, battery and connection to a web address (e.g. Home Assistant) so the family can check in.",
            "Stuurt zijn locatie, batterij en verbinding naar een webadres (bijv. Home Assistant) zodat de familie kan meekijken.",
            "把他的位置、電量和連線狀態傳送到網址（例如 Home Assistant），方便家人查看。",
            "把他的位置、电量和连接状态发送到网址（例如 Home Assistant），方便家人查看。",
        ),
        "sendReports" to listOf(
            "Sends at the moments chosen below. A notification on the phone shows that the location is shared. Off: only SOS, low battery and other alerts are still sent.",
            "Stuurt op de momenten die je hieronder kiest. Een melding op de telefoon laat zien dat de locatie wordt gedeeld. Uit: alleen SOS, lage batterij en andere waarschuwingen worden nog gestuurd.",
            "在下面選擇的時間傳送。手機上會有通知顯示正在分享位置。關閉：只傳送 SOS、低電量及其他警示。",
            "在下面选择的时间发送。手机上会有通知显示正在分享位置。关闭：只发送 SOS、低电量及其他警示。",
        ),
        "reportAddress" to listOf(
            "Reports, SOS, low battery and other alerts all go to this address.",
            "Meldingen, SOS, lage batterij en andere waarschuwingen gaan allemaal naar dit adres.",
            "報告、SOS、低電量及其他警示都會傳送到這個網址。",
            "报告、SOS、低电量及其他警示都会发送到这个网址。",
        ),
        "trackMotion" to listOf(
            "Uses the phone's motion sensor, for example when he starts walking or driving.",
            "Gebruikt de bewegingssensor van de telefoon, bijvoorbeeld als hij gaat lopen of rijden.",
            "使用手機的動作感應器，例如開始步行或乘車時。",
            "使用手机的动作传感器，例如开始步行或乘车时。",
        ),
        "trackSteps" to listOf(
            "25 steps is about every 15 seconds while walking. – = off.",
            "25 stappen is tijdens het lopen ongeveer elke 15 seconden. – = uit.",
            "步行時 25 步大約是每 15 秒一次。– = 關閉。",
            "步行时 25 步大约是每 15 秒一次。– = 关闭。",
        ),
        "trackInterval" to listOf(
            "Also when he stays in one place. – = off.",
            "Ook als hij op één plek blijft. – = uit.",
            "留在同一地點時也會傳送。– = 關閉。",
            "留在同一地点时也会发送。– = 关闭。",
        ),
        "trackEnableLocation" to listOf(
            "Switches the phone's location on when someone turned it off.",
            "Zet de locatie van de telefoon aan als iemand die heeft uitgezet.",
            "有人關閉手機定位時自動重新開啟。",
            "有人关闭手机定位时自动重新开启。",
        ),
        "trackNeedsAdb" to listOf(
            "Not possible yet: Android needs a one-time permission from a computer (see README).",
            "Kan nog niet: Android heeft eenmalig toestemming vanaf een computer nodig (zie README).",
            "暫時未能使用：Android 需要用電腦授權一次（見 README）。",
            "暂时无法使用：Android 需要用电脑授权一次（见 README）。",
        ),
        "trackAnyCertificate" to listOf(
            "For a server with its own (self-signed) certificate. Less safe: on an untrusted network others could read the location and the access keys. Turn off if the address has a normal certificate.",
            "Voor een server met een eigen (zelfondertekend) certificaat. Minder veilig: op een onbetrouwbaar netwerk kunnen anderen de locatie en de toegangssleutels lezen. Zet uit als het adres een normaal certificaat heeft.",
            "適用於使用自簽憑證的伺服器。安全性較低：在不可信的網絡上，他人可能讀取位置和存取金鑰。如網址有正常憑證請關閉。",
            "适用于使用自签证书的服务器。安全性较低：在不可信的网络上，他人可能读取位置和访问密钥。如网址有正常证书请关闭。",
        ),
        "permLocationAlways" to listOf(
            "Needed to get the location while the screen is off: Permissions, Location, Allow all the time.",
            "Nodig om de locatie te krijgen als het scherm uit is: Rechten, Locatie, Altijd toestaan.",
            "螢幕關閉時取得位置所需：權限 › 位置 › 一律允許。",
            "屏幕关闭时获取位置所需：权限 › 位置 › 始终允许。",
        ),
        "reminders" to listOf(
            "A full-screen reminder with one big OK button, e.g. for medicine.",
            "Een herinnering over het hele scherm met één grote OK-knop, bijv. voor medicijnen.",
            "全螢幕提醒，只有一個大大的確定按鈕，例如提醒吃藥。",
            "全屏提醒，只有一个大大的确定按钮，例如提醒吃药。",
        ),
        "remote" to listOf(
            "Let the family ring the phone, show a message or reload settings from Home Assistant.",
            "Laat de familie de telefoon laten rinkelen, een bericht tonen of instellingen herladen vanuit Home Assistant.",
            "讓家人透過 Home Assistant 令手機響鈴、顯示訊息或重新載入設定。",
            "让家人通过 Home Assistant 让手机响铃、显示消息或重新加载设置。",
        ),
        "commandsUrl" to listOf(
            "Address the phone checks for commands (ring, message, stop, report).",
            "Adres dat de telefoon controleert op opdrachten (rinkelen, bericht, stop, melding).",
            "手機定時查看指令的網址（響鈴、訊息、停止、報告）。",
            "手机定时查看指令的网址（响铃、消息、停止、报告）。",
        ),
        "pollMinutes" to listOf(
            "How often the phone checks the address above, in minutes.",
            "Hoe vaak de telefoon het adres hierboven controleert, in minuten.",
            "手機多久查看一次上面的網址（分鐘）。",
            "手机多久查看一次上面的网址（分钟）。",
        ),
        "accessKeys" to listOf(
            "Sent with every request to this address, also when the JSON does not mention them. Leave empty what is not needed.",
            "Gaan mee met elk verzoek naar dit adres, ook als ze niet in de JSON staan. Laat leeg wat niet nodig is.",
            "每次連線到此網址時都會傳送，即使 JSON 沒有寫明。不需要的請留空。",
            "每次连接此网址时都会发送，即使 JSON 没有写明。不需要的请留空。",
        ),
        "remoteConfigEnabled" to listOf(
            "Off: the phone no longer downloads its settings from the internet. The address is kept.",
            "Uit: de telefoon haalt geen instellingen meer van internet. Het adres blijft bewaard.",
            "關閉後，手機不再從網上下載設定。網址會保留。",
            "关闭后，手机不再从网上下载设置。网址会保留。",
        ),
        "remoteConfigUrl" to listOf(
            "Address of a settings file; when it changes, the phone takes over the new settings.",
            "Adres van een instellingenbestand; als het verandert, neemt de telefoon de nieuwe instellingen over.",
            "設定檔的網址；檔案改變時手機會套用新設定。",
            "设置文件的网址；文件改变时手机会应用新设置。",
        ),
        "appUpdates" to listOf(
            "Where the launcher looks for a newer version, twice a day. If Android would ask for confirmation, nothing is shown and the update waits until you tap the button below.",
            "Waar de launcher twee keer per dag naar een nieuwere versie zoekt. Als Android om bevestiging zou vragen, verschijnt er niets en wacht de update tot je op de knop hieronder tikt.",
            "啟動器尋找新版本的位置，每天檢查兩次。如果 Android 需要確認，不會顯示任何畫面，更新會等到您按下方按鈕才安裝。",
            "启动器查找新版本的位置，每天检查两次。如果 Android 需要确认，不会显示任何画面，更新会等到您点击下方按钮才安装。",
        ),
        "permInstall" to listOf(
            "Needed so the launcher can install its own updates.",
            "Nodig zodat de launcher zijn eigen updates kan installeren.",
            "啟動器安裝自己的更新時需要此權限。",
            "启动器安装自己的更新时需要此权限。",
        ),
        "calls" to listOf(
            "How incoming calls look, and the permissions calls need. ✓ = allowed, ✗ = tap to allow.",
            "Hoe inkomende gesprekken eruitzien en welke rechten bellen nodig heeft. ✓ = toegestaan, ✗ = tik om toe te staan.",
            "來電的顯示方式及通話所需權限。✓ = 已允許，✗ = 輕按以允許。",
            "来电的显示方式及通话所需权限。✓ = 已允许，✗ = 轻按以允许。",
        ),
        "bigCallButtons" to listOf(
            "Very large Answer and Decline buttons when someone calls. Off: the phone's or WhatsApp's own call screen.",
            "Heel grote knoppen Opnemen en Weigeren als iemand belt. Uit: het gewone belscherm van de telefoon of WhatsApp.",
            "有來電時顯示超大的接聽和拒絕按鈕。關閉：使用手機或 WhatsApp 本身的來電畫面。",
            "有来电时显示超大的接听和拒绝按钮。关闭：使用手机或 WhatsApp 本身的来电画面。",
        ),
        "permNotifications" to listOf(
            "Lets the launcher see WhatsApp calls and unread messages (for the big buttons and the red numbers).",
            "Laat de launcher WhatsApp-gesprekken en ongelezen berichten zien (voor de grote knoppen en rode getallen).",
            "讓啟動器看到 WhatsApp 來電和未讀訊息（用於大按鈕和紅色數字）。",
            "让启动器看到 WhatsApp 来电和未读消息（用于大按钮和红色数字）。",
        ),
        "permCallHelper" to listOf(
            "Lets the WhatsApp call and video tiles press WhatsApp's call button for him.",
            "Laat de WhatsApp-bel- en videotegels voor hem op de belknop van WhatsApp drukken.",
            "讓 WhatsApp 通話和視像圖塊替他按下 WhatsApp 的通話按鈕。",
            "让 WhatsApp 通话和视频图块替他按下 WhatsApp 的通话按钮。",
        ),
        "permOverlay" to listOf(
            "Lets the big call buttons show on top of other apps.",
            "Laat de grote belknoppen boven andere apps verschijnen.",
            "讓大型來電按鈕顯示在其他應用程式上層。",
            "让大型来电按钮显示在其他应用上层。",
        ),
        "permBattery" to listOf(
            "Stops Android from pausing the launcher in the background (reports, reminders, commands).",
            "Voorkomt dat Android de launcher op de achtergrond pauzeert (meldingen, herinneringen, opdrachten).",
            "防止 Android 在背景暫停啟動器（報告、提醒、指令）。",
            "防止 Android 在后台暂停启动器（报告、提醒、指令）。",
        ),
        "deviceOwner" to listOf(
            "Extra control over the phone, set once with a computer (see README).",
            "Extra controle over de telefoon, eenmalig in te stellen met een computer (zie README).",
            "對手機的額外控制，需用電腦設定一次（見 README）。",
            "对手机的额外控制，需用电脑设置一次（见 README）。",
        ),
        "kioskMode" to listOf(
            "Only the launcher and its tile apps can be used; Home always returns here.",
            "Alleen de launcher en de apps op de tegels zijn te gebruiken; Home gaat altijd hierheen terug.",
            "只能使用啟動器和圖塊上的應用程式；按主頁鍵一律回到這裡。",
            "只能使用启动器和图块上的应用；按主页键始终回到这里。",
        ),
        "lockConnectivity" to listOf(
            "Stops Wi-Fi, mobile data and airplane mode from being changed.",
            "Voorkomt dat wifi, mobiele data en vliegtuigmodus worden veranderd.",
            "防止更改 Wi-Fi、流動數據和飛航模式。",
            "防止更改 Wi-Fi、移动数据和飞行模式。",
        ),
        "pin" to listOf(
            "Code asked when opening these settings (hold the clock 3 seconds). At least 4 digits. While USB debugging is on, the top bar has a shortcut without PIN.",
            "Code die gevraagd wordt bij het openen van deze instellingen (klok 3 seconden vasthouden). Minstens 4 cijfers. Zolang USB-foutopsporing aan staat, heeft de bovenste balk een snelkoppeling zonder pincode.",
            "開啟此設定時需要的密碼（長按時鐘 3 秒）。至少 4 位數字。開啟 USB 偵錯時，頂部狀態列有免密碼的捷徑。",
            "打开此设置时需要的密码（长按时钟 3 秒）。至少 4 位数字。开启 USB 调试时，顶部状态栏有免密码的快捷方式。",
        ),
        "pinOff" to listOf(
            "These settings open without PIN for an hour. Meanwhile the home screen has a Settings button at the bottom, with the log tile above it if you added one. After the hour the PIN is asked again.",
            "Deze instellingen gaan een uur lang open zonder pincode. Het startscherm heeft dan onderaan een knop Instellingen, met daarboven de logboektegel als je die hebt toegevoegd. Na het uur wordt de pincode weer gevraagd.",
            "一小時內開啟此設定不需要密碼，主畫面底部會顯示「設定」按鈕，如已加入記錄，會顯示在按鈕上方。一小時後會再次要求密碼。",
            "一小时内打开此设置不需要密码，主屏幕底部会显示“设置”按钮，如已添加记录，会显示在按钮上方。一小时后会再次要求密码。",
        ),
        "setAsHome" to listOf(
            "The home button then always comes back to this launcher.",
            "De startknop gaat dan altijd terug naar deze launcher.",
            "之後按主頁鍵都會回到這個啟動器。",
            "之后按主页键都会回到这个启动器。",
        ),
    )
}
