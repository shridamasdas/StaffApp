package com.govardhan.shop

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebViewAssetLoader

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private lateinit var printer: Printer

    private val home = "https://appassets.androidplatform.net/assets/index.html"
    private val assetLoader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        printer = Printer(this)

        web = WebView(this)

        // Attendance screen ke upar chhota "Orders" button: staff ke assigned orders kholta hai
        val root = FrameLayout(this)
        root.addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val ordersBtn = Button(this)
        ordersBtn.text = "Orders"
        ordersBtn.isAllCaps = false
        ordersBtn.setTypeface(null, Typeface.BOLD)
        ordersBtn.setTextColor(Color.parseColor("#08414D"))
        ordersBtn.setBackgroundColor(Color.parseColor("#F2A900"))
        ordersBtn.setOnClickListener { startActivity(Intent(this, OrdersActivity::class.java)) }
        val margin = (16 * resources.displayMetrics.density).toInt()
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.BOTTOM or Gravity.END
        lp.setMargins(margin, margin, margin, margin * 5)
        root.addView(ordersBtn, lp)
        setContentView(root)

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(Bridge(), "AndroidApp")
        web.webChromeClient = WebChromeClient() // shows confirm() dialogs and date pickers
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                handleUrl(request.url.toString())
        }

        // Phone back button: go back inside the app first, close only from Home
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

        // Receipt buttons: "intent:base64,<ESC/POS data>#Intent;..." -> print over Bluetooth
        if (url.startsWith("intent:base64,")) {
            try {
                val data = url.removePrefix("intent:base64,").substringBefore("#Intent")
                printer.print(Base64.decode(data, Base64.DEFAULT))
            } catch (e: Exception) {
                toast("Could not read the receipt data")
            }
            return true
        }

        // Everything else (WhatsApp, phone links, websites) opens in the right app
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            toast("No app found to open this link")
        }
        return true
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    inner class Bridge {
        @JavascriptInterface
        fun config(): String = assets.open("config.json").bufferedReader().use { it.readText() }

        @JavascriptInterface
        fun choosePrinter() = runOnUiThread { printer.choose(null) }
    }
}
