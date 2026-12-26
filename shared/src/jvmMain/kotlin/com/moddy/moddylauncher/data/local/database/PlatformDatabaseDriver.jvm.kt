package com.moddy.moddylauncher.data.local.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.core.config.LauncherPaths

actual fun createPlatformSqlDriver(): SqlDriver {
    LauncherPaths.initBaseStructure()
    return JdbcSqliteDriver(
        url = "jdbc:sqlite:${LauncherPaths.launcher.resolve("db.db").absolutePath}",
        schema = AppDatabase.Schema,
    )
}
