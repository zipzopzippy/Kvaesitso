package de.mm20.launcher2.database.migrations

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

// Widgets moved from a list of cards to a cell grid; existing widgets are dropped, not converted.
class Migration_34_35 : Migration(34, 35) {

    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `Widget`")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `Widget` (`id` BLOB NOT NULL, `parentId` BLOB NOT NULL, `appWidgetId` INTEGER NOT NULL, `x` INTEGER NOT NULL, `y` INTEGER NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}
