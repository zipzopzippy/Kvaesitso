package de.mm20.launcher2.ui.launcher.widgets

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.base.LocalAppWidgetHost
import de.mm20.launcher2.ui.launcher.sheets.WidgetGridSpec
import de.mm20.launcher2.ui.launcher.sheets.WidgetPickerSheet
import de.mm20.launcher2.ui.launcher.widgets.external.AppWidgetHost
import de.mm20.launcher2.ui.launcher.widgets.external.appWidgetCornerRadius
import de.mm20.launcher2.ui.locals.LocalPreferDarkContentOverWallpaper
import de.mm20.launcher2.ui.locals.LocalSnackbarHostState
import de.mm20.launcher2.ui.theme.transparency.transparency
import de.mm20.launcher2.widgets.Widget
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private val WidgetPadding = 4.dp
private val HandleSize = 24.dp
private val AutoScrollEdge = 72.dp
private const val AutoScrollMaxSpeed = 24f

private enum class ResizeEdge { Left, Top, Right, Bottom }

private val GridRectSaver = Saver<GridRect?, IntArray>(
    save = { it?.let { intArrayOf(it.x, it.y, it.width, it.height) } },
    restore = { GridRect(it[0], it[1], it[2], it[3]) },
)

private class ResizeState(
    val widgetId: UUID,
    val start: GridRect,
    val edge: ResizeEdge,
    val spans: WidgetSpans,
) {
    var delta by mutableStateOf(Offset.Zero)
}

