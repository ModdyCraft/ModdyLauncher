package com.moddy.moddylauncher.core.platform

import android.annotation.SuppressLint
import android.content.Context

/**
 * Holds the application [Context] initialized in [ModdyApplication.onCreate] (both main and `:game` processes).
 */
@SuppressLint("StaticFieldLeak")
object AndroidContextHolder {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context =
        appContext ?: error("AndroidContextHolder.init(context) must be called in Application.onCreate()")

    fun getOrNull(): Context? = appContext
}
