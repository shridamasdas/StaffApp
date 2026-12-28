package com.govardhan.shop

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

/** Staff ke apne assigned orders. Is screen ka screenshot / screen recording band hai. */
class OrdersActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private lateinit var api: GovApi

    private val home = "https://appassets.androidplatform.net/assets/orders.html"
    private val assetLoader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        api = GovApi(this)

        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true // My Attendance ka saved mobile+PIN padhne ke liye (same origin)
        web.settings.allowFileAccess = false
        web.addJavascriptInterface(Bridge(), "GovApp")
        web.webChromeClient = WebChromeClient() // confirm() dialog ke liye
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                handleUrl(request.url.toString())
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("window.appBack ? appBack() : false") { r ->
                    if (r != "true") finish()
                }
            }
        })

        if (savedInstanceState == null) web.loadUrl(home) else web.restoreState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    private fun handleUrl(url: String): Boolean {
        if (url.startsWith("https://appassets.androidplatform.net/")) return false
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "Is link ko kholne wala app nahi mila", Toast.LENGTH_SHORT).show()
        }
        return true
    }

    inner class Bridge {
        @JavascriptInterface
        fun hasToken(): Boolean = api.token() != null

        @JavascriptInterface
        fun logout() {
            api.setToken(null)
        }

        @JavascriptInterface
        fun close() {
            runOnUiThread { finish() }
        }

        @JavascriptInterface
        fun open(url: String) {
            runOnUiThread { handleUrl(url) }
        }

        /** JavaScript se API call. Jawab window.__gov(id, resultJson) se wapas aata hai. */
        @JavascriptInterface
        fun call(id: Int, method: String, path: String, body: String) {
            Thread {
                val res = api.request(method, path, if (body.isEmpty()) null else body)
                runOnUiThread {
                    web.evaluateJavascript("window.__gov(" + id + "," + JSONObject.quote(res) + ")", null)
                }
            }.start()
        }
    }
}
