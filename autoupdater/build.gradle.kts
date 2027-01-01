plugins {
    alias(libs.plugins.kotlinJvm)
}

kotlin {
    jvmToolchain(21)
}

val fatJar by tasks.registering(Jar::class) {
    group = "build"
    description = "Builds a standalone runnable autoupdater.jar with embedded Kotlin stdlib."
    archiveFileName.set("autoupdater.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "com.moddy.moddylauncher.updater.AutoUpdaterMainKt"
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    })
}
