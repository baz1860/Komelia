package snd.komelia

import kotlinx.coroutines.flow.Flow
import snd.komelia.settings.model.ReaderOrientation

interface AppWindowState {
    val isFullscreen: Flow<Boolean>
    fun setFullscreen(enabled: Boolean)

    /** Prevents the screen from turning off while enabled. No-op on platforms without screen timeout control. */
    fun setKeepScreenOn(enabled: Boolean) {}

    /** Locks screen orientation. [ReaderOrientation.SYSTEM] restores the default behaviour. */
    fun setOrientation(orientation: ReaderOrientation) {}

    /** Overrides window brightness in the 0..1 range. `null` restores the system brightness. */
    fun setScreenBrightness(brightness: Float?) {}
}