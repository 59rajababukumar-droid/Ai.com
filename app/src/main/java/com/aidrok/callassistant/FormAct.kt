package com.aidrok.callassistant
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.*

data class F(val key: String, val label: String, val def: Any = "")

class FormAct : Activity() {
    companion object {
        val specs = mapOf(
            "gemini" to listOf(F("api_key", "Gemini API Key"), F("model", "Model", "gemini-2.0-flash"), F("ai_name", "AI Assistant Name", "AI DROK असिस्टेंट"),
                F("owner", "Owner Name", "Raja Babu Kumar"), F("lang", "Language: hi या en", "hi"), F("voice_speed", "Voice Speed (0.5 - 2.0)", "1.0"), F("greeting", "AI Greeting Message (खाली = डिफ़ॉल्ट; AI होने की जानकारी रखें)")),
            "auto" to listOf(F("auto_on", "Auto Answer ON/OFF", true), F("ring", "Ring Duration (सेकंड)", "10"), F("unknown_on", "Unknown/Hidden नंबर पर भी उठाएँ", true),
                F("delivery_on", "Delivery Mode ON/OFF", true), F("report_on", "Call Report ON/OFF", true)),
            "delivery" to listOf(F("d_name", "Delivery Name"), F("d_receiver", "Receiver Name"), F("d_mobile", "Mobile Number"), F("d_house", "House Address"), F("d_village", "Village"),
                F("d_po", "Post Office"), F("d_district", "District"), F("d_state", "State"), F("d_pin", "PIN Code"), F("d_instr", "Delivery Instructions")))
        val titles = mapOf("gemini" to "Gemini AI Settings", "auto" to "Auto Call Settings", "delivery" to "Delivery Address")
    }
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); Store.init(this)
        val kind = intent.getStringExtra("k")!!
        val ll = screen(titles[kind]!!); val views = mutableListOf<Pair<F, View>>()
        for (f in specs[kind]!!) {
            val v: View = if (f.def is Boolean) Switch(this).apply { text = f.label; setTextColor(-1); isChecked = Store.b(f.key, f.def) }
            else { ll.addView(tv(f.label, 13)); edit(f.label, Store.s(f.key, f.def as String), f.key == "api_key") }
            ll.addView(v); views.add(f to v)
        }
        val save = {
            for ((f, v) in views) Store.put(f.key, if (v is Switch) v.isChecked else (v as EditText).text.toString().trim())
        }
        ll.addView(btn("💾 Save") { save(); Toast.makeText(this, "सेव हो गया ✅", Toast.LENGTH_SHORT).show() })
        if (kind == "gemini") ll.addView(btn("🔌 API Connection Test") {
            save(); Toast.makeText(this, "टेस्ट हो रहा है...", Toast.LENGTH_SHORT).show()
            Thread { val r = Gemini.call("Reply with the single word OK", org.json.JSONArray().put(msg("user", "ping")))
                runOnUiThread { Toast.makeText(this, if (r.startsWith("ERR")) "❌ $r" else "✅ कनेक्शन सफल: $r", Toast.LENGTH_LONG).show() } }.start()
        })
        if (kind == "auto") {
            ll.addView(tv("ℹ️ Trusted Contacts और Emergency नंबरों पर AI कभी कॉल नहीं उठाता।\nℹ️ कॉल Speaker पर होती है; Android कॉल-ऑडियो सीधे ऐप को नहीं देता, इसलिए आवाज़ माइक/स्पीकर से जाती है (क्वालिटी फोन पर निर्भर)।", 13, "#8FA8D8"))
            ll.addView(btn("🗑️ सारा डेटा डिलीट करें") {
                AlertDialog.Builder(this).setMessage("सभी सेटिंग, कॉन्टैक्ट और रिपोर्ट मिट जाएँगी।").setPositiveButton("डिलीट") { _, _ -> Store.wipe(); finish() }.setNegativeButton("रद्द", null).show()
            })
        }
    }
}
