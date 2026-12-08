package de.mm20.launcher2.ui.launcher.widgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.mm20.launcher2.preferences.ui.UiSettings
import de.mm20.launcher2.widgets.Widget
import de.mm20.launcher2.widgets.WidgetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.UUID

class WidgetsVM(
    private val parentId: UUID,
) : ViewModel(), KoinComponent {
    private val widgetRepository: WidgetRepository by inject()
    private val uiSettings: UiSettings by inject()

    val addButton = uiSettings.widgetEditButton
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val columns: StateFlow<Int?> = uiSettings.gridSettings
        .map { it.columnCount }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Edits show up here right away; the database write catches up in the background.
    private val _widgets = MutableStateFlow<List<Widget>?>(null)
    val widgets: StateFlow<List<Widget>?> = _widgets

    init {
        viewModelScope.launch {
            combine(widgetRepository.get(parentId), uiSettings.gridSettings) { widgets, grid ->
                fitToColumns(widgets, grid.columnCount)
            }.collect {
                _widgets.value = it
            }
        }
    }

    private fun commit(widgets: List<Widget>) {
        _widgets.value = widgets
        widgetRepository.set(parentId, widgets)
    }

    // Returns false when the widget doesn't fit, not even at its minimum size.
    internal fun addWidget(appWidgetId: Int, spans: WidgetSpans, preferred: GridRect?, maxRows: Int?): Boolean {
        val widgets = _widgets.value ?: return false
        val columns = columns.value ?: return false
        val rect = findFreeSpot(widgets, columns, spans.width to spans.height, spans.minWidth to spans.minHeight, preferred, maxRows)
            ?: return false
        commit(
            widgets + Widget(
                id = UUID.randomUUID(),
                appWidgetId = appWidgetId,
                x = rect.x,
                y = rect.y,
                width = rect.width,
                height = rect.height,
            )
        )
        return true
    }

    // Returns false and leaves the layout as it is if pushing the other widgets aside would move one past the last row.
    internal fun moveWidget(widget: Widget, rect: GridRect, maxRows: Int?): Boolean {
        val widgets = _widgets.value ?: return false
        val placed = placeWidget(widgets, widget.withRect(rect))
        if (maxRows != null) {
            val limit = maxOf(maxRows, widgets.maxOf { it.rect.bottom })
            if (placed.any { it.rect.bottom > limit }) return false
        }
        commit(placed)
        return true
    }

    fun removeWidget(widget: Widget) {
        val widgets = _widgets.value ?: return
        commit(widgets.filter { it.id != widget.id })
    }

    // Puts the widget back where it was if that spot is still free, else like a new widget; never moves others.
    // Returns false when it doesn't fit, not even at its minimum size.
    internal fun restoreWidget(widget: Widget, minWidth: Int, minHeight: Int, maxRows: Int?): Boolean {
        val widgets = _widgets.value ?: return false
        val columns = columns.value ?: return false
        val rect = findFreeSpot(widgets, columns, widget.width to widget.height, minWidth to minHeight, widget.rect, maxRows)
            ?: return false
        commit(widgets + widget.withRect(rect))
        return true
    }

    private fun findFreeSpot(
        widgets: List<Widget>,
        columns: Int,
        size: Pair<Int, Int>,
        minSize: Pair<Int, Int>,
        preferred: GridRect?,
        maxRows: Int?,
    ): GridRect? {
        return listOf(size, minSize).firstNotNullOfOrNull { (width, height) ->
            findFreeSpot(widgets, columns, width, height, maxRows, preferred)
        }
    }

    companion object {
        fun Factory(parentId: UUID) = viewModelFactory {
            initializer {
                WidgetsVM(parentId)
            }
        }
    }
}
