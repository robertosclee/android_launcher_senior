package com.robertosclee.seniorlauncher.i18n

import java.util.Locale

/** Texts for choosing which incoming calls get the big buttons, and for the test calls. */
data class CallStrings(
    val phone: String,
    val whatsappVoice: String,
    val whatsappVideo: String,
    /** Top of the call screen during a WhatsApp video call. */
    val incomingWhatsappVideo: String,
    val test: String,
    val testFrom: String,
    val testHelp: String,
    /** %d = seconds */
    val testStarts: String,
    val testAnswered: String,
    val testDeclined: String,
    val testEnded: String,
    val needsNotificationAccess: String,
    val needsNotifications: String,
    val notSeen: String,
    val notShown: String,
    val missedCall: String,
    val unknownCaller: String,
    val callBack: String,
    val clear: String,
    val tapAgainClear: String,
    /** %d = how many other people called as well */
    val moreCallers: String,
) {
    companion object {
        fun of(locale: Locale): CallStrings = when {
            locale.language == "nl" -> NL
            locale.language != "zh" -> EN
            locale == Locale.TRADITIONAL_CHINESE || locale.country == "TW" || locale.country == "HK" -> HANT
            else -> HANS
        }
    }
}

private val EN = CallStrings(
    phone = "Phone calls",
    whatsappVoice = "WhatsApp calls",
    whatsappVideo = "WhatsApp video calls",
    incomingWhatsappVideo = "WhatsApp video call",
    test = "Test",
    testFrom = "Test call from",
    testHelp = "Test shows a pretend call after 5 seconds, without sound and without calling anyone. Lock the phone or open another app in those 5 seconds to test that too. The call stops by itself after 30 seconds.",
    testStarts = "Test call in %d seconds",
    testAnswered = "Test: Answer works",
    testDeclined = "Test: Decline works",
    testEnded = "Test call ended",
    needsNotificationAccess = "Allow notification access first",
    needsNotifications = "Allow notifications from Senior Launcher first",
    notSeen = "Test failed: the launcher did not see the call. Switch notification access off and on.",
    notShown = "Test failed: Android did not open the call screen. Allow display over other apps.",
    missedCall = "Missed call",
    unknownCaller = "Unknown caller",
    callBack = "Call back",
    clear = "Clear",
    tapAgainClear = "Tap again to clear",
    moreCallers = "+ %d more",
)

private val NL = CallStrings(
    phone = "Telefoongesprekken",
    whatsappVoice = "WhatsApp-gesprekken",
    whatsappVideo = "WhatsApp-video",
    incomingWhatsappVideo = "WhatsApp-videogesprek",
    test = "Test",
    testFrom = "Testgesprek van",
    testHelp = "Test toont na 5 seconden een nepgesprek, zonder geluid en zonder iemand te bellen. Vergrendel de telefoon of open een andere app in die 5 seconden om dat ook te testen. Het gesprek stopt vanzelf na 30 seconden.",
    testStarts = "Testgesprek over %d seconden",
    testAnswered = "Test: Opnemen werkt",
    testDeclined = "Test: Weigeren werkt",
    testEnded = "Testgesprek beëindigd",
    needsNotificationAccess = "Sta eerst toegang tot meldingen toe",
    needsNotifications = "Sta eerst meldingen van Senior Launcher toe",
    notSeen = "Test mislukt: de launcher zag het gesprek niet. Zet toegang tot meldingen uit en weer aan.",
    notShown = "Test mislukt: Android opende het belscherm niet. Sta weergeven over andere apps toe.",
    missedCall = "Gemiste oproep",
    unknownCaller = "Onbekende beller",
    callBack = "Bel terug",
    clear = "Wissen",
    tapAgainClear = "Tik nogmaals om te wissen",
    moreCallers = "+ nog %d",
)

private val HANT = CallStrings(
    phone = "電話來電",
    whatsappVoice = "WhatsApp 語音來電",
    whatsappVideo = "WhatsApp 視像來電",
    incomingWhatsappVideo = "WhatsApp 視像來電",
    test = "測試",
    testFrom = "測試來電者",
    testHelp = "按「測試」後 5 秒會顯示模擬來電，沒有聲音，也不會打給任何人。可在這 5 秒內鎖定手機或開啟其他應用程式，一併測試。來電會在 30 秒後自動結束。",
    testStarts = "%d 秒後顯示測試來電",
    testAnswered = "測試：接聽正常",
    testDeclined = "測試：拒絕正常",
    testEnded = "測試來電已結束",
    needsNotificationAccess = "請先允許通知存取權",
    needsNotifications = "請先允許 Senior Launcher 的通知",
    notSeen = "測試失敗：啟動器看不到來電。請關閉通知存取權，然後重新開啟。",
    notShown = "測試失敗：Android 沒有開啟來電畫面。請允許在其他應用程式上層顯示。",
    missedCall = "未接來電",
    unknownCaller = "不明來電",
    callBack = "回電",
    clear = "清除",
    tapAgainClear = "再按一次清除",
    moreCallers = "還有 %d 人來電",
)

private val HANS = CallStrings(
    phone = "电话来电",
    whatsappVoice = "WhatsApp 语音来电",
    whatsappVideo = "WhatsApp 视频来电",
    incomingWhatsappVideo = "WhatsApp 视频来电",
    test = "测试",
    testFrom = "测试来电者",
    testHelp = "按“测试”后 5 秒会显示模拟来电，没有声音，也不会打给任何人。可在这 5 秒内锁定手机或打开其他应用，一并测试。来电会在 30 秒后自动结束。",
    testStarts = "%d 秒后显示测试来电",
    testAnswered = "测试：接听正常",
    testDeclined = "测试：拒绝正常",
    testEnded = "测试来电已结束",
    needsNotificationAccess = "请先允许通知使用权",
    needsNotifications = "请先允许 Senior Launcher 的通知",
    notSeen = "测试失败：启动器看不到来电。请关闭通知使用权，然后重新开启。",
    notShown = "测试失败：Android 没有打开来电画面。请允许显示在其他应用上层。",
    missedCall = "未接来电",
    unknownCaller = "未知来电",
    callBack = "回电",
    clear = "清除",
    tapAgainClear = "再按一次清除",
    moreCallers = "还有 %d 人来电",
)
