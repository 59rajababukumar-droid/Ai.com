package com.aidrok.callassistant
import android.app.*
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telecom.*

object Calls { var current: Call? = null; var ai = false; var listener: (() -> Unit)? = null; fun notify() { listener?.invoke() } }

@Suppress("DEPRECATION")
class CallService : InCallService() {
    private val h = Handler(Looper.getMainLooper())

    override fun onCallAdded(call: Call) {
        Store.init(this); Calls.current = call
        val num = call.details.handle?.schemeSpecificPart
        call.registerCallback(object : Call.Callback() {
            override fun onStateChanged(c: Call, s: Int) {
                if (s != Call.STATE_RINGING) getSystemService(NotificationManager::class.java).cancel(1)
                if (s == Call.STATE_ACTIVE && Calls.ai) setAudioRoute(CallAudioState.ROUTE_SPEAKER)
                if (s == Call.STATE_DISCONNECTED) { if (Calls.ai) { Calls.ai = false; Brain.stop() }; if (Calls.current == c) Calls.current = null }
                Calls.notify()
            }
        })
        if (call.state == Call.STATE_RINGING) {
            showUi(num)
            val ring = (Store.s("ring", "10").toLongOrNull() ?: 10L) * 1000
            if (shouldAnswer(num)) h.postDelayed({
                if (call.state == Call.STATE_RINGING) {
                    Calls.ai = true; call.answer(VideoProfile.STATE_AUDIO_ONLY)
                    setAudioRoute(CallAudioState.ROUTE_SPEAKER); Brain.start(this, num)
                }
            }, ring)
        } else startActivity(Intent(this, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Calls.notify()
    }

    override fun onCallRemoved(call: Call) { if (Calls.current == call) Calls.current = null; Calls.notify() }

    private fun shouldAnswer(n: String?): Boolean {
        if (!Store.b("auto_on", true)) return false
        if (n.isNullOrBlank()) return Store.b("unknown_on", true)
        if (n in setOf("112", "100", "101", "102", "108", "911", "999")) return false
        return !Store.trusted(n)
    }

    private fun showUi(n: String?) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("call", "Incoming calls", NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val nt = Notification.Builder(this, "call").setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("Incoming call").setContentText(n ?: "Unknown").setCategory(Notification.CATEGORY_CALL)
            .setContentIntent(pi).setFullScreenIntent(pi, true).setOngoing(true).build()
        nm.notify(1, nt)
    }
}
