package com.moddy.moddylauncher.data.local.database

import com.moddy.moddylauncher.cache.AppDatabase
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.repository.InstanceRepository

class InstanceRepositoryImpl(
    database: AppDatabase,
) : InstanceRepository {

    private val lock = Any()
    private val queries = database.instanceQueries

    override fun getAll(): List<InstanceData> = synchronized(lock) {
        queries.getInstances().executeAsList().map { it.toDomain() }
    }

    override fun getById(id: Int): InstanceData? = synchronized(lock) {
        queries.getInstanceByID(id.toLong()).executeAsOneOrNull()?.toDomain()
    }

    override fun insert(instance: InstanceData) {
        synchronized(lock) {
            val entity = instance.toEntity()
            queries.insertInstance(
                instanceName = entity.instanceName,
                versionFilter = entity.versionFilter,
                version = entity.version,
                directory = entity.directory,
                JVMARGS = entity.JVMARGS,
                width = entity.width,
                height = entity.height,
                fullWindow = entity.fullWindow,
                javaExecutable = entity.javaExecutable,
                clienteFIlter = entity.clienteFIlter,
                iconKey = entity.iconKey,
                loaderVersion = entity.loaderVersion,
                sandboxEnabled = entity.sandboxEnabled,
            )
        }
    }

    override fun update(instance: InstanceData) {
        synchronized(lock) {
            val entity = instance.toEntity()
            queries.updateInstance(
                instanceName = entity.instanceName,
                versionFilter = entity.versionFilter,
                version = entity.version,
                directory = entity.directory,
                JVMARGS = entity.JVMARGS,
                width = entity.width,
                height = entity.height,
                fullWindow = entity.fullWindow,
                javaExecutable = entity.javaExecutable,
                clienteFIlter = entity.clienteFIlter,
                iconKey = entity.iconKey,
                loaderVersion = entity.loaderVersion,
                sandboxEnabled = entity.sandboxEnabled,
                id = entity.id,
            )
        }
    }

    override fun delete(id: Int) {
        synchronized(lock) {
            queries.deleteInstance(id.toLong())
        }
    }
}
