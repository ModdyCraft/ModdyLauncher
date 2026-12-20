package com.moddy.moddylauncher.di

import com.moddy.moddylauncher.presentation.auth.AuthViewModel
import com.moddy.moddylauncher.presentation.console.ConsoleViewModel
import com.moddy.moddylauncher.presentation.home.HomeViewModel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailViewModel
import com.moddy.moddylauncher.presentation.instance.InstanceEditorViewModel
import com.moddy.moddylauncher.presentation.mods.ModDetailViewModel
import com.moddy.moddylauncher.presentation.mods.ModsViewModel
import com.moddy.moddylauncher.presentation.settings.SettingsViewModel
import com.moddy.moddylauncher.presentation.splash.SplashViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val ViewModelModule = module {
    viewModelOf(::SplashViewModel)
    viewModelOf(::AuthViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::InstanceEditorViewModel)
    viewModelOf(::InstanceDetailViewModel)
    viewModelOf(::ModsViewModel)
    viewModelOf(::ModDetailViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ConsoleViewModel)
}
