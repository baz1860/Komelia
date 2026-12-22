package snd.komelia.ui.reader.image.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import snd.komelia.settings.model.ReaderOrientation
import snd.komelia.settings.model.ReaderType
import snd.komelia.ui.LocalPlatform
import snd.komelia.ui.LocalWindowState
import snd.komelia.ui.platform.PlatformType
import snd.komelia.ui.reader.image.ReaderState

/**
 * Applies screen timeout, orientation, brightness and haptics settings while the reader is shown
 * and restores system defaults once it's closed.
 *
 * @param rotateWidePages wide page rotation in paged mode only works in portrait,
 * so it takes priority over the selected orientation
 */
@Composable
fun ReaderDeviceEffects(state: ReaderState, rotateWidePages: Boolean) {
    if (LocalPlatform.current != PlatformType.MOBILE) return

    val windowState = LocalWindowState.current
    val readerType by state.readerType.collectAsState()
    val keepScreenOn by state.keepScreenOn.collectAsState()
    val selectedOrientation by state.orientation.collectAsState()
    val customBrightnessEnabled by state.customBrightnessEnabled.collectAsState()
    val brightness by state.brightness.collectAsState()
    val pageTurnHaptics by state.pageTurnHaptics.collectAsState()

    val orientation =
        if (rotateWidePages && readerType == ReaderType.PAGED) ReaderOrientation.PORTRAIT
        else selectedOrientation

    // changes are applied without resetting to defaults in between to avoid flickering
    LaunchedEffect(windowState, keepScreenOn) { windowState.setKeepScreenOn(keepScreenOn) }
    LaunchedEffect(windowState, orientation) { windowState.setOrientation(orientation) }
    LaunchedEffect(windowState, customBrightnessEnabled, brightness) {
        windowState.setScreenBrightness(if (customBrightnessEnabled) brightness else null)
    }
    DisposableEffect(windowState) {
        onDispose {
            windowState.setKeepScreenOn(false)
            windowState.setOrientation(ReaderOrientation.SYSTEM)
            windowState.setScreenBrightness(null)
        }
    }

    // continuous mode emits page changes during scrolling, which would cause constant vibration
    val hapticsEnabled = pageTurnHaptics && readerType != ReaderType.CONTINUOUS
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(hapticsEnabled, haptics) {
        if (hapticsEnabled) {
            state.pageChangeFlow.collect { haptics.performHapticFeedback(HapticFeedbackType.ContextClick) }
        }
    }
}
