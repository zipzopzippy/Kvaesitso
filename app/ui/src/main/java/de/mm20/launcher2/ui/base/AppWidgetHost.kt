package de.mm20.launcher2.ui.base

import android.appwidget.AppWidgetHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.mm20.launcher2.crashreporter.CrashReporter
import de.mm20.launcher2.services.widgets.WidgetsService
import de.mm20.launcher2.ui.launcher.widgets.external.LauncherAppWidgetHost
import kotlinx.coroutines.awaitCancellation
import org.koin.compose.koinInject

val LocalAppWidgetHost =
    staticCompositionLocalOf<AppWidgetHost> { throw IllegalStateException("AppWidgetHost is not provided") }

@Composable
fun ProvideAppWidgetHost(
    content: @Composable () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val widgetHost = remember { LauncherAppWidgetHost(context.applicationContext, 44203) }
    val widgetsService: WidgetsService = koinInject()
    LaunchedEffect(widgetHost) {
        widgetsService.deleteUnusedAppWidgetIds(widgetHost)
    }
    LaunchedEffect(null) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            widgetHost.startListening()
            try {
                awaitCancellation()
            } finally {
                try {
                    widgetHost.stopListening()
                } catch (e: Exception) {
                    CrashReporter.logException(e)
                }
            }
        }
    }
    CompositionLocalProvider(LocalAppWidgetHost provides widgetHost, content = content)
}