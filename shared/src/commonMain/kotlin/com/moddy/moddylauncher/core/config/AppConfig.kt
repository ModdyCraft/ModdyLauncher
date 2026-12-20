package com.moddy.moddylauncher.core.config

object AppConfig {
    const val APP_NAME = "ModdyLauncher"
    const val APP_VERSION = "1.0.1-beta"
    const val DEFAULT_JVM_ARGS =
        "-Xms2G -Xmx4G -XX:+AlwaysPreTouch -XX:+UseStringDeduplication -XX:+UseZGC"
    const val MAX_USERNAME_LENGTH = 16
}
