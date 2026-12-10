package com.aidrok.callassistant
import android.app.Activity
import android.os.Bundle
import android.telecom.Call
import android.widget.*

class InCallActivity : Activity() {
    private lateinit var info: TextView; private lateinit var ans: Button; private lateinit var end: Button
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); setShowWhenLocked(true); setTurnScreenOn(true)
        val ll = screen("📞 कॉल")
        info = ll.tv("", 20, "#FFFFFF"); ll.addView(info)
        ans = ll.btn("✅ उठाएँ") { Calls.current?.answer(0) }; ll.addView(ans)
        end = ll.btn("❌ काटें") { Calls.current?.let { if (it.state == Call.STATE_RINGING) it.reject(false, null) else it.disconnect() } }; ll.addView(end)
    }
    override fun onResume() { super.onResume(); Calls.listener = { refresh() }; refresh() }
    override fun onPause() { super.onPause(); Calls.listener = null }
    private fun refresh() {
        val c = Calls.current ?: run { finish(); return }
        val st = when (c.state) { Call.STATE_RINGING -> "रिंग हो रही है"; Call.STATE_ACTIVE -> "कॉल चालू"; Call.STATE_DIALING -> "डायल हो रहा है"; else -> "..." }
        info.text = (c.details.handle?.schemeSpecificPart ?: "Unknown") + "\n" + st + if (Calls.ai) "\n🤖 AI असिस्टेंट कॉल संभाल रहा है" else ""
        ans.visibility = if (c.state == Call.STATE_RINGING) android.view.View.VISIBLE else android.view.View.GONE
    }
}
