package inc.flide.vim8.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import inc.flide.vim8.app.settings.BackupRestoreScreen
import inc.flide.vim8.app.settings.ClipboardScreen
import inc.flide.vim8.app.settings.FloatingCircleScreen
import inc.flide.vim8.app.settings.GestureScreen
import inc.flide.vim8.app.settings.HomeScreen
import inc.flide.vim8.app.settings.KeyboardScreen
import inc.flide.vim8.app.settings.LayoutScreen
import inc.flide.vim8.app.settings.SuggestionsScreen
import inc.flide.vim8.app.settings.TextReplacementScreen
import inc.flide.vim8.app.settings.ThemeScreen
import inc.flide.vim8.app.settings.about.AboutScreen
import inc.flide.vim8.app.settings.about.ThirdPartyLicencesScreen
import inc.flide.vim8.app.setup.SetupScreen

object Routes {
    object Setup {
        const val SCREEN = "setup"
    }

    object Settings {
        const val HOME = "settings"
        const val LAYOUTS = "settings/layouts"
        const val KEYBOARD = "settings/keyboard"
        const val FLOATING_CIRCLE = "settings/floating-circle"
        const val SUGGESTIONS = "settings/suggestions"
        const val CLIPBOARD = "settings/clipboard"
        const val THEME = "settings/theme"
        const val GESTURE = "settings/gesture"
        const val BACKUP_AND_RESTORE = "settings/backup-and-restore"
        const val TEXT_REPLACEMENT = "settings/text-replacement"
        const val ABOUT = "settings/about"
        const val THIRD_PARTY_LICENSES = "settings/about/third-party-licenses"
    }

    @Composable
    fun AppNavHost(modifier: Modifier, navController: NavHostController, startDestination: String) {
        NavHost(
            modifier = modifier,
            navController = navController,
            startDestination = startDestination
        ) {
            composable(Setup.SCREEN) { SetupScreen() }

            composable(Settings.HOME) { HomeScreen() }
            composable(Settings.LAYOUTS) { LayoutScreen() }
            composable(Settings.KEYBOARD) { KeyboardScreen() }
            composable(Settings.FLOATING_CIRCLE) { FloatingCircleScreen() }
            composable(Settings.SUGGESTIONS) { SuggestionsScreen() }
            composable(Settings.CLIPBOARD) { ClipboardScreen() }
            composable(Settings.THEME) { ThemeScreen() }
            composable(Settings.GESTURE) { GestureScreen() }
            composable(Settings.BACKUP_AND_RESTORE) { BackupRestoreScreen() }
            composable(Settings.TEXT_REPLACEMENT) { TextReplacementScreen() }
            composable(Settings.ABOUT) { AboutScreen() }
            composable(Settings.THIRD_PARTY_LICENSES) { ThirdPartyLicencesScreen() }
        }
    }
}