// A cell grid of app widgets with the stock launcher's editing: long press to pick up and move,
// release to get the resize frame and the widget menu, long press on empty space to add one.
@Composable
fun WidgetGrid(
    parentId: UUID,
    scrollState: ScrollState,
    onEditingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    // A fixed page height: widgets have to fit inside it and the grid never grows past it.
    // Without one the grid grows downwards with a spare row for dropping and adding.
    height: Dp? = null,
    // Items for a menu on long press of empty space; without them that long press opens the widget picker.
    menuItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
    // The grid takes the taps on its empty space, so it passes double taps on to the screen's own gesture.
    onDoubleTap: (() -> Unit)? = null,
    // Each change ends the editing (deselects the widget), e.g. when the search bar is tapped.
    endEditingRequests: Int = 0,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = LocalSnackbarHostState.current
    val appWidgetHost = LocalAppWidgetHost.current
    // Widgets are clipped to the system widget radius (Android 12+); frames and outlines follow it.
    val widgetCornerRadius = remember(context, density) {
        with(density) { appWidgetCornerRadius(context).toDp() }
    }

    val viewModel: WidgetsVM = viewModel(
        key = "widget-grid-$parentId",
        factory = WidgetsVM.Factory(parentId),
    )
    val widgets by viewModel.widgets.collectAsState()
    val columns by viewModel.columns.collectAsState()
    val addButton by viewModel.addButton.collectAsState()

    var selectedId by remember { mutableStateOf<UUID?>(null) }
    var draggedId by remember { mutableStateOf<UUID?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragPointer by remember { mutableStateOf(Offset.Zero) }
    var resize by remember { mutableStateOf<ResizeState?>(null) }
    var addMenuAt by remember { mutableStateOf<Offset?>(null) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    // Saved like showPicker, so a widget configured across an activity recreation still lands on the long-pressed spot.
    var pickerTarget by rememberSaveable(stateSaver = GridRectSaver) { mutableStateOf<GridRect?>(null) }
    var gridCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var addButtonHeight by remember { mutableIntStateOf(0) }

    val currentOnEditingChange by rememberUpdatedState(onEditingChange)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val hasDoubleTap = onDoubleTap != null
    LaunchedEffect(Unit) {
        snapshotFlow { selectedId != null || draggedId != null }
            .drop(1)
            .collect { currentOnEditingChange(it) }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (selectedId != null || draggedId != null) currentOnEditingChange(false)
        }
    }

    BackHandler(enabled = selectedId != null) {
        selectedId = null
    }

    val initialEndEditingRequests = remember { endEditingRequests }
    LaunchedEffect(endEditingRequests) {
        if (endEditingRequests != initialEndEditingRequests) selectedId = null
    }

    val widgetList = widgets ?: return
    val columnCount = columns ?: return

    fun showNoRoom() {
        lifecycleOwner.lifecycleScope.launch {
            snackbarHostState.showSnackbar(context.getString(R.string.widget_no_room))
        }
    }

    fun removeWidget(widget: Widget, minSpans: WidgetSpans?, rowLimit: Int?) {
        selectedId = null
        viewModel.removeWidget(widget)
        lifecycleOwner.lifecycleScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.widget_removed),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (result != SnackbarResult.ActionPerformed) {
                appWidgetHost.deleteAppWidgetId(widget.appWidgetId)
                return@launch
            }
            val restored = viewModel.restoreWidget(
                widget = widget,
                minWidth = minSpans?.minWidth ?: widget.width,
                minHeight = minSpans?.minHeight ?: widget.height,
                maxRows = rowLimit,
            )
            if (!restored) {
                appWidgetHost.deleteAppWidgetId(widget.appWidgetId)
                snackbarHostState.showSnackbar(context.getString(R.string.widget_no_room))
            }
        }
    }

    fun configureWidget(widget: Widget) {
        selectedId = null
        appWidgetHost.startAppWidgetConfigureActivityForResult(
            lifecycleOwner as Activity,
            widget.appWidgetId,
            0,
            0,
            if (Build.VERSION.SDK_INT < 34) {
                null
            } else {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
        ) {
            val cellSize = maxWidth / columnCount
            val cellPx = with(density) { cellSize.toPx() }
            val rows = widgetList.maxOfOrNull { it.rect.bottom } ?: 0
            val pageHeight = height?.let {
                it - with(density) { (if (addButton == true) addButtonHeight else 0).toDp() }
            }
            val rowLimit = pageHeight?.let { (it / cellSize).toInt().coerceAtLeast(1) }

            fun openPickerAt(at: Offset) {
                pickerTarget = GridRect(
                    x = (at.x / cellPx).toInt().coerceIn(0, columnCount - 1),
                    y = (at.y / cellPx).toInt(),
                    width = 1,
                    height = 1,
                )
                showPicker = true
            }

            // Widgets placed before the page had a fixed size can reach past it; keep them reachable.
            val gridHeight = if (pageHeight != null) maxOf(pageHeight, cellSize * rows) else cellSize * (rows + 1)

            val dragged = widgetList.find { it.id == draggedId }
            val dropTarget = dragged?.let { snapToGrid(it, dragOffset, cellPx, columnCount, rowLimit) }

            LaunchedEffect(dragged != null && rowLimit == null) {
                if (dragged == null || rowLimit != null) return@LaunchedEffect
                val edge = with(density) { AutoScrollEdge.toPx() }
                while (true) {
                    withFrameNanos { }
                    val coordinates = gridCoordinates?.takeIf { it.isAttached } ?: continue
                    val screenHeight = coordinates.findRootCoordinates().size.height
                    val y = coordinates.localToRoot(dragPointer).y
                    val speed = when {
                        y < edge -> -AutoScrollMaxSpeed * (edge - y) / edge
                        y > screenHeight - edge -> AutoScrollMaxSpeed * (y - screenHeight + edge) / edge
                        else -> 0f
                    }
                    if (speed == 0f) continue
                    // The grid scrolls under a still finger, so the widget moves with it.
                    val consumed = scrollState.scrollBy(speed.coerceIn(-AutoScrollMaxSpeed, AutoScrollMaxSpeed))
                    dragOffset += Offset(0f, consumed)
                    dragPointer += Offset(0f, consumed)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight)
                    .onGloballyPositioned { gridCoordinates = it }
                    .pointerInput(cellPx, columnCount, menuItems, hasDoubleTap) {
                        detectTapGestures(
                            onTap = { selectedId = null },
                            onDoubleTap = if (hasDoubleTap) {
                                {
                                    if (selectedId != null) selectedId = null
                                    else currentOnDoubleTap?.invoke()
                                }
                            } else null,
                            onLongPress = {
                                if (selectedId != null) {
                                    selectedId = null
                                } else {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (menuItems != null) addMenuAt = it else openPickerAt(it)
                                }
                            },
                        )
                    }
            ) {
                for (widget in widgetList) {
                    key(widget.id) {
                        val resizeState = resize?.takeIf { it.widgetId == widget.id }
                        val isDragged = draggedId == widget.id
                        WidgetCell(
                            widget = widget,
                            rect = resizeState?.previewRect(cellPx, columnCount, rowLimit) ?: widget.rect,
                            cellSize = cellSize,
                            cornerRadius = widgetCornerRadius,
                            cellPx = cellPx,
                            isDragged = isDragged,
                            dragOffset = { dragOffset },
                            isSelected = selectedId == widget.id,
                            showMenu = selectedId == widget.id && draggedId == null && resize == null,
                            isEditing = { selectedId != null },
                            onTapWhileEditing = { selectedId = null },
                            onLongPress = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedId = null
                            },
                            onLongPressRelease = { selectedId = widget.id },
                            onDragStart = {
                                selectedId = null
                                dragOffset = Offset.Zero
                                draggedId = widget.id
                            },
                            onDrag = { delta, pointer ->
                                dragOffset += delta
                                dragPointer = pointer
                            },
                            onDragEnd = {
                                val target = snapToGrid(widget, dragOffset, cellPx, columnCount, rowLimit)
                                if (target != widget.rect && !viewModel.moveWidget(widget, target, rowLimit)) showNoRoom()
                                draggedId = null
                                selectedId = widget.id
                            },
                            onRemove = {
                                val spans = AppWidgetManager.getInstance(context).getAppWidgetInfo(widget.appWidgetId)
                                    ?.spans(cellPx, columnCount)
                                removeWidget(widget, spans, rowLimit)
                            },
                            onConfigure = { configureWidget(widget) },
                        )
                    }
                }

                if (dropTarget != null) {
                    Box(
                        modifier = Modifier
                            .offset { gridOffset(dropTarget, cellPx) }
                            .size(cellSize * dropTarget.width, cellSize * dropTarget.height)
                            .padding(WidgetPadding)
                            .border(
                                2.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                RoundedCornerShape(widgetCornerRadius),
                            )
                    )
                }

                val selected = widgetList.find { it.id == selectedId }
                if (selected != null) {
                    val info = remember(selected.appWidgetId) {
                        AppWidgetManager.getInstance(context).getAppWidgetInfo(selected.appWidgetId)
                    }
                    val spans = remember(info, cellPx, columnCount) {
                        info?.spans(cellPx, columnCount)
                    }
                    if (spans != null) {
                        val resizeState = resize?.takeIf { it.widgetId == selected.id }
                        ResizeFrame(
                            rect = resizeState?.previewRect(cellPx, columnCount, rowLimit) ?: selected.rect,
                            spans = spans,
                            cellSize = cellSize,
                            cellPx = cellPx,
                            cornerRadius = widgetCornerRadius + WidgetPadding,
                            onResizeStart = { edge ->
                                resize = ResizeState(selected.id, selected.rect, edge, spans)
                            },
                            onResize = { delta ->
                                resize?.let { it.delta += delta }
                            },
                            onResizeEnd = {
                                val state = resize
                                if (state != null) {
                                    val rect = state.previewRect(cellPx, columnCount, rowLimit)
                                    if (rect != selected.rect && !viewModel.moveWidget(selected, rect, rowLimit)) showNoRoom()
                                }
                                resize = null
                            },
                        )
                    }
                }

                val menuAt = addMenuAt
                if (menuAt != null) {
                    Box(modifier = Modifier.offset { menuAt.round() }) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { addMenuAt = null },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.widget_add_widget)) },
                                leadingIcon = {
                                    Icon(painterResource(R.drawable.widgets_24px), null)
                                },
                                onClick = {
                                    openPickerAt(menuAt)
                                    addMenuAt = null
                                },
                            )
                            menuItems?.invoke(this) { addMenuAt = null }
                        }
                    }
                }
            }

            WidgetPickerSheet(
                expanded = showPicker,
                gridSpec = WidgetGridSpec(columnCount, cellSize),
                onWidgetSelected = {
                    val added = viewModel.addWidget(
                        appWidgetId = it.appWidgetId,
                        spans = it.info.spans(cellPx, columnCount),
                        preferred = pickerTarget,
                        maxRows = rowLimit,
                    )
                    if (!added) {
                        appWidgetHost.deleteAppWidgetId(it.appWidgetId)
                        showNoRoom()
                    }
                },
                onDismiss = { showPicker = false },
            )
        }

        if (addButton == true) {
            Button(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .onSizeChanged { addButtonHeight = it.height }
                    .padding(vertical = 8.dp),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                onClick = {
                    pickerTarget = null
                    showPicker = true
                },
            ) {
                Icon(
                    modifier = Modifier
                        .padding(end = ButtonDefaults.IconSpacing)
                        .size(ButtonDefaults.IconSize),
                    painter = painterResource(R.drawable.add_20px),
                    contentDescription = null,
                )
                Text(stringResource(R.string.widget_add_widget))
            }
        }
    }
}

