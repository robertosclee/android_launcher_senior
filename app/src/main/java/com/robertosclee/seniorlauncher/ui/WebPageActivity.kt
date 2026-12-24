package com.robertosclee.seniorlauncher.ui

import com.robertosclee.seniorlauncher.UserAgent
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.robertosclee.seniorlauncher.SeniorLauncherApp
import com.robertosclee.seniorlauncher.i18n.Strings
import com.robertosclee.seniorlauncher.i18n.formatTime
import com.robertosclee.seniorlauncher.i18n.timePattern

/**
 * Shows one web page (e.g. instructions) full screen with a big Back bar. The page is kept in
 * the WebView cache, so the last loaded version still opens when the phone is offline.
 */
class WebPageActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var changedAt by mutableStateOf<Long?>(null)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keepClearOfSystemBars()
        val url = intent.getStringExtra(EXTRA_URL) ?: run { finish(); return }
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val config = (application as SeniorLauncherApp).configRepository.config.value
        val strings = Strings.forLanguage(config.language)
        changedAt = PageChanges.changedAt(this, url)
        val datePattern = "dd-MM-yyyy " + timePattern(config.use24Hour, strings.locale)

        setContent { SeniorTheme(config.theme, isDark(config.colorModeOrDefault()), config.textSizePercent / 100f, config.use24Hour) {
            Column(Modifier.fillMaxSize().screenBackground()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .panelBackground()
                        .clickable { finish() }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = Ink, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            strings.back + if (title.isNotEmpty()) "   ·   $title" else "",
                            color = Ink,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        changedAt?.let {
                            Text(strings.pageChanged.format(formatTime(it, datePattern, strings.locale)), color = dimInk(Color.LightGray), fontSize = 16.sp)
                        }
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webView = this
                            // Keep links inside this screen; after loading, note when the text last changed.
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, loadedUrl: String?) {
                                    if (loadedUrl != url) return
                                    view.evaluateJavascript("(function(){return document.body ? document.body.innerText : ''})()") { text ->
                                        if (!text.isNullOrBlank() && text != "\"\"" && text != "null") {
                                            changedAt = PageChanges.record(this@WebPageActivity, url, text)
                                        }
                                    }
                                }
                            }
                            settings.userAgentString = "${settings.userAgentString} ${UserAgent.value}"
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.textZoom = 140 * config.textSizePercent / 100
                            settings.cacheMode = if (isOnline(ctx)) WebSettings.LOAD_DEFAULT
                            else WebSettings.LOAD_CACHE_ELSE_NETWORK
                            loadUrl(url)
                        }
                    },
                )
            }
        } }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val wv = webView
        if (wv != null && wv.canGoBack()) wv.goBack() else super.onBackPressed()
    }

    private fun isOnline(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    /** Remembers a fingerprint of each page's text and when it last changed. */
    private object PageChanges {
        private const val PREFS = "web_pages"

        fun changedAt(ctx: Context, url: String): Long? =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("changed_$url", 0L).takeIf { it > 0 }

        fun record(ctx: Context, url: String, text: String): Long {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
            val old = prefs.getString("hash_$url", null)
            val known = changedAt(ctx, url)
            if (old == digest && known != null) return known
            val now = System.currentTimeMillis()
            prefs.edit().putString("hash_$url", digest).putLong("changed_$url", now).apply()
            return now
        }
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"

        fun intent(ctx: Context, url: String, title: String): Intent =
            Intent(ctx, WebPageActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_TITLE, title)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
