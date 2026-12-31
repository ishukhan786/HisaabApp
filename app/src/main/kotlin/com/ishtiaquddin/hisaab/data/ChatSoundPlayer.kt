package com.ishtiaquddin.hisaab.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.ishtiaquddin.hisaab.R

/**
 * Lightweight preloaded [SoundPool] player for unique Hisaab Chat tones:
 * - Incoming chat message chime
 * - Voice note recording start pip
 * - Voice note send confirmation pip
 */
class ChatSoundPlayer(context: Context) {
    private val appCtx = context.applicationContext
    private val soundPool: SoundPool? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()
    }.getOrNull()

    private val incomingId: Int = runCatching {
        soundPool?.load(appCtx, R.raw.tone_chat_incoming, 1) ?: 0
    }.getOrDefault(0)

    private val voiceStartId: Int = runCatching {
        soundPool?.load(appCtx, R.raw.tone_voice_start, 1) ?: 0
    }.getOrDefault(0)

    private val voiceSendId: Int = runCatching {
        soundPool?.load(appCtx, R.raw.tone_voice_send, 1) ?: 0
    }.getOrDefault(0)

    private val pinUnlockId: Int = runCatching {
        soundPool?.load(appCtx, R.raw.tone_pin_unlock, 1) ?: 0
    }.getOrDefault(0)

    private fun canPlayTone(): Boolean {
        if (isMuted(appCtx)) return false
        val am = runCatching { appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
        return am == null || isRingerNormal(am.ringerMode)
    }

    fun playIncomingMessage() {
        if (canPlayTone() && incomingId != 0) {
            runCatching { soundPool?.play(incomingId, 0.95f, 0.95f, 1, 0, 1.0f) }
        }
    }

    fun playVoiceStart() {
        if (canPlayTone() && voiceStartId != 0) {
            runCatching { soundPool?.play(voiceStartId, 0.95f, 0.95f, 1, 0, 1.0f) }
        }
    }

    fun playVoiceSend() {
        if (canPlayTone() && voiceSendId != 0) {
            runCatching { soundPool?.play(voiceSendId, 0.95f, 0.95f, 1, 0, 1.0f) }
        }
    }

    fun playPinUnlock() {
        if (canPlayTone() && pinUnlockId != 0) {
            runCatching { soundPool?.play(pinUnlockId, 0.85f, 0.85f, 1, 0, 1.0f) }
        }
    }

    fun release() {
        runCatching { soundPool?.release() }
    }

    companion object {
        private const val PREFS_NAME = "hisaab_chat_sound_prefs"
        private const val KEY_MUTED = "chat_sounds_muted"

        fun isRingerNormal(ringerMode: Int): Boolean = ringerMode == AudioManager.RINGER_MODE_NORMAL

        fun isMuted(context: Context): Boolean {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getBoolean(KEY_MUTED, false)
        }

        fun setMuted(context: Context, muted: Boolean) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putBoolean(KEY_MUTED, muted).apply()
        }
    }
}
