package com.example.projectgamecorporats

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.annotation.RawRes

class SoundManager private constructor(private val context: Context) {

    enum class BgmType {
        NONE,
        MENU,
        GAME,
        WIN,
        LOSE
    }

    private val sfxAudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(sfxAudioAttributes)
        .build()

    private var cardSwipeSoundId: Int = 0
    private var isCardSwipeLoaded: Boolean = false
    private var pendingSwipePlay: Boolean = false

    private var mediaPlayer: MediaPlayer? = null
    private var currentBgm: BgmType = BgmType.NONE
    private var currentBgmResId: Int = 0
    private var currentLooping: Boolean = true

    var sfxEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                pendingSwipePlay = false
                soundPool.autoPause()
            } else {
                soundPool.autoResume()
            }
        }

    var bgmEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                pauseBgm()
            } else if (currentBgm != BgmType.NONE && currentBgmResId != 0) {
                resumeBgm()
            }
        }

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == cardSwipeSoundId) {
                isCardSwipeLoaded = true
                if (pendingSwipePlay && sfxEnabled) {
                    pendingSwipePlay = false
                    playSwipeNow()
                }
            }
        }
        cardSwipeSoundId = soundPool.load(context, R.raw.card_swipe, 1)
    }

    fun playCardSwipe() {
        if (!sfxEnabled) return
        if (isCardSwipeLoaded && cardSwipeSoundId != 0) {
            playSwipeNow()
        } else {
            pendingSwipePlay = true
        }
    }

    private fun playSwipeNow() {
        soundPool.play(cardSwipeSoundId, 0.9f, 0.9f, 1, 0, 1.0f)
    }

    fun playMenuTheme() {
        playBgm(BgmType.MENU, R.raw.menu_theme, looping = true)
    }

    fun playGameTheme() {
        playBgm(BgmType.GAME, R.raw.game_theme, looping = true)
    }

    fun playWinTheme() {
        playBgm(BgmType.WIN, R.raw.win_theme, looping = false)
    }

    fun playLoseTheme() {
        playBgm(BgmType.LOSE, R.raw.lose_theme, looping = false)
    }

    private fun playBgm(type: BgmType, @RawRes resId: Int, looping: Boolean) {
        Log.d("SoundManager", "playBgm: type=$type, current=$currentBgm, looping=$looping")
        val sameTrack = currentBgm == type && currentBgmResId == resId
        currentBgm = type
        currentBgmResId = resId
        currentLooping = looping

        if (!bgmEnabled) return

        val existing = mediaPlayer
        if (sameTrack && existing != null) {
            try {
                if (existing.isPlaying) {
                    return
                }
                existing.start()
                return
            } catch (e: IllegalStateException) {
                Log.w("SoundManager", "Existing player invalid for $type, recreating", e)
                releaseMediaPlayer()
            }
        }

        startBgmInternal(type, resId, looping = looping)
    }

    private fun startBgmInternal(
        type: BgmType,
        @RawRes resId: Int,
        looping: Boolean
    ) {
        val nextPlayer = MediaPlayer.create(context, resId)
        if (nextPlayer == null) {
            Log.e("SoundManager", "MediaPlayer.create returned NULL for $type (resId=$resId)")
            return
        }

        releaseMediaPlayer()
        nextPlayer.isLooping = looping
        nextPlayer.setVolume(0.55f, 0.55f)
        nextPlayer.setOnErrorListener { _, what, extra ->
            Log.e("SoundManager", "MediaPlayer error on $type: what=$what extra=$extra")
            releaseMediaPlayer()
            true
        }
        nextPlayer.start()
        mediaPlayer = nextPlayer
        Log.d("SoundManager", "Started BGM: $type (looping=$looping)")
    }

    fun pauseBgm() {
        soundPool.autoPause()
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                player.pause()
                Log.d("SoundManager", "Paused BGM: $currentBgm")
            }
        } catch (e: IllegalStateException) {
            Log.w("SoundManager", "Error pausing BGM", e)
            releaseMediaPlayer()
        }
    }

    fun resumeBgm() {
        if (sfxEnabled) {
            soundPool.autoResume()
        }
        if (!bgmEnabled) return
        val existing = mediaPlayer
        if (existing != null) {
            try {
                if (!existing.isPlaying) {
                    existing.start()
                    Log.d("SoundManager", "Resumed BGM: $currentBgm")
                }
                return
            } catch (e: IllegalStateException) {
                Log.w("SoundManager", "Error resuming BGM, recreating", e)
                releaseMediaPlayer()
            }
        }
        if (currentBgm != BgmType.NONE && currentBgmResId != 0) {
            startBgmInternal(currentBgm, currentBgmResId, looping = currentLooping)
        }
    }

    fun stopBgm() {
        currentBgm = BgmType.NONE
        currentBgmResId = 0
        releaseMediaPlayer()
    }

    private fun releaseMediaPlayer() {
        mediaPlayer?.run {
            try {
                if (isPlaying) stop()
            } catch (_: IllegalStateException) {
            }
            release()
        }
        mediaPlayer = null
    }

    companion object {
        @Volatile
        private var instance: SoundManager? = null

        fun get(context: Context): SoundManager {
            return instance ?: synchronized(this) {
                instance ?: SoundManager(context.applicationContext).also { instance = it }
            }
        }
    }
}