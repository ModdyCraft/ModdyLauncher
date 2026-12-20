package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.json.Json
import java.io.File

class SettingsRepositoryImpl(
    private val json: Json,
    private val file: File = LauncherPaths.settingsFile,
) : SettingsRepository {

    private val _settings = MutableStateFlow(loadFromDisk())
    override val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    override fun getSettings(): LauncherSettings = _settings.value

    override fun updateSettings(transform: (LauncherSettings) -> LauncherSettings): LauncherSettings {
        val updated = _settings.updateAndGet(transform)
        saveToDisk(updated)
        return updated
    }

    private fun loadFromDisk(): LauncherSettings {
        if (!file.exists()) return LauncherSettings()
        return runCatching {
            json.decodeFromString<LauncherSettings>(file.readText())
        }.getOrDefault(LauncherSettings())
    }

    private fun saveToDisk(value: LauncherSettings) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(value))
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }
}
