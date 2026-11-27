package com.nuvio.app.features.details

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.SurfaceEdge
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.components.ParentsGuideCompatibilityIcon
import com.nuvio.app.features.details.components.ParentsGuideIndicatorPickerContent
import com.nuvio.app.features.details.components.parentsGuideCompatibilityColor
import com.nuvio.app.features.details.components.parentsGuideCompatibilityLabel
import com.nuvio.app.features.settings.ThemeSettingsRepository
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_close
import nuvio.composeapp.generated.resources.parents_guide_indicator_picker_title
import org.jetbrains.compose.resources.stringResource

/** Matches IMDb Parents Guide pages such as `https://www.imdb.com/title/tt1234567/parentalguide/`. */
private val GuideUrlPattern = Regex("""imdb\.com/title/(tt\d+)/parentalguide""")

private const val OverlayMarginDp = 16
private const val BubbleSizeDp = 52

/** Delay before the fallback re-add of the overlay window after `onStop`. */
private const val PendingShowDelayMillis = 400L

/**
 * Android side of [ParentsGuideOverlay]: a `TYPE_APPLICATION_OVERLAY` window that floats a small
 * Compose bubble (and its indicator panel) above the external Custom Tab showing the IMDb guide.
 *
 * The window only exists while a guide page is open externally and is torn down again as soon as
 * the app returns to the foreground (`MainActivity` calls [hide] on start). It requires the
 * `SYSTEM_ALERT_WINDOW` permission, which is requested when the setting is enabled.
 */
internal actual object ParentsGuideOverlay {
    private var appContext: Context? = null
    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var overlayOwner: OverlayOwner? = null
    private var floatingEnabled = false

    /** Title id waiting for the app to go to the background before its window is added. */
    private var pendingTitleId: String? = null
    private var pendingShowTask: Runnable? = null

    actual fun isSupported(): Boolean = true

    fun initialize(context: Context) {
        appContext = context.applicationContext
        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        floatingEnabled = ParentsGuideIndicatorStorage.loadFloatingButton()
    }

    actual fun onGuideUrlOpened(url: String) {
        if (!floatingEnabled) return
        val titleId = GuideUrlPattern.find(url)?.groupValues?.get(1) ?: return
        val context = appContext ?: return
        if (!Settings.canDrawOverlays(context)) return
        // Only remember the page. Adding the window right here races the Custom Tab's
        // creation and first paint, which can leave a black area behind the bubble.
        // MainActivity calls showPending() from onStop, once the browser owns the screen.
        pendingTitleId = titleId
    }

    /**
     * Adds the pending overlay window, called from `MainActivity`'s `onStop` once the external
     * Custom Tab owns the screen. The window is added right there, and a delayed fallback re-adds
     * it if the browser's own window transition tore it down; [hide] cancels that fallback when
     * the app comes back to the foreground first.
     */
    fun showPending() {
        val titleId = pendingTitleId ?: return
        val context = appContext ?: return
        pendingTitleId = null
        onMain {
            show(context, titleId)
            val handler = Handler(Looper.getMainLooper())
            pendingShowTask?.let(handler::removeCallbacks)
            val fallbackTask = Runnable {
                val view = overlayView
                if (view == null || !view.isAttachedToWindow) show(context, titleId)
            }
            pendingShowTask = fallbackTask
            handler.postDelayed(fallbackTask, PendingShowDelayMillis)
        }
    }

    actual fun onFloatingButtonChanged(enabled: Boolean) {
        floatingEnabled = enabled
        if (!enabled) {
            onMain { hide() }
            return
        }
        val context = appContext ?: return
        if (!Settings.canDrawOverlays(context)) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    /** Removes the floating window, e.g. when the app comes back to the foreground. */
    fun hide() {
        pendingTitleId = null
        pendingShowTask?.let { task ->
            Handler(Looper.getMainLooper()).removeCallbacks(task)
        }
        pendingShowTask = null
        val view = overlayView ?: return
        overlayView = null
        val owner = overlayOwner
        overlayOwner = null
        runCatching { windowManager?.removeView(view) }
        owner?.destroy()
    }

    private fun show(context: Context, titleId: String) {
        hide()
        val manager = windowManager ?: return
        val owner = OverlayOwner()
        val view = ComposeView(context).apply {
            // Explicit transparency: the window must never paint a solid background of its
            // own over the Custom Tab behind the bubble.
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setContent {
                OverlayContent(
                    titleId = titleId,
                    onClose = { hide() },
                )
            }
        }
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeViewModelStoreOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        owner.resume()
        val density = context.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (OverlayMarginDp * density).toInt()
            y = (OverlayMarginDp * density).toInt()
        }
        if (runCatching { manager.addView(view, params) }.isFailure) {
            owner.destroy()
            return
        }
        overlayView = view
        overlayOwner = owner
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else Handler(Looper.getMainLooper()).post(block)
    }
}

