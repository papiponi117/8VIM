package inc.flide.vim8.app.settings

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import inc.flide.vim8.R
import inc.flide.vim8.datastore.ui.Preference
import inc.flide.vim8.datastore.ui.PreferenceGroup
import inc.flide.vim8.datastore.ui.SliderPreference
import inc.flide.vim8.datastore.ui.SwitchPreference
import inc.flide.vim8.ime.ui.circle.CircleChipSide
import inc.flide.vim8.lib.compose.Screen
import inc.flide.vim8.lib.compose.stringRes
import inc.flide.vim8.suggestionsManager

@Composable
fun SuggestionsScreen() = Screen {
    title = stringRes(R.string.settings__suggestions__title)
    previewFieldVisible = true

    content {
        val context = LocalContext.current
        val suggestionsManager by context.suggestionsManager()
        val prediction = prefs.wordPrediction
        var confirmClear by remember { mutableStateOf(false) }
        val cleared = stringRes(R.string.settings__suggestions__clear__done)
        val neverFade = stringRes(R.string.settings__suggestions__circle_fade__never)

        PreferenceGroup {
            SwitchPreference(
                pref = prediction.enabled,
                title = stringRes(R.string.settings__suggestions__enabled__title),
                summaryOn = stringRes(R.string.settings__suggestions__enabled__summary__on),
                summaryOff = stringRes(R.string.settings__suggestions__enabled__summary__off)
            )
            SwitchPreference(
                pref = prediction.learningEnabled,
                title = stringRes(R.string.settings__suggestions__learning__title),
                summaryOn = stringRes(R.string.settings__suggestions__learning__summary__on),
                summaryOff = stringRes(R.string.settings__suggestions__learning__summary__off),
                visibleIf = { prediction.enabled isEqualTo true }
            )
            Preference(
                title = stringRes(R.string.settings__suggestions__clear__title),
                summary = stringRes(R.string.settings__suggestions__clear__summary),
                onClick = { confirmClear = true }
            )
        }

        PreferenceGroup(title = stringRes(R.string.settings__suggestions__packs__title)) {
            SwitchPreference(
                pref = prediction.packEnglish,
                title = stringRes(R.string.settings__suggestions__pack_en__title),
                enabledIf = { prediction.enabled isEqualTo true }
            )
            SwitchPreference(
                pref = prediction.packSpanish,
                title = stringRes(R.string.settings__suggestions__pack_es__title),
                enabledIf = { prediction.enabled isEqualTo true }
            )
            Hint(stringRes(R.string.settings__suggestions__packs__hint))
        }

        PreferenceGroup(title = stringRes(R.string.settings__suggestions__circle__title)) {
            ChoicePreference(
                pref = prediction.circleChipSide,
                title = stringRes(R.string.settings__suggestions__circle_side__title),
                labels = mapOf(
                    CircleChipSide.ABOVE to
                        stringRes(R.string.settings__suggestions__circle_side__above),
                    CircleChipSide.LEFT to
                        stringRes(R.string.settings__suggestions__circle_side__left),
                    CircleChipSide.RIGHT to
                        stringRes(R.string.settings__suggestions__circle_side__right)
                ),
                visibleIf = { prediction.enabled isEqualTo true }
            )
            SliderPreference(
                pref = prediction.circleChipFadeSeconds,
                title = stringRes(R.string.settings__suggestions__circle_fade__title),
                min = 0,
                max = 15,
                toText = { if (it == 0) neverFade else "$it s" },
                visibleIf = { prediction.enabled isEqualTo true }
            )
        }

        Hint(stringRes(R.string.settings__suggestions__privacy))

        if (confirmClear) {
            AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text(stringRes(R.string.settings__suggestions__clear__title)) },
                text = { Text(stringRes(R.string.settings__suggestions__clear__confirm)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmClear = false
                        suggestionsManager.clearLearnedData().invokeOnCompletion {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                Toast.makeText(context, cleared, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Text(stringRes(R.string.settings__suggestions__clear__action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClear = false }) {
                        Text(stringRes(android.R.string.cancel))
                    }
                }
            )
        }
    }
}
