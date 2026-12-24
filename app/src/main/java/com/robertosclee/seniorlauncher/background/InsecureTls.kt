package com.robertosclee.seniorlauncher.background

import android.annotation.SuppressLint
import java.net.HttpURLConnection
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/**
 * "Trust any certificate", for a server with a self-signed certificate. Set per connection and only
 * used for the status-report address: whoever controls the network can read and answer such a request, so it
 * must never be used for updates, remote settings or commands.
 */
@SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager", "BadHostnameVerifier")
object InsecureTls {
    private val factory: SSLSocketFactory by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }.socketFactory
    }

    fun applyTo(conn: HttpURLConnection) {
        if (conn !is HttpsURLConnection) return
        conn.sslSocketFactory = factory
        conn.setHostnameVerifier { _, _ -> true }
    }
}