/** Lifecycle + view-model + saved-state owners for a Compose view hosted in its own window. */
private class OverlayOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry.createUnsafe(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    init {
        savedStateController.performRestore(null)
    }

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    fun resume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

@Composable
private fun OverlayContent(
    titleId: String,
    onClose: () -> Unit,
) {
    var panelVisible by remember { mutableStateOf(false) }
    val indicatorState by ParentsGuideIndicatorRepository.uiState.collectAsState()
    val indicator = indicatorState.indicators[titleId]

    val selectedTheme by remember {
        ThemeSettingsRepository.ensureLoaded()
        ThemeSettingsRepository.selectedTheme
    }.collectAsState()
    val amoledEnabled by remember { ThemeSettingsRepository.amoledEnabled }.collectAsState()
    val customThemeColors by remember { ThemeSettingsRepository.customThemeColors }.collectAsState()

    NuvioTheme(
        appTheme = selectedTheme,
        amoled = amoledEnabled,
        customThemeColors = customThemeColors,
    ) {
        if (panelVisible) {
            OverlayPanel(
                current = indicator,
                onSelect = { state ->
                    ParentsGuideIndicatorRepository.setIndicator(titleId, state)
                    // Go back to the bubble so the chosen state stays visible instead of the
                    // floating button looking like it vanished with the panel.
                    panelVisible = false
                },
                onClear = {
                    ParentsGuideIndicatorRepository.setIndicator(titleId, null)
                    panelVisible = false
                },
                onClose = onClose,
            )
        } else {
            OverlayBubble(
                indicator = indicator,
                onClick = { panelVisible = true },
            )
        }
    }
}

@Composable
private fun OverlayBubble(
    indicator: ParentsGuideCompatibility?,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val pickerTitle = stringResource(Res.string.parents_guide_indicator_picker_title)
    val stateLabel = indicator?.let { parentsGuideCompatibilityLabel(it) }
    val accessibleName = if (stateLabel != null) {
        "$pickerTitle, $stateLabel"
    } else {
        pickerTitle
    }
    val containerColor = if (indicator != null) {
        parentsGuideCompatibilityColor(indicator).copy(alpha = 0.24f)
    } else {
        tokens.colors.surfaceDialog
    }
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, SurfaceEdge),
        modifier = Modifier
            .size(BubbleSizeDp.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = accessibleName },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (indicator != null) {
                ParentsGuideCompatibilityIcon(
                    state = indicator,
                    contentDescription = null,
                    iconSize = 24.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = tokens.colors.textMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun OverlayPanel(
    current: ParentsGuideCompatibility?,
    onSelect: (ParentsGuideCompatibility) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val closeLabel = stringResource(Res.string.action_close)
    Surface(
        shape = tokens.shapes.dialog,
        color = tokens.colors.surfaceDialog,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, SurfaceEdge),
        modifier = Modifier.widthIn(max = 320.dp),
    ) {
        Column(
            modifier = Modifier.padding(tokens.spacing.dialogPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.listGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.parents_guide_indicator_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = closeLabel,
                        tint = tokens.colors.textMuted,
                    )
                }
            }
            ParentsGuideIndicatorPickerContent(
                current = current,
                onSelect = onSelect,
                onClear = onClear,
            )
        }
    }
}
