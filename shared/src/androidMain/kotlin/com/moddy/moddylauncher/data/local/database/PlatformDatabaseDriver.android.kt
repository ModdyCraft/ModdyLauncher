package com.moddy.moddylauncher.data.local.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.platform.AndroidPlatformHost

actual fun createPlatformSqlDriver(): SqlDriver {
    LauncherPaths.initBaseStructure()
    return AndroidSqliteDriver(
        schema = AppDatabase.Schema,
        context = AndroidPlatformHost.requireContext(),
        name = "moddylauncher.db",
    )
}
