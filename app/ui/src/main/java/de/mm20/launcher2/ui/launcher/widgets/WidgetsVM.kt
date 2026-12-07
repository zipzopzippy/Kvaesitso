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

    internal fun addWidget(appWidgetId: Int, spans: WidgetSpans, preferred: GridRect?) {
        val widgets = _widgets.value ?: return
        val columns = columns.value ?: return
        val preferredRect = preferred
            ?.copy(width = spans.width.coerceAtMost(columns), height = spans.height)
            ?.let { it.copy(x = it.x.coerceAtMost(columns - it.width)) }
            ?.takeIf { rect -> widgets.none { it.rect.overlaps(rect) } }
        val rect = preferredRect ?: findFreeSpot(widgets, columns, spans.width, spans.height)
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
    }

    internal fun moveWidget(widget: Widget, rect: GridRect) {
        val widgets = _widgets.value ?: return
        commit(placeWidget(widgets, widget.withRect(rect)))
    }

    fun removeWidget(widget: Widget) {
        val widgets = _widgets.value ?: return
        commit(widgets.filter { it.id != widget.id })
    }

    fun restoreWidget(widget: Widget) {
        val widgets = _widgets.value ?: return
        commit(placeWidget(widgets, widget))
    }

    companion object {
        fun Factory(parentId: UUID) = viewModelFactory {
            initializer {
                WidgetsVM(parentId)
            }
        }
    }
}
