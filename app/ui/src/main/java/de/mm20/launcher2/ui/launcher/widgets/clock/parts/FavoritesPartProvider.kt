package de.mm20.launcher2.ui.launcher.widgets.clock.parts

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.icons.CachedDock
import de.mm20.launcher2.icons.CachedDockIcon
import de.mm20.launcher2.icons.DockIconCache
import de.mm20.launcher2.preferences.ui.UiSettings
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.searchable.PinnedLevel
import de.mm20.launcher2.services.favorites.FavoritesService
import de.mm20.launcher2.ui.component.LocalCachedIcons
import de.mm20.launcher2.ui.component.ShapedLauncherIcon
import de.mm20.launcher2.ui.component.launcherIconRenderSettings
import de.mm20.launcher2.ui.launcher.search.common.grid.SearchResultGrid
import de.mm20.launcher2.ui.layout.BottomReversed
import de.mm20.launcher2.ui.locals.LocalGridSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class FavoritesPartProvider(
    // Fills the rows from the bottom up.
    private val reverseRows: Boolean = false,
) : PartProvider, KoinComponent {

    private val favoritesService: FavoritesService by inject()
    private val uiSettings: UiSettings by inject()
    private val dockIconCache: DockIconCache by inject()

    override fun getRanking(context: Context): Flow<Int> = flow {
        emit(Int.MAX_VALUE)
    }

    @Composable
    override fun Component(compactLayout: Boolean) {
        // Null until loaded
        val dock by remember { getDock() }.collectAsState(null)

        val cachedDock by dockIconCache.dock.collectAsState()
        val renderSettings = launcherIconRenderSettings()
        val cachedIcons = remember(cachedDock, renderSettings) {
            cachedDock
                ?.takeIf { it.settings == renderSettings }
                ?.items?.filterNotNull()?.associateBy { it.key }
                ?: emptyMap()
        }

        LaunchedEffect(renderSettings) {
            dockIconCache.record(snapshotFlow { dock }.filterNotNull(), renderSettings)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            val (columns, favorites) = dock ?: (0 to null)
            if (favorites != null) {
                CompositionLocalProvider(LocalCachedIcons provides cachedIcons) {
                    SearchResultGrid(
                        items = favorites,
                        showLabels = false,
                        columns = columns.coerceAtMost(favorites.size),
                        reverse = reverseRows,
                        transitionKey = null,
                    )
                }
            } else {
                cachedDock?.let { DockPlaceholder(it, cachedIcons) }
            }
        }
    }

    /**
     * The number of columns, and the items in the dock
     */
    private fun getDock(): Flow<Pair<Int, List<SavableSearchable>>> {
        return combine(
            uiSettings.gridSettings.map { it.columnCount },
            uiSettings.dockRows,
        ) { columns, rows -> columns to rows }
            .distinctUntilChanged()
            .flatMapLatest { (columns, rows) ->
                favoritesService.getFavorites(
                    excludeTypes = listOf("tag"),
                    minPinnedLevel = PinnedLevel.FrequentlyUsed,
                    limit = columns * rows
                ).map { columns to it }
            }
    }

    /**
     * The dock as it was last seen, with the same layout as the actual grid
     */
    @Composable
    private fun DockPlaceholder(dock: CachedDock, icons: Map<String, CachedDockIcon>) {
        val columns = dock.columns.coerceAtMost(dock.items.size)
        if (columns < 1) return
        Column(
            modifier = Modifier.padding(4.dp),
            verticalArrangement = if (reverseRows) Arrangement.BottomReversed else Arrangement.Top,
        ) {
            for (row in dock.items.chunked(columns)) {
                Row {
                    for (item in row) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ShapedLauncherIcon(
                                modifier = Modifier.padding(4.dp),
                                size = LocalGridSettings.current.iconSize.dp,
                                placeholder = { item?.let { icons[it.key] } },
                            )
                        }
                    }
                    repeat(columns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}