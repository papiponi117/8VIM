package inc.flide.vim8

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import inc.flide.vim8.datastore.Datastore
import inc.flide.vim8.datastore.model.PreferenceMigrationEntry
import inc.flide.vim8.datastore.model.PreferenceModel
import inc.flide.vim8.datastore.model.observeAsState
import inc.flide.vim8.ime.keyboard.xpad.SectorCorner
import inc.flide.vim8.ime.keyboard.xpad.SectorLineStyle
import inc.flide.vim8.ime.layout.EmbeddedLayout
import inc.flide.vim8.ime.layout.LayoutSerDe
import inc.flide.vim8.ime.ui.KeyboardLayoutMode
import inc.flide.vim8.ime.ui.RectSerDe
import inc.flide.vim8.ime.ui.circle.CircleChipSide
import inc.flide.vim8.ime.ui.circle.CircleHandedness
import inc.flide.vim8.ime.ui.circle.CirclePlacement
import inc.flide.vim8.ime.ui.circle.RimSector
import inc.flide.vim8.ime.ui.circle.TouchMode
import inc.flide.vim8.ime.ui.circle.ZoneToggleGesture
import inc.flide.vim8.theme.ThemeMode
import inc.flide.vim8.theme.darkColorPalette
import inc.flide.vim8.theme.lightColorPalette

fun appPreferenceModel() = Datastore.getOrCreatePreferenceModel(AppPrefs::class, ::AppPrefs)

class AppPrefs : PreferenceModel(9) {
    val layout = Layout()
    val theme = Theme()
    val clipboard = Clipboard()
    val keyboard = Keyboard()
    val inputFeedback = InputFeedback()
    val wordPrediction = WordPrediction()
    val textReplacement = TextReplacement()
    val internal = Internal()

    inner class Clipboard {
        val history = stringSet(
            key = "prefs_clipboard_history",
            default = HashSet(),
            canBeExported = false
        )
        val maxHistory = int(
            key = "prefs_clipboard_max_history",
            default = 10
        )
        val enabled = boolean(
            key = "prefs_clipboard_enabled",
            default = true
        )
    }

    inner class Layout {
        val custom = Custom()

        val cache = stringSet(
            key = "prefs_layout_cache",
            default = emptySet(),
            canBeExported = false
        )

        val current = custom(
            key = "prefs_layout_current",
            default = EmbeddedLayout("en"),
            serde = LayoutSerDe
        )

        inner class Custom {
            val history = stringSet(
                key = "prefs_layout_custom_history",
                default = emptySet()
            )
        }
    }

    inner class InputFeedback {
        val soundEnabled = boolean(
            key = "prefs_input_feedback_sound_enabled",
            default = true
        )
        val soundVolume = int(
            key = "prefs_input_feedback_sound_volume",
            default = 0
        )
        val hapticEnabled = boolean(
            key = "prefs_input_feedback_haptic_enabled",
            default = true
        )
        val hapticSectorCross = int(
            key = "prefs_input_feedback_haptic_sector_cross",
            default = 0
        )
        val soundSectorCross = int(
            key = "prefs_input_feedback_sound_sector_cross",
            default = 0
        )
    }

    inner class Theme {
        val mode = enum(
            key = "prefs_theme_color_mode",
            default = ThemeMode.SYSTEM
        )

        @Composable
        fun colorScheme(): ColorScheme {
            val context = LocalContext.current
            val mode by this.mode.observeAsState()
            return when (mode) {
                ThemeMode.LIGHT -> lightColorPalette(context)
                ThemeMode.DARK -> darkColorPalette(context)
                else -> when {
                    isSystemInDarkTheme() -> darkColorPalette(context)
                    else -> lightColorPalette(context)
                }
            }
        }
    }

