package com.govardhan.shop

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * goverdhanpuja.com ke staff/order API ko call karta hai.
 * Login token sirf yahan (phone ke andar) rehta hai, orders screen ke JavaScript ko kabhi nahi milta.
 */
class GovApi(context: Context) {

    private val prefs = context.getSharedPreferences("gov_orders", Context.MODE_PRIVATE)
    private val base = "https://goverdhanpuja.com"

    fun token(): String? = prefs.getString("token", null)

    fun setToken(t: String?) {
        val e = prefs.edit()
        if (t == null) e.remove("token") else e.putString("token", t)
        e.apply()
    }

    /** Sirf login aur orders API ki ijazat hai. Returns JSON text: {"status": <http code>, "body": "<response text>"} */
    fun request(method: String, path: String, body: String?): String {
        val isLogin = path.startsWith("/api/admin/login.php") || path.startsWith("/api/admin/staff_login.php")
        val isOrders = path.startsWith("/api/admin/orders.php")
        if (!isLogin && !isOrders) {
            return JSONObject().put("status", 0).put("body", "").toString()
        }
        return try {
            val conn = URL(base + path).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.setRequestProperty("Accept", "application/json")
            if (!isLogin) {
                val t = token()
                if (t != null) conn.setRequestProperty("Authorization", "Bearer " + t)
            }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            var text = ""
            if (stream != null) {
                text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
            if (isLogin) {
                try {
                    val j = JSONObject(text)
                    val t = j.optString("token", "")
                    if (t.isNotEmpty()) {
                        setToken(t)
                        j.remove("token")
                        text = j.toString()
                    }
                } catch (e: Exception) {
                    // login ka jawab JSON nahi tha, jaisa hai waisa bhej do
                }
            } else if (code == 401) {
                setToken(null)
            }
            JSONObject().put("status", code).put("body", text).toString()
        } catch (e: Exception) {
            JSONObject().put("status", 0).put("body", "").toString()
        }
    }
}
