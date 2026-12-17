package inc.flide.vim8.app.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import inc.flide.vim8.AppPrefs
import inc.flide.vim8.R
import inc.flide.vim8.datastore.model.PreferenceData
import inc.flide.vim8.datastore.model.observeAsState
import inc.flide.vim8.datastore.ui.ColorPreference
import inc.flide.vim8.datastore.ui.Preference
import inc.flide.vim8.datastore.ui.PreferenceDataEvaluator
import inc.flide.vim8.datastore.ui.PreferenceGroup
import inc.flide.vim8.datastore.ui.PreferenceUiScope
import inc.flide.vim8.datastore.ui.SliderPreference
import inc.flide.vim8.datastore.ui.SwitchPreference
import inc.flide.vim8.ime.ui.KeyboardLayoutMode
import inc.flide.vim8.ime.ui.circle.CIRCLE_MAX_SIZE_DP
import inc.flide.vim8.ime.ui.circle.CIRCLE_MIN_SIZE_DP
import inc.flide.vim8.ime.ui.circle.CircleHandedness
import inc.flide.vim8.ime.ui.circle.CircleOpacityPreset
import inc.flide.vim8.ime.ui.circle.CirclePlacement
import inc.flide.vim8.ime.ui.circle.RimSector
import inc.flide.vim8.ime.ui.circle.ZoneToggleGesture
import inc.flide.vim8.lib.compose.Dialog
import inc.flide.vim8.lib.compose.Screen
import inc.flide.vim8.lib.compose.stringRes
import java.util.Locale