    inner class Keyboard {
        val sidebar = SideBar()
        val customColors = CustomColors()
        val trail = Trail()
        val display = Display()
        val circle = Circle()
        val behavior = Behavior()
        val layoutMode = LayoutMode()
        val floatingCircle = FloatingCircle()

        val height = int(
            key = "prefs_keyboard_height",
            default = 100
        )

        /** Extra space, in dp, between the docked keyboard and the system navigation area. */
        val bottomGapDp = int(
            key = "prefs_keyboard_bottom_gap_dp",
            default = 16
        )

        val emoticonKeyboard = string(
            key = "prefs_keyboard_emoticon_keyboard",
            default = ""
        )

        inner class LayoutMode {
            val mode =
                enum(
                    key = "prefs_keyboard_layout_mode",
                    default = KeyboardLayoutMode.EMBEDDED
                )
            val floatingRect = custom(
                key = "prefs_keyboard_layout_floating_rect",
                default = Rect.Zero,
                serde = RectSerDe
            )
        }

        /**
         * Floating circle mode ([KeyboardLayoutMode.CIRCLE]). None of these settings has any
         * effect in the classic or floating-window modes.
         */
        inner class FloatingCircle {
            val sizeDp = int(key = "prefs_keyboard_floating_circle_size_dp", default = 140)
            val opacity = int(key = "prefs_keyboard_floating_circle_opacity", default = 100)

            val showTicks = boolean(
                key = "prefs_keyboard_floating_circle_show_ticks",
                default = true
            )

            /** Tick length in percent of the circle radius. */
            val tickLength = int(key = "prefs_keyboard_floating_circle_tick_length", default = 14)
            val tickColor = int(
                key = "prefs_keyboard_floating_circle_tick_color",
                default = Color(0xBB, 0xBB, 0xBB).toArgb()
            )
            val showOutline = boolean(
                key = "prefs_keyboard_floating_circle_show_outline",
                default = true
            )
            val outlineColor = int(
                key = "prefs_keyboard_floating_circle_outline_color",
                default = Color.White.toArgb()
            )
            val outlineWidthDp = int(
                key = "prefs_keyboard_floating_circle_outline_width_dp",
                default = 1
            )

            /** A coloured arc on the rim for each sector; see [RimArcs]. */
            val showRimColours = boolean(
                key = "prefs_keyboard_floating_circle_show_rim_colours",
                default = false
            )
            val rimWidthDp = int(key = "prefs_keyboard_floating_circle_rim_width_dp", default = 8)
            val rimColourTop = int(
                key = "prefs_keyboard_floating_circle_rim_colour_top",
                default = 0xFF3D6FB6.toInt()
            )
            val rimColourRight = int(
                key = "prefs_keyboard_floating_circle_rim_colour_right",
                default = 0xFFD8432F.toInt()
            )
            val rimColourBottom = int(
                key = "prefs_keyboard_floating_circle_rim_colour_bottom",
                default = 0xFFF6BC2E.toInt()
            )
            val rimColourLeft = int(
                key = "prefs_keyboard_floating_circle_rim_colour_left",
                default = 0xFF4A8B3F.toInt()
            )

            fun rimColourOf(sector: RimSector) = when (sector) {
                RimSector.TOP -> rimColourTop
                RimSector.RIGHT -> rimColourRight
                RimSector.BOTTOM -> rimColourBottom
                RimSector.LEFT -> rimColourLeft
            }

            /** Touch zone size in tenths of the circle diameter (10..30). */
            val zoneSize = int(key = "prefs_keyboard_floating_circle_zone_size", default = 15)

            /** Extra reach per side in tenths of the circle diameter (0..20). */
            val zoneReachLeft = int(key = "prefs_keyboard_floating_circle_zone_left", default = 0)
            val zoneReachRight = int(key = "prefs_keyboard_floating_circle_zone_right", default = 0)
            val zoneReachUp = int(key = "prefs_keyboard_floating_circle_zone_up", default = 0)
            val zoneReachDown = int(key = "prefs_keyboard_floating_circle_zone_down", default = 0)

            val toggleEnabled = boolean(
                key = "prefs_keyboard_floating_circle_toggle_enabled",
                default = true
            )
            val toggleGesture = enum(
                key = "prefs_keyboard_floating_circle_toggle_gesture",
                default = ZoneToggleGesture.DOUBLE_TAP_CENTRE
            )
            val multiTapTimeoutMs = int(
                key = "prefs_keyboard_floating_circle_multi_tap_timeout",
                default = 250
            )
            val showModeIndicator = boolean(
                key = "prefs_keyboard_floating_circle_show_mode_indicator",
                default = true
            )
            val touchMode = enum(
                key = "prefs_keyboard_floating_circle_touch_mode",
                default = TouchMode.CIRCLE_ONLY,
                canBeExported = false
            )
            val alwaysStartCircleOnly = boolean(
                key = "prefs_keyboard_floating_circle_always_start_circle_only",
                default = false
            )
            val autoOffEnabled = boolean(
                key = "prefs_keyboard_floating_circle_auto_off_enabled",
                default = false
            )
            val autoOffSeconds = int(
                key = "prefs_keyboard_floating_circle_auto_off_seconds",
                default = 10
            )

            val longPressEnabled = boolean(
                key = "prefs_keyboard_floating_circle_long_press_enabled",
                default = true
            )
            val longPressMs = int(
                key = "prefs_keyboard_floating_circle_long_press_ms",
                default = 600
            )

            val placement = enum(
                key = "prefs_keyboard_floating_circle_placement",
                default = CirclePlacement.DOCKED
            )
            val handedness = enum(
                key = "prefs_keyboard_floating_circle_handedness",
                default = CircleHandedness.CENTER
            )
            val marginDp = int(key = "prefs_keyboard_floating_circle_margin_dp", default = 16)

            /** Free positions per posture, see [CirclePositions]. */
            val positions = string(
                key = "prefs_keyboard_floating_circle_positions",
                default = "",
                canBeExported = false
            )

            val numberFieldsUseCircle = boolean(
                key = "prefs_keyboard_floating_circle_number_fields_use_circle",
                default = true
            )
            val keepFieldAbove = boolean(
                key = "prefs_keyboard_floating_circle_keep_field_above",
                default = true
            )
        }

        inner class SideBar {
            val isVisible = boolean(
                key = "prefs_keyboard_sidebar_is_visible",
                default = true
            )
            val isOnLeft = boolean(
                key = "prefs_keyboard_sidebar_is_on_left",
                default = true
            )
        }

        inner class Circle {
            val dynamic = Dynamic()

            val autoResize = boolean(
                key = "prefs_keyboard_circle_auto_resize",
                default = false
            )
            val radiusMinSizeFactor = int(
                key = "prefs_keyboard_circle_radius_min_size_factor",
                default = 8
            )
            val radiusSizeFactor = int(
                key = "prefs_keyboard_circle_radius_size_factor",
                default = 12
            )
            val xCentreOffset = int(
                key = "prefs_keyboard_circle_centre_x_offset",
                default = 0
            )
            val yCentreOffset = int(
                key = "prefs_keyboard_circle_centre_y_offset",
                default = 0
            )
            inner class Dynamic {
                val isEnabled = boolean(
                    key = "prefs_keyboard_circle_dynamic_is_enabled",
                    default = false
                )
                val isOverlayEnabled = boolean(
                    key = "prefs_keyboard_circle_dynamic_overlay_enabled",
                    default = true
                )
            }
        }

        inner class CustomColors {
            val background = int(
                key = "prefs_keyboard_custom_colors_background",
                default = Color(0xFA, 0xFA, 0xFA).toArgb()
            )
            val foreground = int(
                key = "prefs_keyboard_custom_colors_foreground",
                default = Color(21, 21, 21).toArgb()
            )
        }

        inner class Display {
            val showSectorIcons = boolean(
                key = "prefs_keyboard_display_show_sector_icons",
                default = true
            )
            val showLettersOnWheel = boolean(
                key = "prefs_keyboard_display_show_letters_on_wheel",
                default = true
            )
            val lineStyle = enum(
                key = "prefs_keyboard_display_line_style",
                default = SectorLineStyle.PLAIN
            )
            val lineWidthDp = int(key = "prefs_keyboard_display_line_width_dp", default = 2)
            val ringWidthDp = int(key = "prefs_keyboard_display_ring_width_dp", default = 2)
            val colourTopLeft = int(
                key = "prefs_keyboard_display_colour_top_left",
                default = 0xFF3D6FB6.toInt()
            )
            val colourTopRight = int(
                key = "prefs_keyboard_display_colour_top_right",
                default = 0xFFD8432F.toInt()
            )
            val colourBottomLeft = int(
                key = "prefs_keyboard_display_colour_bottom_left",
                default = 0xFF4A8B3F.toInt()
            )
            val colourBottomRight = int(
                key = "prefs_keyboard_display_colour_bottom_right",
                default = 0xFFF6BC2E.toInt()
            )

            fun colourOf(corner: SectorCorner) = when (corner) {
                SectorCorner.TOP_LEFT -> colourTopLeft
                SectorCorner.TOP_RIGHT -> colourTopRight
                SectorCorner.BOTTOM_LEFT -> colourBottomLeft
                SectorCorner.BOTTOM_RIGHT -> colourBottomRight
            }
        }

        inner class Trail {
            val isVisible = boolean(
                key = "prefs_keyboard_trail_is_visible",
                default = true
            )
            val useRandomColor = boolean(
                key = "prefs_keyboard_trail_use_random_color",
                default = true
            )
            val color = int(
                "prefs_keyboard_trail_color",
                default = Color(0x3D, 0x5A, 0xFE).toArgb()
            )
        }

        inner class Behavior {
            val cursor = Cursor()

            val fnEnabled = boolean("prefs_keyboard_behavior_fn_enabled", default = true)

            inner class Cursor {
                val moveByWord =
                    boolean(key = "prefs_keyboard_behavior_cursor_move_by_word", default = false)
            }
        }
    }

