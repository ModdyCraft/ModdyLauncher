package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.repository.InstanceRepository

class GetInstancesUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(): List<InstanceData> = instanceRepository.getAll()
}

class GetInstanceByIdUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(id: Int): InstanceData? = instanceRepository.getById(id)
}

class SaveInstanceUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(instance: InstanceData): InstanceData {
        return if (instance.id == 0) {
            instanceRepository.insert(instance)
            instanceRepository.getAll().maxByOrNull { it.id } ?: instance
        } else {
            instanceRepository.update(instance)
            instance
        }
    }
}

class DeleteInstanceUseCase(
    private val instanceRepository: InstanceRepository,
) {
    operator fun invoke(id: Int) = instanceRepository.delete(id)
}
