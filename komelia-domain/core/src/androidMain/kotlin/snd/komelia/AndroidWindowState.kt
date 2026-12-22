package snd.komelia

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager.LayoutParams
import androidx.core.view.WindowInsetsCompat.Type.navigationBars
import androidx.core.view.WindowInsetsCompat.Type.statusBars
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
import androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import snd.komelia.settings.model.ReaderOrientation

class AndroidWindowState(
    private val activity: StateFlow<Activity?>,
) : AppWindowState {
    override val isFullscreen = MutableStateFlow(false)

    override fun setFullscreen(enabled: Boolean) {
        val activity = this.activity.value ?: return
        val insetsController = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        if (enabled) {
            insetsController.hide(statusBars() or navigationBars())
            insetsController.systemBarsBehavior = BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            isFullscreen.value = true
        } else {
            insetsController.show(statusBars() or navigationBars())
            insetsController.systemBarsBehavior = BEHAVIOR_DEFAULT
            isFullscreen.value = false

        }
    }

    override fun setKeepScreenOn(enabled: Boolean) {
        val window = this.activity.value?.window ?: return
        if (enabled) window.addFlags(LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun setOrientation(orientation: ReaderOrientation) {
        val activity = this.activity.value ?: return
        // Changing orientation recreates the activity. The request outlives the old instance, so letting
        // its disposed UI reset the orientation here would undo the lock and rotate the screen back and forth
        if (activity.isChangingConfigurations) return

        val requested = when (orientation) {
            ReaderOrientation.SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            ReaderOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        if (activity.requestedOrientation != requested) activity.requestedOrientation = requested
    }

    override fun setScreenBrightness(brightness: Float?) {
        val window = this.activity.value?.window ?: return
        window.attributes = window.attributes.apply {
            // 0 can turn the backlight off completely on some devices
            screenBrightness = brightness?.coerceIn(0.01f, 1f) ?: LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }
}
