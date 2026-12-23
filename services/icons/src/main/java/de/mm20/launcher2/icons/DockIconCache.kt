package de.mm20.launcher2.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Process
import android.util.AtomicFile
import android.util.Log
import de.mm20.launcher2.search.AppShortcut
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.SavableSearchable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

data class CachedDock(
    val columns: Int,
    val settings: LauncherIconRenderSettings,
    /** One entry per dock item, null if there is no image for that item. */
    val items: List<CachedDockIcon?>,
)

data class CachedDockIcon(
    val key: String,
    val bitmap: Bitmap,
    /** False if the icon must not be clipped to the icon shape. */
    val hasBackground: Boolean,
    /** The epoch day that this icon is valid for, or null if it doesn't depend on the date. */
    val validOn: Long?,
)

/**
 * Keeps the last known dock on disk, so that it can be drawn right after a cold start, before the
 * actual items and their icons have been loaded.
 */
class DockIconCache internal constructor(
    context: Context,
    private val iconService: IconService,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = AtomicFile(File(context.cacheDir, "dock"))

    private val _dock = MutableStateFlow<CachedDock?>(null)
    val dock: StateFlow<CachedDock?> = _dock

    init {
        scope.launch { _dock.compareAndSet(null, read()) }
    }

    /**
     * Keep the cache up to date with the given dock [items], until cancelled.
     */
    @OptIn(FlowPreview::class)
    suspend fun record(
        items: Flow<Pair<Int, List<SavableSearchable>>>,
        settings: LauncherIconRenderSettings,
    ) {
        items.flatMapLatest { (columns, items) ->
            if (items.isEmpty()) return@flatMapLatest flowOf(columns to emptyList())
            combine(
                items.map { item ->
                    if (item.isCacheable()) {
                        iconService.getIcon(item, settings.size, homeScreen = true).map { item.key to it }
                    } else {
                        flowOf(item.key to null)
                    }
                }
            ) { columns to it.toList() }
        }
            .distinctUntilChanged()
            // Don't compete with the actual icons on startup
            .debounce(1.seconds)
            .collectLatest { (columns, icons) ->
                withContext(Dispatchers.IO) {
                    val dock = CachedDock(
                        columns = columns,
                        settings = settings,
                        items = icons.map { (key, icon) -> render(key, icon, settings) }
                    )
                    write(dock)
                    _dock.value = dock
                }
            }
    }

    private suspend fun render(
        key: String,
        icon: LauncherIcon?,
        settings: LauncherIconRenderSettings,
    ): CachedDockIcon? {
        val static = when (icon) {
            is StaticLauncherIcon -> icon
            is DynamicLauncherIcon -> icon.getIcon(System.currentTimeMillis())
            null -> return null
        }
        when (static.foregroundLayer) {
            // These are not part of the rendered bitmap
            is ClockLayer, is TintedClockLayer, is TextLayer, is VectorLayer -> return null
            else -> {}
        }
        return CachedDockIcon(
            key = key,
            bitmap = static.render(settings),
            hasBackground = static.backgroundLayer !is TransparentLayer,
            validOn = if (icon is DynamicLauncherIcon) LocalDate.now().toEpochDay() else null,
        )
    }

    /**
     * Only apps and shortcuts of the main profile are stored. Private space apps must not be
     * visible while the private space is locked.
     */
    private fun SavableSearchable.isCacheable(): Boolean {
        val user = when (this) {
            is Application -> user
            is AppShortcut -> user
            else -> return false
        }
        return user == Process.myUserHandle()
    }

    private fun write(dock: CachedDock) {
        val stream = try {
            file.startWrite()
        } catch (e: IOException) {
            Log.w("MM20", "Could not write dock cache", e)
            return
        }
        try {
            val out = DataOutputStream(stream.buffered())
            out.writeInt(Version)
            out.writeInt(dock.columns)
            with(dock.settings) {
                for (it in intArrayOf(size, fgThemeColor, bgThemeColor, fgTone, bgTone)) {
                    out.writeInt(it)
                }
            }
            out.writeInt(dock.items.size)
            for (item in dock.items) {
                out.writeBoolean(item != null)
                if (item == null) continue
                out.writeUTF(item.key)
                out.writeBoolean(item.hasBackground)
                out.writeLong(item.validOn ?: -1L)
                val image = ByteArrayOutputStream().also {
                    item.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }.toByteArray()
                out.writeInt(image.size)
                out.write(image)
            }
            out.flush()
            file.finishWrite(stream)
        } catch (e: IOException) {
            Log.w("MM20", "Could not write dock cache", e)
            file.failWrite(stream)
        }
    }

    private fun read(): CachedDock? {
        return try {
            DataInputStream(file.openRead().buffered()).use { input ->
                if (input.readInt() != Version) return null
                val columns = input.readInt()
                val settings = LauncherIconRenderSettings(
                    size = input.readInt(),
                    fgThemeColor = input.readInt(),
                    bgThemeColor = input.readInt(),
                    fgTone = input.readInt(),
                    bgTone = input.readInt(),
                )
                val today = LocalDate.now().toEpochDay()
                val items = List(input.readInt()) {
                    if (!input.readBoolean()) return@List null
                    val key = input.readUTF()
                    val hasBackground = input.readBoolean()
                    val validOn = input.readLong().takeIf { it >= 0 }
                    val image = ByteArray(input.readInt()).also { input.readFully(it) }
                    if (validOn != null && validOn != today) return@List null
                    CachedDockIcon(
                        key = key,
                        bitmap = BitmapFactory.decodeByteArray(image, 0, image.size)
                            ?: return@List null,
                        hasBackground = hasBackground,
                        validOn = validOn,
                    )
                }
                CachedDock(columns, settings, items)
            }
        } catch (_: IOException) {
            // Doesn't exist yet, or is damaged
            null
        }
    }

    companion object {
        private const val Version = 1
    }
}
