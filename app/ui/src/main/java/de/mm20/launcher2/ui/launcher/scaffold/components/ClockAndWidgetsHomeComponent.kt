package de.mm20.launcher2.ui.launcher.scaffold.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import de.mm20.launcher2.preferences.WidgetScreenTarget
import de.mm20.launcher2.preferences.ui.ClockWidgetSettings
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.ktx.toDp
import de.mm20.launcher2.ui.launcher.scaffold.LauncherScaffoldState
import de.mm20.launcher2.ui.launcher.widgets.WidgetGrid
import de.mm20.launcher2.ui.launcher.widgets.clock.ClockWidget
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

internal object ClockAndWidgetsHomeComponent : ScaffoldComponent() {
    private var editClock by mutableStateOf(false)
    private var editingWidgets by mutableStateOf(false)
    private var pinnedDock by mutableStateOf(false)
    private val scrollState = ScrollState(0)

    override fun showsPinnedDock(state: LauncherScaffoldState): Boolean = pinnedDock

    override val isAtTop: State<Boolean?> = derivedStateOf {
        !scrollState.canScrollBackward
    }

    override val isAtBottom: State<Boolean?> = derivedStateOf {
        !scrollState.canScrollForward || scrollState.value == 0
    }

    override val drawBackground: Boolean = false

    override val showSearchBar: Boolean = false

    @Composable
    override fun Component(
        modifier: Modifier,
        insets: PaddingValues,
        state: LauncherScaffoldState
    ) {
        val scope = rememberCoroutineScope()

        val clockWidgetSettings: ClockWidgetSettings = koinInject()
        val fillHeight by remember { clockWidgetSettings.fillHeight }.collectAsState(null)

        if (fillHeight == null) return

        // Personal build: dock pinned just above the search bar (see MODIFICATIONS.md)
        val dockAboveSearchBar by remember { clockWidgetSettings.dockAboveSearchBar }.collectAsState(false)
        val pinDock = dockAboveSearchBar && !editClock
        SideEffect { pinnedDock = pinDock }

        val topPadding by animateDpAsState(if (editClock) 80.dp else 0.dp)
        val previousScroll = remember { mutableIntStateOf(scrollState.value) }

        // Personal build: observe scrolling without recomposing the home screen on every frame
        LaunchedEffect(state) {
            snapshotFlow { scrollState.value }.collect { value ->
                val delta = value - previousScroll.intValue
                previousScroll.intValue = value
                if (!editClock && !editingWidgets) {
                    state.onComponentScroll(delta.toFloat())
                }
            }
        }
        val isScrolledToTop by remember { derivedStateOf { scrollState.value == 0 } }

        Column(
            modifier = modifier
                .verticalScroll(scrollState, enabled = !state.isDragged)
                .padding(horizontal = 8.dp)
                .padding(top = topPadding)
                .padding(insets)
                // Assumes the pinned dock is drawn over the bottom of this column.
                .padding(bottom = if (pinDock) state.pinnedDockHeight.toDp() else 0.dp),
        ) {
            val bottomPadding by animateDpAsState(
                if (fillHeight == true && isScrolledToTop) insets.calculateBottomPadding()
                else 0.dp
            )

            ClockWidget(
                modifier = Modifier
                    .fillMaxWidth()
                    then if (fillHeight == true) {
                        Modifier
                            .padding(bottom = bottomPadding)
                            .height(
                                state.size.height.toDp() - insets.calculateTopPadding() - insets.calculateBottomPadding() -
                                    (if (pinDock) state.pinnedDockHeight.toDp() else 0.dp)
                            )
                } else Modifier,
                editMode = editClock,
                fillScreenHeight = fillHeight == true,
                showDock = !dockAboveSearchBar,
            )
            WidgetGrid(
                modifier = Modifier
                    .padding(top = 16.dp),
                parentId = WidgetScreenTarget.Default.id,
                scrollState = scrollState,
                onEditingChange = {
                    editingWidgets = it
                    // The clock editor keeps the scaffold locked until it closes itself.
                    scope.launch { if (it) state.lock() else if (!editClock) state.unlock() }
                },
                menuItems = { dismiss ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_edit_clock)) },
                        leadingIcon = { Icon(painterResource(R.drawable.edit_24px), null) },
                        onClick = {
                            dismiss()
                            scope.launch { state.lock(hideSearchBar = true) }
                            editClock = true
                        },
                    )
                },
                onDoubleTap = {
                    if (!state.isLocked) scope.launch { state.onDoubleTap() }
                },
                endEditingRequests = state.endEditingRequests,
            )
        }
        if (editClock) {
            BackHandler {
                editClock = false
                scope.launch { state.unlock() }
            }
        }
        AnimatedVisibility(
            editClock,
            modifier = Modifier.zIndex(10f),
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.preference_screen_clockwidget)) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            editClock = false
                            scope.launch { state.unlock() }
                        }
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back_24px),
                            stringResource(R.string.action_done)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    }

    override suspend fun onDismiss(state: LauncherScaffoldState) {
        super.onDismiss(state)
        scrollState.scrollTo(0)
    }
}
