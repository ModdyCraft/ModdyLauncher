package com.moddy.moddylauncher.data.local.database

import com.moddy.moddylauncher.cache.Instance
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon

internal fun Instance.toDomain(): InstanceData = InstanceData(
    id = id.toInt(),
    instanceName = instanceName,
    versionFilter = versionFilter,
    clientFilter = clienteFIlter,
    version = version,
    loaderVersion = loaderVersion,
    directory = directory,
    javaExec = javaExecutable,
    jvmArgs = JVMARGS,
    width = width,
    height = height,
    fullWindow = fullWindow != 0L,
    iconKey = iconKey.ifBlank { InstanceIcon.DEFAULT.key },
    sandboxEnabled = sandboxEnabled != 0L,
)

internal fun InstanceData.toEntity(): Instance = Instance(
    id = id.toLong(),
    instanceName = instanceName,
    versionFilter = versionFilter,
    clienteFIlter = clientFilter,
    version = version,
    directory = directory,
    JVMARGS = jvmArgs,
    javaExecutable = javaExec,
    width = width,
    height = height,
    fullWindow = if (fullWindow) 1L else 0L,
    iconKey = iconKey.ifBlank { InstanceIcon.DEFAULT.key },
    loaderVersion = loaderVersion,
    sandboxEnabled = if (sandboxEnabled) 1L else 0L,
)
