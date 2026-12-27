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
        runCatching { driver.execute(null, "PRAGMA journal_mode=WAL;", 0) }
        runCatching { driver.execute(null, "PRAGMA busy_timeout=5000;", 0) }
        runCatching { driver.execute(null, "PRAGMA foreign_keys=ON;", 0) }
        migrateIfNeeded(driver)
        return driver
    }

    private fun migrateIfNeeded(driver: SqlDriver) {
        val existingColumns = driver.executeQuery(
            identifier = null,
            sql = "PRAGMA table_info(Instance);",
            mapper = { cursor ->
                val cols = mutableSetOf<String>()
                while (cursor.next().value) {
                    cursor.getString(1)?.lowercase()?.let(cols::add)
                }
                QueryResult.Value(cols)
            },
            parameters = 0,
        ).value

        if ("iconkey" !in existingColumns) {
            runCatching {
                driver.execute(
                    identifier = null,
                    sql = "ALTER TABLE Instance ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'default';",
                    parameters = 0,
                )
            }
        }

        if ("loaderversion" !in existingColumns) {
            runCatching {
                driver.execute(
                    identifier = null,
                    sql = "ALTER TABLE Instance ADD COLUMN loaderVersion TEXT NOT NULL DEFAULT '';",
                    parameters = 0,
                )
            }
        }

        if ("sandboxenabled" !in existingColumns) {
            runCatching {
                driver.execute(
                    identifier = null,
                    sql = "ALTER TABLE Instance ADD COLUMN sandboxEnabled INTEGER NOT NULL DEFAULT 0;",
                    parameters = 0,
                )
            }
        }
    }
}
