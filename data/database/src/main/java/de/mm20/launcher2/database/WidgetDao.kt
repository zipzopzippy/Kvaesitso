package de.mm20.launcher2.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import de.mm20.launcher2.database.entities.WidgetEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface WidgetDao {
    @Query("SELECT * FROM Widget WHERE parentId = :parentId ORDER BY y ASC, x ASC")
    fun queryByParent(parentId: UUID): Flow<List<WidgetEntity>>

    @Query("SELECT appWidgetId FROM Widget")
    suspend fun getAppWidgetIds(): List<Int>

    @Insert
    suspend fun insert(widgets: List<WidgetEntity>)

    @Query("DELETE FROM Widget WHERE parentId = :parentId")
    suspend fun deleteByParent(parentId: UUID)
}
