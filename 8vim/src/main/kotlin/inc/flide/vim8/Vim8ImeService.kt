package inc.flide.vim8

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import inc.flide.vim8.app.MainActivity
import inc.flide.vim8.app.Routes
import inc.flide.vim8.datastore.model.observeAsState
import inc.flide.vim8.ime.input.ImeUiMode
import inc.flide.vim8.ime.input.InputFeedbackController
import inc.flide.vim8.ime.input.LocalInputFeedbackController
import inc.flide.vim8.ime.keyboard.compose.LocalKeyboardHeight
import inc.flide.vim8.ime.keyboard.compose.ProvideKeyboardHeight
import inc.flide.vim8.ime.keyboard.view.KeyboardLayout
import inc.flide.vim8.ime.keyboard.view.NumberLayout
import inc.flide.vim8.ime.keyboard.view.SelectionLayout
import inc.flide.vim8.ime.keyboard.view.SuggestionsBar
import inc.flide.vim8.ime.keyboard.view.SymbolsLayout
import inc.flide.vim8.ime.layout.loadKeyboardData
import inc.flide.vim8.ime.layout.models.KeyboardData
import inc.flide.vim8.ime.layout.safeLoadKeyboardData
import inc.flide.vim8.ime.lifecycle.LifecycleInputMethodService
import inc.flide.vim8.ime.nlp.SuggestionsManager
import inc.flide.vim8.ime.theme.ImeTheme
import inc.flide.vim8.ime.ui.ImeLayout
import inc.flide.vim8.ime.ui.KeyboardLayoutMode
import inc.flide.vim8.ime.ui.circle.FloatingCircleLayout
import inc.flide.vim8.ime.ui.circle.FloatingCircleState
import inc.flide.vim8.ime.ui.circle.TouchMode
import inc.flide.vim8.ime.ui.circle.TrackHinges
import inc.flide.vim8.lib.android.isFullScreen
import inc.flide.vim8.lib.android.isTablet
import inc.flide.vim8.lib.android.launchActivity
import inc.flide.vim8.lib.compose.ProvideLocalizedResources
import inc.flide.vim8.lib.compose.SystemUiIme
import inc.flide.vim8.lib.compose.SystemUiImeTransparent
import inc.flide.vim8.lib.util.InputMethodUtils
import java.lang.ref.WeakReference

private var vim8ImeServiceReference = WeakReference<Vim8ImeService?>(null)

class Vim8ImeService : LifecycleInputMethodService() {
    companion object {
        fun currentInputConnection(): InputConnection? =
            vim8ImeServiceReference.get()?.currentInputConnection

        fun inputFeedbackController(): InputFeedbackController? =
            vim8ImeServiceReference.get()?.inputFeedbackController

        fun switchToEmoticonKeyboard() {
            vim8ImeServiceReference.get()?.let { InputMethodUtils.switchToEmoticonKeyboard(it) }
        }

        fun hideKeyboard() {
            vim8ImeServiceReference.get()?.requestHideSelf(InputMethodManager.HIDE_NOT_ALWAYS)
        }

        fun keyboardData() = vim8ImeServiceReference.get()?.keyboardData
    }

    private val prefs by appPreferenceModel()
    private val themeManager by themeManager()
    private val keyboardManager by keyboardManager()
    private val editorInstance by editorInstance()
    private val layoutLoader by layoutLoader()
    private val suggestionsManager by suggestionsManager()

    private var resourcesContext by mutableStateOf(this as Context)
    private var inputWindowView by mutableStateOf<View?>(null)
    private var isFloating by mutableStateOf(false)
    private var isCircle by mutableStateOf(false)
    private val circleState by lazy {
        FloatingCircleState(prefs).also {
            it.onRegionChanged = { inputWindowView?.requestLayout() }
        }
    }
    private var savedWindowLayout: SavedWindowLayout? = null
    private val activeState get() = keyboardManager.activeState
    private val inputFeedbackController by lazy { InputFeedbackController.new(this) }
    var keyboardData: KeyboardData? by mutableStateOf(null)

    init {
        setTheme(R.style.AppTheme_Keyboard)
    }

