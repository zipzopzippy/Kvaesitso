package de.mm20.launcher2.ui.launcher.scaffold.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.preferences.WidgetScreenTarget
import de.mm20.launcher2.ui.ktx.toDp
import de.mm20.launcher2.ui.launcher.scaffold.LauncherScaffoldState
import de.mm20.launcher2.ui.launcher.widgets.WidgetGrid
import kotlinx.coroutines.launch

private val DockOverlap = 8.dp

internal class WidgetsComponent(
    private val target: WidgetScreenTarget
) : ScaffoldComponent() {

    companion object {
        /**
         * Cache for widget component instances.
         * Components are created lazily only when needed.
         */
        private val componentCache = mutableMapOf<WidgetScreenTarget, WidgetsComponent>()

        /**
         * Get or create a WidgetsComponent for the given target.
         * This ensures we reuse the same instance for each target.
         */
        fun forTarget(target: WidgetScreenTarget): WidgetsComponent {
            return componentCache.getOrPut(target) {
                WidgetsComponent(target)
            }
        }
    }

    private val scrollState = ScrollState(0)

    // The wallpaper shows through, like on the home screen.
    override val drawBackground: Boolean = false

    override fun showsPinnedDock(state: LauncherScaffoldState): Boolean = state.dockEnabled

    override val allowsOtherSwipes: Boolean = true

    override val isAtTop: State<Boolean?> = derivedStateOf {
        !scrollState.canScrollBackward
    }

    override val isAtBottom: State<Boolean?> = derivedStateOf {
        !scrollState.canScrollForward
    }

    @Composable
    override fun Component(
        modifier: Modifier,
        insets: PaddingValues,
        state: LauncherScaffoldState
    ) {
        var editing by remember { mutableStateOf(false) }

        // Widgets may reach into the empty space above the dock's icons, which is often what a whole extra row needs.
        val dockPadding =
            if (state.dockEnabled) (state.pinnedDockHeight.toDp() - DockOverlap).coerceAtLeast(0.dp) else 0.dp

        val scope = rememberCoroutineScope()

        val scrollConnection = remember(state) {
            object: NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    val delta = consumed.y
                    if (!editing) {
                        state.onComponentScroll(-delta)
                    }
                    return super.onPostScroll(consumed, available, source)
                }
            }
        }

        BoxWithConstraints(modifier = modifier) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollConnection)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 8.dp)
                    .padding(insets)
                    .padding(bottom = dockPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WidgetGrid(
                    modifier = Modifier.widthIn(max = 900.dp),
                    parentId = target.id,
                    scrollState = scrollState,
                    // The column only scrolls when widgets reach past this height.
                    height = viewportHeight - insets.calculateTopPadding() - insets.calculateBottomPadding() - dockPadding,
                    onEditingChange = {
                        editing = it
                        scope.launch { if (it) state.lock() else state.unlock() }
                    },
                    endEditingRequests = state.endEditingRequests,
                )
            }
        }
    }

    override suspend fun onDismiss(state: LauncherScaffoldState) {
        super.onDismiss(state)
        scrollState.scrollTo(0)
    }
}
