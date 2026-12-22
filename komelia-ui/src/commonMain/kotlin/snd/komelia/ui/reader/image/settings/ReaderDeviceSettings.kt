package snd.komelia.ui.reader.image.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.Res
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.reader_image_custom_brightness
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.reader_image_custom_brightness_desc
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.reader_image_orientation
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.reader_image_orientation_landscape
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.reader_image_orientation_portrait
import io.github.snd_r.komelia.ui.komelia_ui.generated.resources.reader_image_orientation_system
import org.jetbrains.compose.resources.stringResource
import snd.komelia.settings.model.ReaderOrientation
import snd.komelia.ui.LocalPlatform
import snd.komelia.ui.common.components.AppSliderDefaults
import snd.komelia.ui.common.components.SwitchWithLabel
import snd.komelia.ui.platform.PlatformType
import snd.komelia.ui.reader.image.ReaderState
import kotlin.math.roundToInt

/** Orientation lock and brightness override. Only shown on mobile, where the app can control them */
@Composable
fun ReaderDeviceSettings(state: ReaderState, modifier: Modifier = Modifier) {
    if (LocalPlatform.current != PlatformType.MOBILE) return

    val selectedOrientation = state.orientation.collectAsState().value
    val customBrightnessEnabled = state.customBrightnessEnabled.collectAsState().value
    val brightness = state.brightness.collectAsState().value

    Column(modifier = modifier) {
        Column(Modifier.padding(horizontal = 10.dp)) {
            Text(stringResource(Res.string.reader_image_orientation))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReaderOrientation.entries.forEach { orientation ->
                    InputChip(
                        selected = orientation == selectedOrientation,
                        onClick = { state.onOrientationChange(orientation) },
                        label = {
                            Text(
                                stringResource(
                                    when (orientation) {
                                        ReaderOrientation.SYSTEM -> Res.string.reader_image_orientation_system
                                        ReaderOrientation.PORTRAIT -> Res.string.reader_image_orientation_portrait
                                        ReaderOrientation.LANDSCAPE -> Res.string.reader_image_orientation_landscape
                                    }
                                )
                            )
                        }
                    )
                }
            }
        }

        SwitchWithLabel(
            checked = customBrightnessEnabled,
            onCheckedChange = state::onCustomBrightnessEnabledChange,
            label = { Text(stringResource(Res.string.reader_image_custom_brightness)) },
            supportingText = { Text(stringResource(Res.string.reader_image_custom_brightness_desc)) },
            contentPadding = PaddingValues(horizontal = 10.dp)
        )
        AnimatedVisibility(customBrightnessEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Text(
                    "${(brightness * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.width(50.dp)
                )
                Slider(
                    value = brightness,
                    onValueChange = state::onBrightnessChange,
                    onValueChangeFinished = state::onBrightnessChangeFinished,
                    valueRange = 0.01f..1f,
                    colors = AppSliderDefaults.colors()
                )
            }
        }
    }
}
