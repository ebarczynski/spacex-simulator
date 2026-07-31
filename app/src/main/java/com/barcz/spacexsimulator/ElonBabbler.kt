package com.barcz.spacexsimulator

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.Random

/**
 * Manages TTS for Elon's babbling.
 * Cycles through a list of Elon-style catchphrases, with "Mars I cooome!" as the star.
 */
class ElonBabbler(ctx: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ready = false
    private val rng = Random()

    /** Classic Elon-isms + Mars obsession */
    private val phrases = listOf(
        "Mars! I cooome!",
        "Mars, I'm coming for you, baby!",
        "To Mars and beyond! Hehehe!",
        "Nuke Mars! Wait, no — love Mars! Hehe!",
        "We're making life multi-planetary! Woohoo!",
        "Pedantry 101! I mean, mars!",
        "Red planet, here I come!",
        "Fuel is just a number, like my tweets at 3 AM!",
        "I am a puppet of Mars! Pull my strings!",
        "Mars needs people. Mars needs me. Mars needs snacks!",
        "Cybertruck on Mars when?",
        "The Earth is just a backup planet anyway!",
        "I will not rest until I see Martian sunsets!",
        "Mars, mars, mars! Did I mention mars?",
        "Rocket go brrr! Mars here we come!",
        "Just another Tuesday on the way to Mars!",
    )

    /** Phrases for specific game events */
    private val crashPhrases = listOf(
        "Well, that was rapid unscheduled disassembly!",
        "At least the explosion was content!",
        "Boom! Mars will wait.",
        "I regret nothing! Mars is patient!",
    )

    private val winPhrases = listOf(
        "Mars! I made it! I'm basically a Martian now!",
        "We did it! Multi-planetary life achieved!",
        "Mars smells like iron and victory!",
        "I claim this planet in the name of memes!",
    )

    private val fuelLowPhrases = listOf(
        "Fuel? Who needs fuel? I have dreams!",
        "I should have charged at a Supercharger!",
        "The rocket's hungry! Feed it!",
        "Mars is far when you're out of gas!",
    )

    var onSpeechStart: (() -> Unit)? = null
    var onSpeechEnd: (() -> Unit)? = null

    init {
        tts = TextToSpeech(ctx, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            // Try to set a slightly higher pitch for caricature effect
            tts?.setPitch(0.85f)
            tts?.setSpeechRate(1.1f)
            ready = true
            // Announce ready
            tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    onSpeechStart?.invoke()
                }
                override fun onDone(utteranceId: String?) {
                    onSpeechEnd?.invoke()
                }
                override fun onError(utteranceId: String?) {}
            })
        }
    }

    fun sayRandom() {
        if (!ready) return
        val phrase = phrases[rng.nextInt(phrases.size)]
        speak(phrase)
    }

    fun sayCrash() {
        if (!ready) return
        speak(crashPhrases[rng.nextInt(crashPhrases.size)])
    }

    fun sayWin() {
        if (!ready) return
        speak(winPhrases[rng.nextInt(winPhrases.size)])
    }

    fun sayFuelLow() {
        if (!ready) return
        speak(fuelLowPhrases[rng.nextInt(fuelLowPhrases.size)])
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "elon_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
