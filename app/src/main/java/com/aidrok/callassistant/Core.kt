package com.aidrok.callassistant
import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.view.View
import android.widget.*
import org.json.*
import java.net.HttpURLConnection
import java.net.URL

object Store {
    lateinit var sp: SharedPreferences
    fun init(c: Context) { if (!::sp.isInitialized) sp = c.applicationContext.getSharedPreferences("drok", 0) }
    fun s(k: String, d: String = "") = sp.getString(k, d) ?: d
    fun b(k: String, d: Boolean) = sp.getBoolean(k, d)
    fun arr(k: String) = JSONArray(s(k, "[]"))
    fun put(k: String, v: Any) { val e = sp.edit(); if (v is Boolean) e.putBoolean(k, v) else e.putString(k, v.toString()); e.apply() }
    fun last10(n: String?) = (n ?: "").filter { it.isDigit() }.takeLast(10)
    fun trusted(n: String?): Boolean {
        val x = last10(n); if (x.length < 5) return false
        val a = arr("contacts")
        return (0 until a.length()).any { last10(a.getJSONObject(it).optString("mobile")) == x }
    }
    fun addReport(o: JSONObject) {
        val old = arr("reports"); val n = JSONArray().put(o)
        for (i in 0 until old.length()) n.put(old.get(i)); put("reports", n)
    }
    fun wipe() { sp.edit().clear().apply() }
}

fun msg(role: String, t: String) = JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", t)))

object Gemini {
    fun call(sys: String, contents: JSONArray): String {
        try {
            val key = Store.s("api_key")
            if (key.isBlank()) return "ERR: API Key खाली है"
            val model = Store.s("model", "gemini-2.0-flash").ifBlank { "gemini-2.0-flash" }
            val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.connectTimeout = 10000; c.readTimeout = 20000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key)
            val body = JSONObject().put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys)))).put("contents", contents)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val txt = (if (code < 400) c.inputStream else c.errorStream).bufferedReader().readText()
            if (code >= 400) return "ERR: HTTP $code (Key/Model जाँचें)"
            return JSONObject(txt).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
        } catch (e: Exception) { return "ERR: ${e.message}" }
    }
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Activity.screen(title: String): LinearLayout {
    val ll = LinearLayout(this); ll.orientation = LinearLayout.VERTICAL; ll.setPadding(dp(16), dp(16), dp(16), dp(16))
    val sv = ScrollView(this); sv.setBackgroundColor(Color.parseColor("#050B1F")); sv.addView(ll); setContentView(sv)
    ll.addView(tv(title, 22, "#4DA3FF")); return ll
}
fun Context.tv(t: String, size: Int = 15, color: String = "#CFE0FF") = TextView(this).apply { text = t; textSize = size.toFloat(); setTextColor(Color.parseColor(color)); setPadding(0, dp(6), 0, dp(6)) }
fun Context.btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setTextColor(Color.WHITE); setBackgroundColor(Color.parseColor("#0D2B6B")); setOnClickListener { f() } }
fun Context.edit(hint: String, v: String, pw: Boolean = false) = EditText(this).apply {
    this.hint = hint; setText(v); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
    if (pw) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
}
