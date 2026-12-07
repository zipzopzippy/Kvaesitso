package de.mm20.launcher2.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import de.mm20.launcher2.database.entities.WidgetEntity
import java.util.UUID

// x, y, width and height are in grid cells.
data class Widget(
    val id: UUID,
    val appWidgetId: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
) {
    fun getLabel(context: Context): String {
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return ""
        return info.loadLabel(context.packageManager)
    }

    internal fun toDatabaseEntity(parentId: UUID): WidgetEntity {
        return WidgetEntity(
            id = id,
            parentId = parentId,
            appWidgetId = appWidgetId,
            x = x,
            y = y,
            width = width,
            height = height,
        )
    }

    companion object {
        internal fun fromDatabaseEntity(entity: WidgetEntity): Widget {
            return Widget(
                id = entity.id,
                appWidgetId = entity.appWidgetId,
                x = entity.x,
                y = entity.y,
                width = entity.width,
                height = entity.height,
            )
        }
    }
}
