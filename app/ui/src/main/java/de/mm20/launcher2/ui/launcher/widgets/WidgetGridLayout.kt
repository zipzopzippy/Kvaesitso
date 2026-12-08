package de.mm20.launcher2.ui.launcher.widgets

import android.appwidget.AppWidgetProviderInfo
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.widgets.Widget
import kotlin.math.ceil

internal data class GridRect(val x: Int, val y: Int, val width: Int, val height: Int) {
    val bottom: Int get() = y + height

    fun overlaps(other: GridRect): Boolean {
        return x < other.x + other.width && other.x < x + width &&
                y < other.y + other.height && other.y < y + height
    }
}

internal val Widget.rect: GridRect
    get() = GridRect(x, y, width, height)

internal fun Widget.withRect(rect: GridRect): Widget {
    return copy(x = rect.x, y = rect.y, width = rect.width, height = rect.height)
}

// Tries [preferred] first, then scans rows top to bottom. Without a row limit there is always room below the last widget.
internal fun findFreeSpot(
    widgets: List<Widget>,
    columns: Int,
    width: Int,
    height: Int,
    maxRows: Int?,
    preferred: GridRect? = null,
): GridRect? {
    val w = width.coerceAtMost(columns)
    fun isFree(rect: GridRect) = widgets.none { it.rect.overlaps(rect) }
    preferred
        ?.let { GridRect(it.x.coerceAtMost(columns - w), it.y, w, height) }
        ?.takeIf { (maxRows == null || it.bottom <= maxRows) && isFree(it) }
        ?.let { return it }
    var y = 0
    while (maxRows == null || y + height <= maxRows) {
        for (x in 0..columns - w) {
            val rect = GridRect(x, y, w, height)
            if (isFree(rect)) return rect
        }
        y++
    }
    return null
}

// Puts [placed] where it is and pushes every widget it would cover further down, top to bottom.
internal fun placeWidget(widgets: List<Widget>, placed: Widget): List<Widget> {
    val result = mutableListOf(placed)
    val others = widgets
        .filter { it.id != placed.id }
        .sortedWith(compareBy({ it.y }, { it.x }))
    for (widget in others) {
        var moved = widget
        while (result.any { it.rect.overlaps(moved.rect) }) {
            moved = moved.copy(y = moved.y + 1)
        }
        result += moved
    }
    return result
}

// Squeezes widgets into a narrower grid after the column count was lowered.
internal fun fitToColumns(widgets: List<Widget>, columns: Int): List<Widget> {
    if (widgets.all { it.x + it.width <= columns }) return widgets
    val result = mutableListOf<Widget>()
    for (widget in widgets.sortedWith(compareBy({ it.y }, { it.x }))) {
        val width = widget.width.coerceAtMost(columns)
        var fitted = widget.copy(width = width, x = widget.x.coerceAtMost(columns - width))
        while (result.any { it.rect.overlaps(fitted.rect) }) {
            fitted = fitted.copy(y = fitted.y + 1)
        }
        result += fitted
    }
    return result
}

internal data class WidgetSpans(
    val width: Int,
    val height: Int,
    val minWidth: Int,
    val minHeight: Int,
    val maxWidth: Int,
    val maxHeight: Int,
)

private const val MaxRowSpan = 20

// Same rules as the stock launcher: target cells on Android 12+, otherwise the minimum size rounded up to whole cells.
// Sizes in AppWidgetProviderInfo are in pixels, so cellSize is too.
internal fun AppWidgetProviderInfo.spans(cellSize: Float, columns: Int): WidgetSpans {
    fun cells(px: Int, limit: Int) = ceil(px / cellSize).toInt().coerceIn(1, limit)

    val minSizeWidth = cells(minWidth, columns)
    val minSizeHeight = cells(minHeight, MaxRowSpan)

    val horizontal = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
    val vertical = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0

    val minResizeSpanWidth = if (minResizeWidth in 1..minWidth) cells(minResizeWidth, columns) else minSizeWidth
    val minResizeSpanHeight = if (minResizeHeight in 1..minHeight) cells(minResizeHeight, MaxRowSpan) else minSizeHeight

    val maxResizeSpanWidth = if (isAtLeastApiLevel(31) && maxResizeWidth > 0) cells(maxResizeWidth, columns) else columns
    val maxResizeSpanHeight = if (isAtLeastApiLevel(31) && maxResizeHeight > 0) cells(maxResizeHeight, MaxRowSpan) else MaxRowSpan

    val width = if (isAtLeastApiLevel(31) && targetCellWidth > 0) targetCellWidth.coerceIn(1, columns) else minSizeWidth
    val height = if (isAtLeastApiLevel(31) && targetCellHeight > 0) targetCellHeight.coerceIn(1, MaxRowSpan) else minSizeHeight

    return WidgetSpans(
        width = width,
        height = height,
        minWidth = if (horizontal) minResizeSpanWidth.coerceAtMost(width) else width,
        minHeight = if (vertical) minResizeSpanHeight.coerceAtMost(height) else height,
        maxWidth = if (horizontal) maxResizeSpanWidth.coerceAtLeast(width) else width,
        maxHeight = if (vertical) maxResizeSpanHeight.coerceAtLeast(height) else height,
    )
}