@Composable
private fun WidgetCell(
    widget: Widget,
    rect: GridRect,
    cellSize: Dp,
    cornerRadius: Dp,
    cellPx: Float,
    isDragged: Boolean,
    dragOffset: () -> Offset,
    isSelected: Boolean,
    showMenu: Boolean,
    isEditing: () -> Boolean,
    onTapWhileEditing: () -> Unit,
    onLongPress: () -> Unit,
    onLongPressRelease: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (delta: Offset, pointer: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onRemove: () -> Unit,
    onConfigure: () -> Unit,
) {
    val context = LocalContext.current
    val info = remember(widget.appWidgetId) {
        AppWidgetManager.getInstance(context).getAppWidgetInfo(widget.appWidgetId)
    }

    val target = gridOffset(rect, cellPx)
    val animatedOffset = remember { Animatable(target, IntOffset.VectorConverter) }
    // Where a drag let go, so the widget slides from there into its new cell.
    var droppedAt by remember { mutableStateOf<IntOffset?>(null) }
    LaunchedEffect(target, isDragged) {
        if (isDragged) return@LaunchedEffect
        droppedAt?.let {
            animatedOffset.snapTo(it)
            droppedAt = null
        }
        animatedOffset.animateTo(target)
    }

    val currentRect by rememberUpdatedState(rect)
    val currentCellPx by rememberUpdatedState(cellPx)
    val currentIsEditing by rememberUpdatedState(isEditing)
    val currentOnTapWhileEditing by rememberUpdatedState(onTapWhileEditing)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnLongPressRelease by rememberUpdatedState(onLongPressRelease)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentDragOffset by rememberUpdatedState(dragOffset)

    Box(
        modifier = Modifier
            .zIndex(if (isDragged) 2f else if (isSelected) 1f else 0f)
            .offset {
                if (isDragged) gridOffset(rect, cellPx) + dragOffset().round()
                else animatedOffset.value
            }
            .size(cellSize * rect.width, cellSize * rect.height)
            .graphicsLayer {
                if (isDragged) {
                    scaleX = 1.04f
                    scaleY = 1.04f
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val editing = currentIsEditing()
                    if (editing) down.consume()
                    val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        awaitPressOutcome(down, consume = editing)
                    }
                    var dragging = false
                    when (outcome) {
                        PressOutcome.Released -> {
                            if (editing) currentOnTapWhileEditing()
                            return@awaitEachGesture
                        }

                        PressOutcome.Moved -> {
                            if (!editing) return@awaitEachGesture
                            dragging = true
                            currentOnDragStart()
                        }

                        PressOutcome.Cancelled -> return@awaitEachGesture
                        null -> currentOnLongPress()
                    }
                    // The grid owns the rest of the gesture; consuming it sends the widget view a cancel.
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        event.changes.forEach { it.consume() }
                        if (!change.pressed) break
                        if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            dragging = true
                            currentOnDragStart()
                        }
                        if (dragging) {
                            val origin = gridOffset(currentRect, currentCellPx)
                            currentOnDrag(
                                change.position - change.previousPosition,
                                Offset(origin.x.toFloat(), origin.y.toFloat()) + currentDragOffset() + change.position,
                            )
                        }
                    }
                    if (dragging) {
                        droppedAt = gridOffset(currentRect, currentCellPx) + currentDragOffset().round()
                        currentOnDragEnd()
                    } else {
                        currentOnLongPressRelease()
                    }
                }
            }
            // Keeps the launcher's own tap and long press gestures off widgets; the widget view has already seen the down.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                }
            }
            .padding(WidgetPadding)
    ) {
        if (info != null) {
            AppWidgetHost(
                widgetInfo = info,
                widgetId = widget.appWidgetId,
                modifier = Modifier.fillMaxSize(),
                borderless = true,
                useThemeColors = true,
                onLightBackground = LocalPreferDarkContentOverWallpaper.current,
                roundedCorners = true,
            )
        } else {
            WidgetLoadingFailed(cornerRadius)
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = {},
            // Not modal, so the resize handles stay usable while the menu is open.
            properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.widget_action_remove)) },
                leadingIcon = { Icon(painterResource(R.drawable.delete_24px), null) },
                onClick = onRemove,
            )
            if (info != null && info.isReconfigurable()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_config_appwidget_configure)) },
                    leadingIcon = { Icon(painterResource(R.drawable.settings_24px), null) },
                    onClick = onConfigure,
                )
            }
        }
    }
}