    override fun onCreate() {
        super.onCreate()
        vim8ImeServiceReference = WeakReference(this)
        resourcesContext = createConfigurationContext(Configuration(resources.configuration))
        isFloating = prefs.keyboard.layoutMode.mode.get() == KeyboardLayoutMode.FLOATING
        isCircle = prefs.keyboard.layoutMode.mode.get() == KeyboardLayoutMode.CIRCLE

        prefs.keyboard.layoutMode.mode.observe {
            isFloating = it == KeyboardLayoutMode.FLOATING
            val wasCircle = isCircle
            isCircle = it == KeyboardLayoutMode.CIRCLE
            if (wasCircle != isCircle) {
                updateFullscreenMode()
                updateCircleWindowLayout()
            }
        }

        prefs.layout.current.observe {
            it.loadKeyboardData(layoutLoader, this)
                .onRight { keyboardData ->
                    this.keyboardData = keyboardData
                }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        themeManager.configuration = newConfig
        themeManager.updateCurrentTheme()
    }

    override fun onCreateInputView(): View {
        super.installViewTreeOwners()
        keyboardData = safeLoadKeyboardData(layoutLoader, this)
        val composeView = ComposeInputView()
        inputWindowView = composeView
        return composeView
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        val configuration = resources.configuration
        if ((configuration.isFullScreen() || configuration.isTablet()) &&
            prefs.keyboard.layoutMode.mode.getOrNull() == null
        ) {
            prefs.keyboard.layoutMode.mode.set(KeyboardLayoutMode.FLOATING)
        }
        // Landscape fullscreen (extract) mode would cover the app and break the see-through
        // window, so the floating circle never uses it.
        if (isCircle) return false
        return super.onEvaluateFullscreenMode()
    }

    override fun updateFullscreenMode() {
        super.updateFullscreenMode()
        updateCircleWindowLayout()
    }

    /**
     * Floating circle only: let the keyboard window cover the whole screen, transparent, so
     * the circle can sit anywhere. [onComputeInsets] then gives the app its room back and
     * limits touches to the circle. Leaving the mode restores the previous layout.
     */
    private fun updateCircleWindowLayout() {
        val dialogWindow = window?.window ?: return
        val view = inputWindowView ?: return
        val inputArea = dialogWindow.findViewById<View>(android.R.id.inputArea)
        if (isCircle && !isFullscreenMode) {
            if (savedWindowLayout == null) {
                savedWindowLayout = SavedWindowLayout(
                    window = dialogWindow.attributes.height,
                    inputArea = inputArea?.layoutParams?.height,
                    view = view.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            dialogWindow.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            inputArea?.setLayoutHeight(ViewGroup.LayoutParams.MATCH_PARENT)
            view.setLayoutHeight(ViewGroup.LayoutParams.MATCH_PARENT)
        } else {
            val saved = savedWindowLayout ?: return
            savedWindowLayout = null
            dialogWindow.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, saved.window)
            saved.inputArea?.let { inputArea?.setLayoutHeight(it) }
            view.setLayoutHeight(saved.view)
        }
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (!isCircle || isFullscreenMode) return
        val view = inputWindowView ?: return
        if (!isInputViewShown || view.height == 0) return
        val location = IntArray(2).also { view.getLocationInWindow(it) }
        val state = circleState
        val panel = state.panelRect
        val top = when {
            panel != null -> panel.top
            state.contentTop.isNaN() -> view.height.toFloat()
            else -> state.contentTop
        }.toInt().coerceIn(0, view.height)

        // The app is resized only by what the circle really takes (nothing when free).
        outInsets.contentTopInsets = location[1] + top
        outInsets.visibleTopInsets = location[1] + top

        // Only the circle (or the touch zone, menu, panel) takes touches; the rest of the
        // see-through window passes them to the app below.
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        val region = outInsets.touchableRegion
        region.setEmpty()
        when {
            state.isEditing -> region.set(0, 0, view.width, view.height)
            panel != null -> region.set(panel.toAndroidRect())
            state.radius > 0f -> {
                val bounds = android.graphics.Region(0, 0, view.width, view.height)
                val circle = android.graphics.Path().apply {
                    addCircle(
                        state.centre.x,
                        state.centre.y,
                        state.radius,
                        android.graphics.Path.Direction.CW
                    )
                }
                region.setPath(circle, bounds)
                if (state.touchMode == TouchMode.EXTENDED) {
                    region.op(state.zone.toAndroidRect(), android.graphics.Region.Op.UNION)
                }
                if (state.isMenuOpen) {
                    region.op(state.menuRect.toAndroidRect(), android.graphics.Region.Op.UNION)
                }
                state.chipsRect?.let {
                    region.op(it.toAndroidRect(), android.graphics.Region.Op.UNION)
                }
                region.op(0, 0, view.width, view.height, android.graphics.Region.Op.INTERSECT)
            }
        }
        region.translate(location[0], location[1])
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // Decides, for this field, whether suggestions and learning are allowed at all.
        suggestionsManager.onStartInput(info)
        activeState.batchEdit {
            editorInstance.handleStartInputView(info)
            if (isCircle &&
                activeState.imeUiMode == ImeUiMode.NUMERIC &&
                prefs.keyboard.floatingCircle.numberFieldsUseCircle.get()
            ) {
                // Numbers are written with gestures on the circle instead of the number pad.
                activeState.imeUiMode = ImeUiMode.TEXT
            }
        }
        if (isCircle) {
            circleState.onStartInput()
            updateCircleWindowLayout()
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd
        )
        // No suggestions while text is selected: tapping one would replace the selection.
        if (newSelStart == newSelEnd &&
            activeState.imeUiMode == ImeUiMode.TEXT &&
            suggestionsManager.policy.canSuggest
        ) {
            val ic = currentInputConnection ?: return
            val textBeforeCursor =
                ic.getTextBeforeCursor(SuggestionsManager.CONTEXT_CHARS, 0) ?: return
            suggestionsManager.onTextBeforeCursor(textBeforeCursor)
        } else {
            suggestionsManager.clearSuggestions()
        }
    }

    override fun onFinishInput() {
        super.onFinishInput()
        suggestionsManager.clearSuggestions()
    }

    override fun onCreateCandidatesView(): View? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        vim8ImeServiceReference = WeakReference(null)
        inputWindowView = null
    }

    @Composable
    private fun ImeUiWrapper(clearNavigationBar: Boolean) {
        ProvideLocalizedResources(resourcesContext) {
            ProvideKeyboardHeight {
                val keyboardHeight = LocalKeyboardHeight.current
                CompositionLocalProvider(
                    LocalInputFeedbackController provides inputFeedbackController
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        // Since Android 15 the keyboard window is drawn under the navigation
                        // bar (edge-to-edge), so the docked keyboard keeps its keys above it.
                        // The gesture area can be taller than the bar itself (Honor, Samsung),
                        // so the larger of the two is cleared, plus a gap the user can adjust.
                        // The surface still fills the space behind them.
                        val clearBar = if (clearNavigationBar) {
                            Modifier.padding(bottom = navigationClearance())
                        } else {
                            Modifier
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(clearBar)
                                .height(keyboardHeight)
                        ) {
                            ImeUi()
                        }
                        SystemUiIme()
                    }
                }
            }
        }
    }

