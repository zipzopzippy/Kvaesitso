package de.mm20.launcher2.ui.launcher.widgets.external

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Outline
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.core.view.allViews
import androidx.core.view.setPadding
import de.mm20.launcher2.ktx.isAtLeastApiLevel

// The corner radius widgets are clipped to on Android 12+.
internal fun appWidgetCornerRadius(context: Context): Float {
    return if (isAtLeastApiLevel(31)) {
        context.resources.getDimension(android.R.dimen.system_app_widget_background_radius)
    } else {
        16 * context.resources.displayMetrics.density
    }
}

class LauncherAppWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return LauncherAppWidgetHostView(context)
    }
}

// Clips a widget to the system widget corner radius the way the stock launcher does on Android 12+.
class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    var enforceRoundedCorners = false
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    // The framework adds its default padding here, on creation and again whenever the provider's info changes.
    // The view never has any; spacing around widgets is up to the layout they are in.
    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        setPadding(0)
    }

    private val cornerRect = Rect()
    private val cornerRadius by lazy { appWidgetCornerRadius(context) }

    private val roundedOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(cornerRect, cornerRadius)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        updateRoundedCorners()
    }

    private fun updateRoundedCorners() {
        val background = if (enforceRoundedCorners && isAtLeastApiLevel(31)) findBackground() else null
        // A widget that clips its own android:id/background has opted out.
        if (background == null || background.id == android.R.id.background && background.clipToOutline) {
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = false
            return
        }
        cornerRect.set(0, 0, background.width, background.height)
        offsetDescendantRectToMyCoords(background, cornerRect)
        outlineProvider = roundedOutline
        clipToOutline = true
        invalidateOutline()
    }

    private fun findBackground(): View? {
        return allViews.filter { it.id == android.R.id.background }.singleOrNull()
            ?: getChildAt(0)?.let { findDrawnBackground(it) }
    }

    // Without a declared background, the first view down a single-child chain that draws one.
    // Widgets that draw no background at all are left unclipped.
    private fun findDrawnBackground(view: View): View? {
        if (view.visibility != View.VISIBLE) return null
        val drawable = view.background
        if (drawable != null && drawable.isVisible && drawable.alpha > 0) return view
        if (view is ViewGroup && view.childCount == 1) return findDrawnBackground(view.getChildAt(0))
        return null
    }
}
