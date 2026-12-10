package com.aidrok.callassistant
import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Bundle
import android.widget.*

class MainActivity : Activity() {
    private fun open(k: String, cls: Class<*>) = startActivity(Intent(this, cls).putExtra("k", k))
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); Store.init(this); setContentView(R.layout.activity_main)
        val need = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.READ_PHONE_STATE, Manifest.permission.POST_NOTIFICATIONS)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 0)
        val sw = findViewById<Switch>(R.id.swAuto)
        sw.isChecked = Store.b("auto_on", true); sw.setOnCheckedChangeListener { _, v -> Store.put("auto_on", v); refresh() }
        findViewById<Button>(R.id.btnRole).setOnClickListener {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_DIALER)) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), 1)
            else Toast.makeText(this, "यह फोन Default Phone App बदलने की अनुमति नहीं देता", Toast.LENGTH_LONG).show()
        }
        findViewById<Button>(R.id.btnTrusted).setOnClickListener { open("contacts", ListAct::class.java) }
        findViewById<Button>(R.id.btnHistory).setOnClickListener { open("history", ListAct::class.java) }
        findViewById<Button>(R.id.btnDelivery).setOnClickListener { open("delivery", FormAct::class.java) }
        findViewById<Button>(R.id.btnGemini).setOnClickListener { open("gemini", FormAct::class.java) }
        findViewById<Button>(R.id.btnAuto).setOnClickListener { open("auto", FormAct::class.java) }
        findViewById<Button>(R.id.btnAi).setOnClickListener {
            Toast.makeText(this, "Auto Answer " + (if (Store.b("auto_on", true)) "चालू है" else "बंद है") + " — सेटिंग Auto Call Settings में", Toast.LENGTH_LONG).show(); open("auto", FormAct::class.java)
        }
    }
    override fun onResume() { super.onResume(); refresh() }
    override fun onActivityResult(r: Int, c: Int, d: Intent?) { super.onActivityResult(r, c, d); refresh() }
    private fun refresh() {
        val held = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)
        val net = getSystemService(ConnectivityManager::class.java).activeNetwork != null
        val on = Store.b("auto_on", true)
        findViewById<TextView>(R.id.tvStatus).text = "AI Assistant: " + (if (on && held) "🟢 सक्रिय" else "🔴 निष्क्रिय") +
            "\nDefault Phone App: " + (if (held) "✅ हाँ" else "⚠️ नहीं (Auto Answer के लिए ज़रूरी)") +
            "\nइंटरनेट: " + (if (net) "✅ जुड़ा" else "❌ नहीं") + "\nAPI Key: " + (if (Store.s("api_key").isBlank()) "❌ नहीं डाली" else "✅ डाली गई")
        val rep = Store.arr("reports"); val t0 = System.currentTimeMillis() - 86400000L
        val today = (0 until rep.length()).count { rep.getJSONObject(it).optLong("ts") > t0 }
        findViewById<TextView>(R.id.tvStats).text = "कुल कॉल: ${rep.length()}   आज: $today\nTrusted Contacts: ${Store.arr("contacts").length()}\nDelivery Address: " + (if (Store.s("d_house").isBlank()) "सेट नहीं" else "सेट है")
        findViewById<Button>(R.id.btnRole).visibility = if (held) android.view.View.GONE else android.view.View.VISIBLE
    }
}
