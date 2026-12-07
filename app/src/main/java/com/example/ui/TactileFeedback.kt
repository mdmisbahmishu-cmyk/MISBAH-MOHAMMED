package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Tactile UI Sound & Haptic feedback controller so every tap, row add/delete,
 * rail toggle, paper scan, and bill save gives crisp audible + physical confirmation.
 */
@Stable
class TactileFeedbackController(
    private val context: Context,
    private val view: View,
    private val haptic: HapticFeedback
) {
    var soundEnabled by mutableStateOf(true)

    private val audioManager: AudioManager? = runCatching {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_SYSTEM, 42)
    }.getOrNull()

    fun playTap() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!soundEnabled) return
        runCatching {
            view.playSoundEffect(SoundEffectConstants.CLICK)
        }
        runCatching {
            audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.45f)
        }
    }

    fun playRailToggle() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!soundEnabled) return
        runCatching {
            audioManager?.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_RIGHT, 0.55f)
        }
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
        }
    }

    fun playAddRow() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!soundEnabled) return
        runCatching {
            audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.6f)
        }
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 55)
        }
    }

    fun playDeleteRow() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!soundEnabled) return
        runCatching {
            audioManager?.playSoundEffect(AudioManager.FX_KEYPRESS_DELETE, 0.6f)
        }
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 65)
        }
    }

    fun playSuccess() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!soundEnabled) return
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 110)
        }
    }

    fun toggleSound(): Boolean {
        soundEnabled = !soundEnabled
        if (soundEnabled) {
            playAddRow()
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        return soundEnabled
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}

val LocalTactileFeedback = compositionLocalOf<TactileFeedbackController?> { null }

@Composable
fun ProvideTactileFeedback(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val controller = remember(context, view, haptic) {
        TactileFeedbackController(context, view, haptic)
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    CompositionLocalProvider(LocalTactileFeedback provides controller) {
        content()
    }
}
