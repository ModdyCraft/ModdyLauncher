package com.moddy.moddylauncher.android.runtime

/**
 * IPC contract between the main launcher process and `GameActivity` (`android:process=":game"`).
 */
object AndroidLaunchContract {
    const val GAME_ACTIVITY_CLASS = "com.moddy.moddylauncher.android.game.GameActivity"

    const val EXTRA_INSTANCE_ID = "moddy.extra.INSTANCE_ID"
    const val EXTRA_INSTANCE_NAME = "moddy.extra.INSTANCE_NAME"
    const val EXTRA_VERSION_ID = "moddy.extra.VERSION_ID"
    const val EXTRA_MAIN_CLASS = "moddy.extra.MAIN_CLASS"
    const val EXTRA_LIBJVM_PATH = "moddy.extra.LIBJVM_PATH"
    const val EXTRA_JRE_ROOT = "moddy.extra.JRE_ROOT"
    const val EXTRA_PROFILE_DIR = "moddy.extra.PROFILE_DIR"
    const val EXTRA_CLASSPATH = "moddy.extra.CLASSPATH"
    const val EXTRA_JVM_ARGS = "moddy.extra.JVM_ARGS"
    const val EXTRA_GAME_ARGS = "moddy.extra.GAME_ARGS"
    const val EXTRA_RENDERER_BACKEND = "moddy.extra.RENDERER_BACKEND"
    const val EXTRA_LOG_SOCKET_NAME = "moddy.extra.LOG_SOCKET_NAME"

    const val ACTION_STOP_GAME = "com.moddy.moddylauncher.ACTION_STOP_GAME"
    const val EXIT_CODE_PREFIX = "__MODDY_EXIT_CODE__:"
}
