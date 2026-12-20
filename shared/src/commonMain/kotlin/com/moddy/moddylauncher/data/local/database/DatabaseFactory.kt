package com.moddy.moddylauncher.data.local.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.core.config.LauncherPaths

interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

class DatabaseFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver {
        LauncherPaths.initBaseStructure()
        val driver = JdbcSqliteDriver(
            url = "jdbc:sqlite:${LauncherPaths.launcher.resolve("db.db").absolutePath}",
            schema = AppDatabase.Schema,
        )
        migrateIfNeeded(driver)
        return driver
    }

    private fun migrateIfNeeded(driver: SqlDriver) {
        val hasIconKey = driver.executeQuery(
            identifier = null,
            sql = "PRAGMA table_info(Instance);",
            mapper = { cursor ->
                var found = false
                while (cursor.next().value) {
                    val colName = cursor.getString(1)
                    if (colName.equals("iconKey", ignoreCase = true)) {
                        found = true
                        break
                    }
                }
                QueryResult.Value(found)
            },
            parameters = 0,
        ).value

        if (!hasIconKey) {
            runCatching {
                driver.execute(
                    identifier = null,
                    sql = "ALTER TABLE Instance ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'default';",
                    parameters = 0,
                )
            }
        }
    }
}
