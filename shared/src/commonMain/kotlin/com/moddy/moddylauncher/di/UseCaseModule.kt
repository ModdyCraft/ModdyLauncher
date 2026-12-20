package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteUserUseCase
import com.moddy.moddylauncher.domain.usecase.DownloadManifestUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
import com.moddy.moddylauncher.domain.usecase.LaunchMinecraftUseCase
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

val UseCaseModule = module {
    // User
    factoryOf(::GetUserUseCase)
    factoryOf(::CreateUserUseCase)
    factoryOf(::DeleteUserUseCase)

    // Instances
    factoryOf(::GetInstancesUseCase)
    factoryOf(::GetInstanceByIdUseCase)
    factoryOf(::SaveInstanceUseCase)
    factoryOf(::DeleteInstanceUseCase)

    // Minecraft
    factoryOf(::DownloadManifestUseCase)
    factoryOf(::GetMinecraftVersionsUseCase)
    factoryOf(::GetJreListUseCase)
    factoryOf(::LaunchMinecraftUseCase)
}
