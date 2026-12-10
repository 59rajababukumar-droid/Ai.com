package com.aidrok.callassistant
import android.content.Context
import android.content.Intent
import android.os.*
import android.speech.*
import android.speech.tts.*
import org.json.*
import java.util.Locale

object Brain {
    private var tts: TextToSpeech? = null
    private var sr: SpeechRecognizer? = null
    private var active = false; private var silence = 0
    private var hist = JSONArray(); private val log = StringBuilder()
    private var number = ""
    private lateinit var ctx: Context
    private val h = Handler(Looper.getMainLooper())
    private fun hi() = Store.s("lang", "hi") == "hi"

    fun start(c: Context, num: String?) {
        ctx = c.applicationContext; number = num ?: "Unknown"; active = true; silence = 0; hist = JSONArray(); log.setLength(0)
        tts = TextToSpeech(ctx) { st ->
            if (st != TextToSpeech.SUCCESS) return@TextToSpeech
            val t = tts!!; val loc = if (hi()) Locale("hi", "IN") else Locale("en", "IN")
            t.language = loc; t.setSpeechRate(Store.s("voice_speed", "1.0").toFloatOrNull() ?: 1f)
            t.voices?.firstOrNull { v -> v.locale.language == loc.language && v.name.lowercase().let { it.contains("female") || it.contains("-f") } }?.let { t.voice = it }
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onError(id: String?) {}
                override fun onDone(id: String?) { h.post { if (active && !log.endsWith("[END]\n")) listen() } }
            })
            val ai = Store.s("ai_name", "AI DROK असिस्टेंट")
            val g = Store.s("greeting").ifBlank {
                if (hi()) "नमस्ते! मैं $ai बोल रही हूँ, एक AI असिस्टेंट। आप किससे बात करना चाहते हैं?"
                else "Hello! I am $ai, an AI assistant. Who would you like to speak to?"
            }
            say(g)
        }
    }

    private fun say(t: String) { log.append("AI: $t\n"); tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u" + System.nanoTime()) }

    private fun listen() {
        if (!active) return
        sr?.destroy(); sr = SpeechRecognizer.createSpeechRecognizer(ctx)
        sr!!.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(b: Bundle?) {}
            override fun onEvent(t: Int, b: Bundle?) {}
            override fun onError(e: Int) {
                if (!active) return
                if (++silence >= 3) { log.append("[END]\n"); say(if (hi()) "आवाज़ नहीं आ रही है। कृपया बाद में कॉल करें। धन्यवाद।" else "I cannot hear you. Please call again later. Thank you.") }
                else h.postDelayed({ listen() }, 500)
            }
            override fun onResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) onError(7) else reply(t)
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (hi()) "hi-IN" else "en-IN")
        sr!!.startListening(i)
    }

    private fun reply(t: String) {
        silence = 0; log.append("Caller: $t\n"); hist.put(msg("user", t))
        val snap = JSONArray(hist.toString())
        Thread {
            val r = Gemini.call(sysPrompt(), snap)
            h.post {
                if (!active) return@post
                if (r.startsWith("ERR:")) say(if (hi()) "माफ़ कीजिए, तकनीकी समस्या है। कृपया अपना संदेश बताइए, मैं मालिक तक पहुँचा दूँगी।" else "Sorry, a technical issue. Please leave your message and I will pass it on.")
                else { hist.put(msg("model", r)); say(r) }
            }
        }.start()
    }

    private fun sysPrompt(): String {
        val owner = Store.s("owner", "the owner"); val ai = Store.s("ai_name", "AI DROK Assistant")
        val del = if (Store.b("delivery_on", true))
            "Saved delivery details. Share the address ONLY if the caller is clearly a delivery person asking about an order AND the order name matches Receiver/Delivery name; ask them to verify it. Otherwise politely decline. Receiver=${Store.s("d_receiver")}; DeliveryName=${Store.s("d_name")}; Mobile=${Store.s("d_mobile")}; House=${Store.s("d_house")}; Village=${Store.s("d_village")}; PostOffice=${Store.s("d_po")}; District=${Store.s("d_district")}; State=${Store.s("d_state")}; PIN=${Store.s("d_pin")}; Instructions=${Store.s("d_instr")}."
        else "Delivery mode is OFF: never share any address."
        return "You are $ai, a female AI call assistant answering phone calls for $owner. Speak ${if (hi()) "Hindi (Devanagari)" else "English"}, 1-2 short sentences per turn, polite. Always be honest that you are an AI; never claim to be human. Ask one at a time: caller's name, place, who they want, relation, purpose, any urgent message. Never reveal $owner's private info (phone numbers, contacts, location, schedule). $del When finished, thank the caller and say the message will be passed on."
    }

    fun stop() {
        if (!active) return
        active = false; sr?.destroy(); tts?.shutdown()
        if (!Store.b("report_on", true)) return
        val transcript = log.toString().replace("[END]\n", ""); val num = number
        Thread {
            val r = Gemini.call("You write call reports. Reply ONLY with a JSON object, no markdown.",
                JSONArray().put(msg("user", "Keys: name, place, purpose, message, summary, delivery, questions (all strings, in the call language; empty if unknown). Transcript:\n$transcript")))
            val o = try { JSONObject(r.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()) } catch (e: Exception) { JSONObject().put("summary", transcript) }
            o.put("number", num).put("ts", System.currentTimeMillis()).put("transcript", transcript)
            Store.addReport(o)
        }.start()
    }
}
