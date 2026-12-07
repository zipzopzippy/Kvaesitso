package de.mm20.launcher2.database.entities

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import java.util.UUID

@Entity(tableName = "Widget")
data class WidgetEntity(
    @PrimaryKey val id: UUID,
    val parentId: UUID,
    val appWidgetId: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)
