package com.grafic.app

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject
import java.net.CookieHandler
import java.net.CookieManager
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieHandler.setDefault(CookieManager())
        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#12141c"))
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        web.evaluateJavascript("(window.onBack&&window.onBack())?'1':'0'") { r ->
            if (r != "\"1\"") finish()
        }
    }

    inner class Bridge {
        @JavascriptInterface
        fun request(id: Int, city: String, street: String) {
            Thread {
                val out = JSONObject()
                try {
                    out.put("ok", true)
                    out.put("data", load(city, street))
                } catch (e: Exception) {
                    out.put("ok", false)
                    out.put("error", e.message ?: e.toString())
                }
                val js = "onNative($id, ${JSONObject.quote(out.toString())})"
                runOnUiThread { web.evaluateJavascript(js, null) }
            }.start()
        }
    }

    private val ua = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private val base = "https://www.dtek-oem.com.ua"

    private fun load(city: String, street: String): String {
        // 1. страница -> csrf-токен
        val c1 = URL("$base/ua/shutdowns").openConnection() as HttpURLConnection
        c1.setRequestProperty("User-Agent", ua)
        c1.setRequestProperty("Accept-Language", "uk,ru;q=0.8")
        c1.connectTimeout = 25000
        c1.readTimeout = 25000
        val html = c1.inputStream.bufferedReader().readText()
        val m = Regex("name=\"csrf-token\"\\s+content=\"([^\"]+)\"").find(html)
            ?: throw RuntimeException("Сайт не отдал токен (возможно, включена защита от ботов).")
        val token = m.groupValues[1]

        // 2. запрос данных
        val now = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US).format(Date())
        fun e(s: String) = URLEncoder.encode(s, "UTF-8")
        val body = "method=getHomeNum" +
            "&data[0][name]=city&data[0][value]=${e(city)}" +
            "&data[1][name]=street&data[1][value]=${e(street)}" +
            "&data[2][name]=updateFact&data[2][value]=${e(now)}"
        val c2 = URL("$base/ua/ajax").openConnection() as HttpURLConnection
        c2.requestMethod = "POST"
        c2.doOutput = true
        c2.connectTimeout = 25000
        c2.readTimeout = 25000
        c2.setRequestProperty("User-Agent", ua)
        c2.setRequestProperty("Accept-Language", "uk,ru;q=0.8")
        c2.setRequestProperty("X-CSRF-Token", token)
        c2.setRequestProperty("X-Requested-With", "XMLHttpRequest")
        c2.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        c2.setRequestProperty("Referer", "$base/ua/shutdowns")
        c2.setRequestProperty("Origin", base)
        c2.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        return c2.inputStream.bufferedReader().readText()
    }
}
