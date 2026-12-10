package com.aidrok.callassistant
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.widget.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class ListAct : Activity() {
    private lateinit var ll: LinearLayout
    private val kind by lazy { intent.getStringExtra("k")!! }
    private val cf = listOf("mobile" to "मोबाइल नंबर", "name" to "नाम", "address" to "पूरा एड्रेस", "city_pin" to "शहर और पिन कोड", "relation" to "संबंध", "extra" to "अतिरिक्त जानकारी")
    override fun onCreate(s: Bundle?) { super.onCreate(s); Store.init(this); ll = screen(if (kind == "contacts") "Trusted Contacts" else "Call History & Reports") }
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        while (ll.childCount > 1) ll.removeViewAt(1)
        val key = if (kind == "contacts") "contacts" else "reports"
        if (kind == "contacts") { ll.addView(tv("इन नंबरों पर AI कॉल नहीं उठाएगा।", 13)); ll.addView(btn("➕ नया Contact") { form(-1) }) }
        val a = Store.arr(key)
        if (a.length() == 0) ll.addView(tv("अभी कुछ नहीं है।"))
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val t = if (kind == "contacts") "${o.optString("name")}\n${o.optString("mobile")} • ${o.optString("relation")}"
                    else "${o.optString("name").ifBlank { o.optString("number") }}\n${date(o.optLong("ts"))} • ${o.optString("purpose")}"
            ll.addView(tv(t, 16, "#FFFFFF").apply { setBackgroundColor(0xFF0A1A44.toInt()); setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { if (kind == "contacts") pick(i) else detail(i, o) } })
        }
    }
    private fun date(t: Long) = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(t))

    private fun pick(i: Int) = AlertDialog.Builder(this).setItems(arrayOf("Edit", "Delete")) { _, w -> if (w == 0) form(i) else del("contacts", i) }.show()
    private fun del(key: String, i: Int) { val a = Store.arr(key); a.remove(i); Store.put(key, a.toString()); render() }

    private fun detail(i: Int, o: JSONObject) {
        val m = "नंबर: ${o.optString("number")}\nसमय: ${date(o.optLong("ts"))}\nनाम: ${o.optString("name")}\nजगह: ${o.optString("place")}\nसवाल: ${o.optString("questions")}\nउद्देश्य: ${o.optString("purpose")}\nसंदेश: ${o.optString("message")}\nसारांश: ${o.optString("summary")}\nडिलीवरी: ${o.optString("delivery")}"
        AlertDialog.Builder(this).setMessage(m).setPositiveButton("Delete") { _, _ -> del("reports", i) }.setNegativeButton("बंद", null).show()
    }

    private fun form(idx: Int) {
        val a = Store.arr("contacts"); val o = if (idx >= 0) a.getJSONObject(idx) else JSONObject()
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL; box.setPadding(dp(16), dp(8), dp(16), 0)
        val es = cf.map { (k, l) -> edit(l, o.optString(k)).also { it.setTextColor(0xFF000000.toInt()); box.addView(it) } }
        AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(box) }).setPositiveButton("Save") { _, _ ->
            val n = JSONObject(); cf.forEachIndexed { j, (k, _) -> n.put(k, es[j].text.toString().trim()) }
            if (n.getString("mobile").isBlank()) { Toast.makeText(this, "मोबाइल नंबर ज़रूरी है", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
            if (idx >= 0) a.put(idx, n) else a.put(n)
            Store.put("contacts", a.toString()); render()
        }.setNegativeButton("रद्द", null).show()
    }
}
