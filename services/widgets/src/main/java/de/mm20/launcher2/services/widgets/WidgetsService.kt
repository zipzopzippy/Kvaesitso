package de.mm20.launcher2.services.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import androidx.core.content.getSystemService
import de.mm20.launcher2.preferences.ui.ClockWidgetSettings
import de.mm20.launcher2.widgets.WidgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class WidgetsService(
    private val context: Context,
    private val widgetRepository: WidgetRepository,
    private val clockWidgetSettings: ClockWidgetSettings,
) {
    suspend fun getAppWidgetProviders(): List<AppWidgetProviderInfo> = withContext(Dispatchers.IO) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val launcherApps =
            context.getSystemService<LauncherApps>() ?: return@withContext emptyList()
        val profiles = launcherApps.profiles
        val widgets = mutableListOf<AppWidgetProviderInfo>()
        for (profile in profiles) {
            widgets.addAll(appWidgetManager.getInstalledProvidersForProfile(profile))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Ignore widgets that the launcher is not supposed to access
            widgets.filter {
                it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0
            }
        } else {
            widgets
        }
    }

    private val unusedAppWidgetIdsDeleted = AtomicBoolean(false)

    // Frees ids no longer placed anywhere (the custom clock's id lives in its settings).
    // Once per process: later, ids being bound or waiting for undo aren't in the table yet.
    suspend fun deleteUnusedAppWidgetIds(appWidgetHost: AppWidgetHost) {
        if (!unusedAppWidgetIdsDeleted.compareAndSet(false, true)) return
        val used = widgetRepository.getAppWidgetIds().toMutableSet()
        clockWidgetSettings.custom.first().widgetId?.let { used += it }
        for (id in appWidgetHost.appWidgetIds) {
            if (id !in used) appWidgetHost.deleteAppWidgetId(id)
        }
    }

    companion object {
        const val AppWidgetHostId = 44203
    }
}
