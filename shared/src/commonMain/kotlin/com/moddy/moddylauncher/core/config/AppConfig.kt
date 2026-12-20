package com.moddy.moddylauncher.core.config

object AppConfig {
    const val APP_NAME = "ModdyLauncher"
    const val APP_VERSION = "1.0.2-beta"
    const val GITHUB_OWNER = "ModdyCraft"
    const val GITHUB_REPO = "ModdyLauncher"
    const val MAX_USERNAME_LENGTH = 16

    fun buildDefaultJvmArgs(ramGb: Int): String {
        val maxGb = ramGb.coerceIn(1, 32)
        val minGb = (maxGb / 2).coerceAtLeast(1)
        return "-Xms${minGb}G -Xmx${maxGb}G -XX:+AlwaysPreTouch -XX:+UseStringDeduplication"
    }

    val DEFAULT_JVM_ARGS: String = buildDefaultJvmArgs(4)
}
