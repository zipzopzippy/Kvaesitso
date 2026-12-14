package de.mm20.launcher2.widgets

import androidx.room3.withWriteTransaction
import de.mm20.launcher2.backup.Backupable
import de.mm20.launcher2.crashreporter.CrashReporter
import de.mm20.launcher2.database.AppDatabase
import de.mm20.launcher2.database.entities.WidgetEntity
import de.mm20.launcher2.ktx.jsonObjectOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.util.UUID

interface WidgetRepository : Backupable {
    fun get(parentId: UUID): Flow<List<Widget>>

    // Replaces the whole layout of one widget screen.
    fun set(parentId: UUID, widgets: List<Widget>)

    suspend fun getAppWidgetIds(): List<Int>
}

internal class WidgetRepositoryImpl(
    private val database: AppDatabase,
) : WidgetRepository {

    private val scope = CoroutineScope(Job() + Dispatchers.Default)
    private val writeLock = Mutex()

    override fun get(parentId: UUID): Flow<List<Widget>> {
        return database.widgetDao().queryByParent(parentId).map {
            it.map { Widget.fromDatabaseEntity(it) }
        }
    }

    override fun set(parentId: UUID, widgets: List<Widget>) {
        val dao = database.widgetDao()
        // Started undispatched so writes queue on the (fair) lock in call order; two quick edits
        // must not land in the database in the wrong order.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            writeLock.withLock {
                database.withWriteTransaction {
                    dao.deleteByParent(parentId)
                    dao.insert(widgets.map { it.toDatabaseEntity(parentId) })
                }
            }
        }
    }

    override suspend fun getAppWidgetIds(): List<Int> {
        return database.widgetDao().getAppWidgetIds()
    }

    override suspend fun backup(toDir: File) = withContext(Dispatchers.IO) {
        val dao = database.backupDao()
        var page = 0
        do {
            val widgets = dao.exportWidgets(limit = 100, offset = page * 100)
            val jsonArray = JSONArray()
            for (widget in widgets) {
                jsonArray.put(
                    jsonObjectOf(
                        "id" to widget.id.toString(),
                        "parentId" to widget.parentId.toString(),
                        "appWidgetId" to widget.appWidgetId,
                        "x" to widget.x,
                        "y" to widget.y,
                        "width" to widget.width,
                        "height" to widget.height,
                    )
                )
            }

            val file = File(toDir, "widgets3.${page.toString().padStart(4, '0')}")
            file.bufferedWriter().use {
                it.write(jsonArray.toString())
            }
            page++
        } while (widgets.size == 100)
    }

    // Backups from before the grid layout use "widgets2." files, which are ignored.
    override suspend fun restore(fromDir: File) = withContext(Dispatchers.IO) {
        val dao = database.backupDao()
        dao.wipeWidgets()

        val files =
            fromDir.listFiles { _, name -> name.startsWith("widgets3.") } ?: return@withContext

        for (file in files) {
            val widgets = mutableListOf<WidgetEntity>()
            try {
                val jsonArray = JSONArray(file.readText())

                for (i in 0 until jsonArray.length()) {
                    val json = jsonArray.getJSONObject(i)
                    widgets.add(
                        WidgetEntity(
                            id = UUID.fromString(json.getString("id")),
                            parentId = UUID.fromString(json.getString("parentId")),
                            appWidgetId = json.getInt("appWidgetId"),
                            x = json.getInt("x"),
                            y = json.getInt("y"),
                            width = json.getInt("width"),
                            height = json.getInt("height"),
                        )
                    )
                }

                dao.importWidgets(widgets)

            } catch (e: JSONException) {
                CrashReporter.logException(e)
            }
        }
    }
}
