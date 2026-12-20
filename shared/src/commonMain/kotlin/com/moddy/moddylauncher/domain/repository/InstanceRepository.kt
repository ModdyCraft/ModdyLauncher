package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.model.InstanceData

interface InstanceRepository {
    fun getAll(): List<InstanceData>
    fun getById(id: Int): InstanceData?
    fun insert(instance: InstanceData)
    fun update(instance: InstanceData)
    fun delete(id: Int)
}