@Composable
fun FloatingCircleScreen() = Screen {
    title = stringRes(R.string.settings__circle__title)
    previewFieldVisible = true

    content {
        val circle = prefs.keyboard.floatingCircle
        val mode by prefs.keyboard.layoutMode.mode.observeAsState()
        val opacity by circle.opacity.observeAsState()
        val toggleEnabled by circle.toggleEnabled.observeAsState()
        val autoOffEnabled by circle.autoOffEnabled.observeAsState()
        val placement by circle.placement.observeAsState()
        val isCircle = mode == KeyboardLayoutMode.CIRCLE

        PreferenceGroup {
            ChoicePreference(
                pref = prefs.keyboard.layoutMode.mode,
                title = stringRes(R.string.settings__circle__mode__title),
                labels = mapOf(
                    KeyboardLayoutMode.EMBEDDED to
                        stringRes(R.string.settings__circle__mode__classic),
                    KeyboardLayoutMode.FLOATING to
                        stringRes(R.string.settings__circle__mode__floating_window),
                    KeyboardLayoutMode.CIRCLE to
                        stringRes(R.string.settings__circle__mode__circle)
                )
            )
            if (!isCircle) {
                Hint(stringRes(R.string.settings__circle__mode__hint))
            }
        }

        PreferenceGroup(title = stringRes(R.string.settings__circle__look__group__title)) {
            SliderPreference(
                pref = circle.sizeDp,
                title = stringRes(R.string.settings__circle__size__title),
                min = CIRCLE_MIN_SIZE_DP,
                max = CIRCLE_MAX_SIZE_DP,
                stepIncrement = 2,
                toText = { "$it dp" }
            )
            val custom = stringRes(R.string.settings__circle__opacity__custom)
            val presetLabels = mapOf(
                CircleOpacityPreset.BLACK to
                    stringRes(R.string.settings__circle__opacity__black),
                CircleOpacityPreset.MID_TRANSPARENT to
                    stringRes(R.string.settings__circle__opacity__mid),
                CircleOpacityPreset.TRANSPARENT to
                    stringRes(R.string.settings__circle__opacity__transparent)
            )
            val currentPreset = CircleOpacityPreset.entries.firstOrNull { it.percent == opacity }
            Dialog {
                title = stringRes(R.string.settings__circle__opacity__preset__title)
                index = { CircleOpacityPreset.entries.indexOf(currentPreset) }
                items = { presetLabels.values }
                onConfirm {
                    if (it < 0) return@onConfirm
                    circle.opacity.set(CircleOpacityPreset.entries[it].percent)
                }
                Preference(
                    title = stringRes(R.string.settings__circle__opacity__preset__title),
                    summary = currentPreset?.let { presetLabels[it] } ?: custom,
                    onClick = { show() }
                )
            }
            SliderPreference(
                pref = circle.opacity,
                title = stringRes(R.string.settings__circle__opacity__title),
                min = 10,
                max = 100,
                toText = { "$it%" }
            )
            SwitchPreference(
                pref = circle.showTicks,
                title = stringRes(R.string.settings__circle__ticks__title),
                summary = stringRes(R.string.settings__circle__ticks__summary)
            )
            SliderPreference(
                pref = circle.tickLength,
                title = stringRes(R.string.settings__circle__tick_length__title),
                min = 5,
                max = 40,
                toText = { "$it%" },
                visibleIf = { circle.showTicks isEqualTo true }
            )
            ColorPreference(
                pref = circle.tickColor,
                title = stringRes(R.string.settings__circle__tick_color__title),
                visibleIf = { circle.showTicks isEqualTo true }
            )
            SwitchPreference(
                pref = circle.showOutline,
                title = stringRes(R.string.settings__circle__outline__title),
                summary = stringRes(R.string.settings__circle__outline__summary)
            )
            SliderPreference(
                pref = circle.outlineWidthDp,
                title = stringRes(R.string.settings__circle__outline_width__title),
                min = 1,
                max = 4,
                toText = { "$it dp" },
                visibleIf = { circle.showOutline isEqualTo true }
            )
            ColorPreference(
                pref = circle.outlineColor,
                title = stringRes(R.string.settings__circle__outline_color__title),
                visibleIf = { circle.showOutline isEqualTo true }
            )
            SwitchPreference(
                pref = circle.showRimColours,
                title = stringRes(R.string.settings__circle__rim__title),
                summary = stringRes(R.string.settings__circle__rim__summary)
            )
            SliderPreference(
                pref = circle.rimWidthDp,
                title = stringRes(R.string.settings__circle__rim_width__title),
                min = 2,
                max = 16,
                toText = { "$it dp" },
                visibleIf = { circle.showRimColours isEqualTo true }
            )
            val rimSectors = listOf(
                RimSector.TOP to R.string.settings__circle__rim_colour_top,
                RimSector.RIGHT to R.string.settings__circle__rim_colour_right,
                RimSector.BOTTOM to R.string.settings__circle__rim_colour_bottom,
                RimSector.LEFT to R.string.settings__circle__rim_colour_left
            )
            for ((sector, titleId) in rimSectors) {
                ColorPreference(
                    pref = circle.rimColourOf(sector),
                    title = stringRes(titleId),
                    visibleIf = { circle.showRimColours isEqualTo true }
                )
            }
        }

        PreferenceGroup(title = stringRes(R.string.settings__circle__zone__group__title)) {
            Hint(stringRes(R.string.settings__circle__zone__explain))
            SliderPreference(
                pref = circle.zoneSize,
                title = stringRes(R.string.settings__circle__zone_size__title),
                summary = stringRes(R.string.settings__circle__zone_size__summary),
                min = 10,
                max = 30,
                toText = ::tenthsAsTimes
            )
            ReachSlider(circle.zoneReachLeft, R.string.settings__circle__zone_left__title)
            ReachSlider(circle.zoneReachRight, R.string.settings__circle__zone_right__title)
            ReachSlider(circle.zoneReachUp, R.string.settings__circle__zone_up__title)
            ReachSlider(circle.zoneReachDown, R.string.settings__circle__zone_down__title)
        }

        PreferenceGroup(title = stringRes(R.string.settings__circle__toggle__group__title)) {
            SwitchPreference(
                pref = circle.toggleEnabled,
                title = stringRes(R.string.settings__circle__toggle__title),
                summaryOn = stringRes(R.string.settings__circle__toggle__summary__on),
                summaryOff = stringRes(R.string.settings__circle__toggle__summary__off)
            )
            ChoicePreference(
                pref = circle.toggleGesture,
                title = stringRes(R.string.settings__circle__toggle_gesture__title),
                labels = mapOf(
                    ZoneToggleGesture.DOUBLE_TAP_CENTRE to
                        stringRes(R.string.settings__circle__toggle_gesture__double),
                    ZoneToggleGesture.TRIPLE_TAP_CENTRE to
                        stringRes(R.string.settings__circle__toggle_gesture__triple)
                ),
                visibleIf = { circle.toggleEnabled isEqualTo true }
            )
            SliderPreference(
                pref = circle.multiTapTimeoutMs,
                title = stringRes(R.string.settings__circle__tap_timeout__title),
                summary = stringRes(R.string.settings__circle__tap_timeout__summary),
                min = 150,
                max = 500,
                stepIncrement = 10,
                toText = { "$it ms" },
                visibleIf = { circle.toggleEnabled isEqualTo true }
            )
            if (toggleEnabled) {
                Hint(stringRes(R.string.settings__circle__toggle__tradeoff))
            }
            SwitchPreference(
                pref = circle.showModeIndicator,
                title = stringRes(R.string.settings__circle__indicator__title),
                summary = stringRes(R.string.settings__circle__indicator__summary)
            )
            SwitchPreference(
                pref = circle.alwaysStartCircleOnly,
                title = stringRes(R.string.settings__circle__always_start__title),
                summaryOn = stringRes(R.string.settings__circle__always_start__summary__on),
                summaryOff = stringRes(R.string.settings__circle__always_start__summary__off)
            )
            SwitchPreference(
                pref = circle.autoOffEnabled,
                title = stringRes(R.string.settings__circle__auto_off__title),
                summary = stringRes(R.string.settings__circle__auto_off__summary)
            )
            if (autoOffEnabled) {
                SliderPreference(
                    pref = circle.autoOffSeconds,
                    title = stringRes(R.string.settings__circle__auto_off_seconds__title),
                    min = 3,
                    max = 60,
                    toText = { "$it s" }
                )
            }
        }

        PreferenceGroup(title = stringRes(R.string.settings__circle__place__group__title)) {
            ChoicePreference(
                pref = circle.placement,
                title = stringRes(R.string.settings__circle__placement__title),
                labels = mapOf(
                    CirclePlacement.DOCKED to
                        stringRes(R.string.settings__circle__placement__docked),
                    CirclePlacement.FREE to
                        stringRes(R.string.settings__circle__placement__free)
                )
            )
            ChoicePreference(
                pref = circle.handedness,
                title = stringRes(R.string.settings__circle__handedness__title),
                labels = mapOf(
                    CircleHandedness.CENTER to
                        stringRes(R.string.settings__circle__handedness__center),
                    CircleHandedness.RIGHT to
                        stringRes(R.string.settings__circle__handedness__right),
                    CircleHandedness.LEFT to
                        stringRes(R.string.settings__circle__handedness__left)
                )
            )
            SliderPreference(
                pref = circle.marginDp,
                title = stringRes(R.string.settings__circle__margin__title),
                min = 0,
                max = 64,
                toText = { "$it dp" }
            )
            SwitchPreference(
                pref = circle.keepFieldAbove,
                title = stringRes(R.string.settings__circle__keep_field_above__title),
                summaryOn = stringRes(R.string.settings__circle__keep_field_above__summary__on),
                summaryOff = stringRes(R.string.settings__circle__keep_field_above__summary__off),
                visibleIf = { circle.placement isEqualTo CirclePlacement.FREE }
            )
            Hint(stringRes(R.string.settings__circle__place__hint))
            Preference(
                title = stringRes(R.string.settings__circle__reset_all__title),
                summary = stringRes(R.string.settings__circle__reset_all__summary),
                enabledIf = { placement == CirclePlacement.FREE },
                onClick = {
                    circle.positions.reset()
                    circle.placement.set(CirclePlacement.DOCKED)
                }
            )
        }

        PreferenceGroup(title = stringRes(R.string.settings__circle__other__group__title)) {
            SwitchPreference(
                pref = circle.longPressEnabled,
                title = stringRes(R.string.settings__circle__long_press__title),
                summary = stringRes(R.string.settings__circle__long_press__summary)
            )
            SliderPreference(
                pref = circle.longPressMs,
                title = stringRes(R.string.settings__circle__long_press_ms__title),
                min = 400,
                max = 1500,
                stepIncrement = 50,
                toText = { "$it ms" },
                visibleIf = { circle.longPressEnabled isEqualTo true }
            )
            SwitchPreference(
                pref = circle.numberFieldsUseCircle,
                title = stringRes(R.string.settings__circle__number_fields__title),
                summaryOn = stringRes(R.string.settings__circle__number_fields__summary__on),
                summaryOff = stringRes(R.string.settings__circle__number_fields__summary__off)
            )
        }
    }
}

private fun tenthsAsTimes(tenths: Int): String = String.format(Locale.ROOT, "%.1f×", tenths / 10f)

@Composable
private fun PreferenceUiScope<AppPrefs>.ReachSlider(pref: PreferenceData<Int>, titleId: Int) {
    SliderPreference(
        pref = pref,
        title = stringRes(titleId),
        min = 0,
        max = 20,
        toText = { if (it == 0) "0" else "+" + tenthsAsTimes(it) }
    )
}

@Composable
internal fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 72.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
    )
}

/** A preference that picks one value of an enum from a list. */
@Composable
internal fun <E : Enum<E>> PreferenceUiScope<AppPrefs>.ChoicePreference(
    pref: PreferenceData<E>,
    title: String,
    labels: Map<E, String>,
    visibleIf: PreferenceDataEvaluator = { true }
) {
    val value by pref.observeAsState()
    val keys = labels.keys.toList()
    Dialog {
        this.title = title
        index = { keys.indexOf(value) }
        items = { labels.values }
        onConfirm {
            if (it < 0) return@onConfirm
            pref.set(keys[it])
        }
        Preference(
            title = title,
            summary = labels[value],
            visibleIf = visibleIf,
            onClick = { show() }
        )
    }
}