    inner class WordPrediction {
        val enabled = boolean(
            key = "prefs_word_prediction_enabled",
            default = false
        )
        val learningEnabled = boolean(
            key = "prefs_word_prediction_learning_enabled",
            default = true
        )
        val packEnglish = boolean(
            key = "prefs_word_prediction_pack_en",
            default = true
        )
        val packSpanish = boolean(
            key = "prefs_word_prediction_pack_es",
            default = false
        )
        val circleChipSide = enum(
            key = "prefs_word_prediction_circle_chip_side",
            default = CircleChipSide.ABOVE
        )
        val circleChipFadeSeconds = int(
            key = "prefs_word_prediction_circle_chip_fade_seconds",
            default = 4
        )
    }

    inner class TextReplacement {
        val enabled = boolean(
            key = "prefs_text_replacement_enabled",
            default = false
        )
        val entries = stringSet(
            key = "prefs_text_replacement_entries",
            default = emptySet()
        )
    }

    inner class Internal {
        val isImeSetup =
            boolean(key = "internal__is_ime_set_up", default = false, canBeReset = false)
        val versionCode =
            int(
                key = "internal__versionCode",
                default = BuildConfig.VERSION_CODE,
                canBeExported = false,
                canBeReset = false
            )
    }

    override fun migrate(
        previousVersion: Int,
        entry: PreferenceMigrationEntry
    ): PreferenceMigrationEntry {
        return when (previousVersion) {
            0 -> when (entry.key) {
                "color_mode" -> entry.transform(rawValue = entry.rawValue.toString().uppercase())
                else -> entry.keepAsIs()
            }

            1 -> when (entry.key) {
                "clipboard_history" -> entry.transform(key = "prefs_clipboard_history")
                "user_preferred_clipboard_enabled" -> entry.transform(
                    key = "prefs_clipboard_enabled"
                )

                "select_keyboard_layout" -> entry.transform(key = "prefs_layout_current")
                "pref_custom_keyboard_layout_history" -> entry.transform(
                    key = "prefs_layout_custom_history"
                )

                "user_preferred_sound_feedback_enabled" -> entry.transform(
                    key = "prefs_input_feedback_sound_enabled"
                )

                "user_preferred_haptic_feedback_enabled" -> entry.transform(
                    key = "prefs_input_feedback_haptic_enabled"
                )

                "color_mode" -> entry.transform(key = "prefs_theme_color_mode")
                "x_board_keyboard_height" -> entry.transform(key = "prefs_keyboard_height")
                "selected_emoticon_keyboard" -> entry.transform(
                    key = "prefs_keyboard_emoticon_keyboard"
                )

                "user_preferred_sidebar_visibility" -> entry.transform(
                    key = "prefs_keyboard_sidebar_is_visible"
                )

                "user_preferred_sidebar_left" -> entry.transform(
                    key = "prefs_keyboard_sidebar_is_on_left"
                )

                "x_board_circle_radius_size_factor" -> entry.transform(
                    key = "prefs_keyboard_sidebar_circle_radius_size_factor"
                )

                "x_board_circle_centre_x_offset" -> entry.transform(
                    key = "prefs_keyboard_sidebar_circle_centre_x_offset"
                )

                "x_board_circle_centre_y_offset" -> entry.transform(
                    key = "prefs_keyboard_sidebar_circle_centre_y_offset"
                )

                "board_bg_color" -> entry.transform(key = "prefs_keyboard_custom_colors_background")
                "board_fg_color" -> entry.transform(key = "prefs_keyboard_custom_colors_foreground")
                "user_preferred_display_icons_in" -> entry.transform(
                    key = "prefs_keyboard_display_show_sector_icons"
                )

                "user_preferred_display_letters_on_wheel" -> entry.transform(
                    key = "prefs_keyboard_display_show_letters_on_wheel"
                )

                "user_preferred_typing_trail_visibility" -> entry.transform(
                    key = "prefs_keyboard_trail_is_visible"
                )

                "user_preferred_random_trail_color_enabled" -> entry.transform(
                    key = "prefs_keyboard_trail_use_random_color"
                )

                "trail_color" -> entry.transform(key = "prefs_keyboard_trail_color")
                else -> entry.keepAsIs()
            }

            3 -> when (entry.key) {
                "prefs_keyboard_sidebar_circle_radius_size_factor" -> entry.transform(
                    key = "prefs_keyboard_circle_radius_size_factor"
                )

                "prefs_keyboard_sidebar_circle_centre_x_offset" -> entry.transform(
                    key = "prefs_keyboard_circle_centre_x_offset"
                )

                "prefs_keyboard_sidebar_circle_centre_y_offset" -> entry.transform(
                    key = "prefs_keyboard_circle_centre_y_offset"
                )

                else -> entry.keepAsIs()
            }
            7 -> when (entry.key) {
                "prefs_input_feedback_haptic_sector_cross_enabled" -> {
                    entry.transform(
                        key = "prefs_input_feedback_haptic_sector_cross",
                        rawValue = if ((entry.rawValue as Boolean?) == true) {
                            90
                        } else {
                            0
                        }
                    )
                }
                "prefs_input_feedback_sound_sector_cross_enabled" -> entry.transform(
                    key = "prefs_input_feedback_sound_sector_cross",
                    rawValue = if ((entry.rawValue as Boolean?) == true) {
                        90
                    } else {
                        0
                    }
                )
                else -> entry.keepAsIs()
            }
            else -> entry.keepAsIs()
        }
    }

    override fun postInitialize(context: Context) {
        if (internal.versionCode.get() != BuildConfig.VERSION_CODE) {
            layout.cache.reset()
            context.cacheDir.deleteRecursively()
        }
        val maxCircleSize = keyboard.circle.radiusSizeFactor.get()
        if (keyboard.circle.radiusMinSizeFactor.get() >= maxCircleSize) {
            keyboard.circle.radiusMinSizeFactor.set((maxCircleSize - 4).coerceAtLeast(1))
        }
        internal.versionCode.set(BuildConfig.VERSION_CODE)
    }
}
