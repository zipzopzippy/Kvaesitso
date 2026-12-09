package de.mm20.launcher2.ui.launcher.scaffold.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.preferences.ui.ClockWidgetSettings
import de.mm20.launcher2.ui.ktx.toDp
import de.mm20.launcher2.ui.launcher.scaffold.LauncherScaffoldState
import de.mm20.launcher2.ui.launcher.widgets.clock.ClockWidget
import org.koin.compose.koinInject

internal object ClockHomeComponent : ScaffoldComponent() {
    private var pinnedDock by mutableStateOf(false)

    override fun showsPinnedDock(state: LauncherScaffoldState): Boolean = pinnedDock

    override val drawBackground: Boolean = false

    override var isAtTop: State<Boolean?> = mutableStateOf(true)
    override var isAtBottom: State<Boolean?> = mutableStateOf(true)

    @Composable
    override fun Component(
        modifier: Modifier,
        insets: PaddingValues,
        state: LauncherScaffoldState,
    ) {
        val clockWidgetSettings: ClockWidgetSettings = koinInject()
        val fillHeight by remember { clockWidgetSettings.fillHeight }.collectAsState(null)
        val dockAboveSearchBar by remember { clockWidgetSettings.dockAboveSearchBar }.collectAsState(false)
        SideEffect { pinnedDock = dockAboveSearchBar }

        if (fillHeight == null) return

        ClockWidget(
            modifier = modifier
                .padding(insets)
                // Assumes the pinned dock is drawn over the bottom of this page.
                .padding(bottom = if (dockAboveSearchBar) state.pinnedDockHeight.toDp() else 0.dp)
                .pointerInput(Unit) {},
            fillScreenHeight = fillHeight == true,
            showDock = !dockAboveSearchBar,
        )
    }
}