    @Composable
    private fun navigationClearance(): Dp {
        val density = LocalDensity.current
        val gap by prefs.keyboard.bottomGapDp.observeAsState()
        val bottomPx = maxOf(
            WindowInsets.navigationBars.getBottom(density),
            WindowInsets.systemGestures.getBottom(density),
            WindowInsets.tappableElement.getBottom(density)
        )
        return with(density) { bottomPx.toDp() } + gap.dp
    }

    @Composable
    private fun ImeUi() {
        val state by keyboardManager.activeState.collectAsState()
        val wordPredictionEnabled by prefs.wordPrediction.enabled.observeAsState()

        if (wordPredictionEnabled && state.imeUiMode == ImeUiMode.TEXT) {
            SuggestionsBar()
        }

        when (state.imeUiMode) {
            ImeUiMode.TEXT, ImeUiMode.CLIPBOARD -> KeyboardLayout()
            ImeUiMode.NUMERIC -> NumberLayout()
            ImeUiMode.SELECTION -> SelectionLayout()
            ImeUiMode.SYMBOLS -> SymbolsLayout()
        }
    }

    @Composable
    private fun CircleImeUi() {
        ImeTheme {
            ProvideLocalizedResources(resourcesContext) {
                CompositionLocalProvider(
                    LocalInputFeedbackController provides inputFeedbackController
                ) {
                    val state by keyboardManager.activeState.collectAsState()
                    TrackHinges(this@Vim8ImeService, circleState)
                    if (state.imeUiMode == ImeUiMode.TEXT) {
                        SideEffect {
                            if (circleState.panelRect != null) {
                                circleState.panelRect = null
                                circleState.onRegionChanged()
                            }
                        }
                        FloatingCircleLayout(
                            state = circleState,
                            onOpenSettings = { openCircleSettings() },
                            onSwitchKeyboard = {
                                InputMethodUtils.showImePicker(
                                    this@Vim8ImeService
                                )
                            }
                        )
                        SystemUiImeTransparent()
                    } else {
                        // Number pad, selection, symbols and clipboard keep their classic
                        // look, docked at the bottom; only that panel takes touches.
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier.onGloballyPositioned {
                                    val bounds = it.boundsInWindow()
                                    if (circleState.panelRect != bounds) {
                                        circleState.panelRect = bounds
                                        circleState.onRegionChanged()
                                    }
                                }
                            ) {
                                ImeUiWrapper(clearNavigationBar = true)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openCircleSettings() {
        launchActivity(MainActivity::class) {
            it.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            it.putExtra(MainActivity.EXTRA_ROUTE, Routes.Settings.FLOATING_CIRCLE)
        }
    }

    private data class SavedWindowLayout(val window: Int, val inputArea: Int?, val view: Int)

    private fun View.setLayoutHeight(height: Int) {
        val params = layoutParams ?: return
        if (params.height == height) return
        params.height = height
        if (params is LinearLayout.LayoutParams) params.gravity = Gravity.BOTTOM
        if (params is FrameLayout.LayoutParams) params.gravity = Gravity.BOTTOM
        layoutParams = params
    }

    private fun androidx.compose.ui.geometry.Rect.toAndroidRect() = android.graphics.Rect(
        left.toInt(),
        top.toInt(),
        right.toInt(),
        bottom.toInt()
    )

    private inner class ComposeInputView : AbstractComposeView(this) {
        init {
            isHapticFeedbackEnabled = true
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        @Composable
        override fun Content() {
            if (isCircle) {
                CircleImeUi()
            } else {
                ImeLayout(isFloating) {
                    ImeUiWrapper(clearNavigationBar = !isFloating)
                }
            }
        }

        override fun getAccessibilityClassName(): CharSequence {
            return javaClass.name
        }
    }
}