@Composable
private fun WidgetLoadingFailed(cornerRadius: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = MaterialTheme.transparency.surface),
                RoundedCornerShape(cornerRadius),
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(R.drawable.warning_24px),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(R.string.app_widget_loading_failed),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ResizeFrame(
    rect: GridRect,
    spans: WidgetSpans,
    cellSize: Dp,
    cellPx: Float,
    cornerRadius: Dp,
    onResizeStart: (ResizeEdge) -> Unit,
    onResize: (Offset) -> Unit,
    onResizeEnd: () -> Unit,
) {
    val horizontal = spans.minWidth < spans.maxWidth
    val vertical = spans.minHeight < spans.maxHeight
    if (!horizontal && !vertical) return

    val currentOnResizeStart by rememberUpdatedState(onResizeStart)
    val currentOnResize by rememberUpdatedState(onResize)
    val currentOnResizeEnd by rememberUpdatedState(onResizeEnd)

    val handleOffset = with(LocalDensity.current) { (HandleSize / 2).roundToPx() }
    // The frame reaches half a handle past the widget so the handles sit on its border and stay touchable.
    Box(
        modifier = Modifier
            .zIndex(3f)
            .offset { gridOffset(rect, cellPx) - IntOffset(handleOffset, handleOffset) }
            // Wider than the grid for full-width widgets; unbounded so it isn't squeezed back into it.
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(cellSize * rect.width + HandleSize, cellSize * rect.height + HandleSize)
    ) {
        // Drawn around the cell, outside the widget, so even square widgets stay inside it.
        Box(
            modifier = Modifier
                .padding(HandleSize / 2)
                .fillMaxSize()
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(cornerRadius))
        )
        val edges = buildList {
            if (horizontal) {
                add(ResizeEdge.Left to Alignment.CenterStart)
                add(ResizeEdge.Right to Alignment.CenterEnd)
            }
            if (vertical) {
                add(ResizeEdge.Top to Alignment.TopCenter)
                add(ResizeEdge.Bottom to Alignment.BottomCenter)
            }
        }
        for ((edge, alignment) in edges) {
            Box(
                modifier = Modifier
                    .align(alignment)
                    .size(HandleSize)
                    .pointerInput(edge) {
                        detectDragGestures(
                            onDragStart = { currentOnResizeStart(edge) },
                            onDragEnd = { currentOnResizeEnd() },
                            onDragCancel = { currentOnResizeEnd() },
                            onDrag = { change, amount ->
                                change.consume()
                                currentOnResize(amount)
                            },
                        )
                    }
                    .padding(6.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .padding(2.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

private enum class PressOutcome { Released, Moved, Cancelled }

private suspend fun AwaitPointerEventScope.awaitPressOutcome(
    down: PointerInputChange,
    consume: Boolean,
): PressOutcome {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: return PressOutcome.Cancelled
        if (consume) event.changes.forEach { it.consume() }
        if (!change.pressed) return PressOutcome.Released
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
            return PressOutcome.Moved
        }
    }
}

private fun AppWidgetProviderInfo.isReconfigurable(): Boolean {
    return configure != null && isAtLeastApiLevel(28) &&
            widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
}

private fun gridOffset(rect: GridRect, cellPx: Float): IntOffset {
    return IntOffset((rect.x * cellPx).roundToInt(), (rect.y * cellPx).roundToInt())
}

private fun snapToGrid(widget: Widget, offset: Offset, cellPx: Float, columns: Int, maxRows: Int?): GridRect {
    val y = (widget.y + (offset.y / cellPx).roundToInt()).coerceAtLeast(0)
    return widget.rect.copy(
        x = (widget.x + (offset.x / cellPx).roundToInt()).coerceIn(0, columns - widget.width),
        y = if (maxRows == null) y else y.coerceAtMost((maxRows - widget.height).coerceAtLeast(0)),
    )
}

// Never wider than the grid, even if the provider's minimum doesn't fit.
private fun clampSpan(value: Int, min: Int, max: Int): Int {
    return value.coerceAtLeast(min).coerceAtMost(max).coerceAtLeast(1)
}

private fun ResizeState.previewRect(cellPx: Float, columns: Int, maxRows: Int?): GridRect {
    fun cells(px: Float) = (px / cellPx).roundToInt()
    return when (edge) {
        ResizeEdge.Right -> start.copy(
            width = clampSpan(
                cells(start.width * cellPx + delta.x),
                spans.minWidth,
                minOf(spans.maxWidth, columns - start.x),
            )
        )

        ResizeEdge.Left -> {
            val right = start.x + start.width
            val width = clampSpan(
                cells(start.width * cellPx - delta.x),
                spans.minWidth,
                minOf(spans.maxWidth, right),
            )
            start.copy(x = right - width, width = width)
        }

        ResizeEdge.Bottom -> start.copy(
            height = clampSpan(
                cells(start.height * cellPx + delta.y),
                spans.minHeight,
                // A widget already reaching past the last row keeps its height but can't grow.
                if (maxRows == null) spans.maxHeight else minOf(spans.maxHeight, maxOf(maxRows - start.y, start.height)),
            )
        )

        ResizeEdge.Top -> {
            val bottom = start.y + start.height
            val height = clampSpan(
                cells(start.height * cellPx - delta.y),
                spans.minHeight,
                minOf(spans.maxHeight, bottom),
            )
            start.copy(y = bottom - height, height = height)
        }
    }
}
