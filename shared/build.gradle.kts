import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.serialization)
}

val generatedVersionDir = layout.buildDirectory.dir("generated/moddyVersion")
val generatedSkinsIndexDir = layout.buildDirectory.dir("generated/moddySkinsIndex")
val generatedSecretsDir = layout.buildDirectory.dir("generated/moddySecrets")
val generatedAutoUpdaterDir = layout.buildDirectory.dir("generated/moddyAutoUpdater")
val appVersionProvider = providers.gradleProperty("appVersion")

val curseForgeApiKeyProvider: Provider<String> = providers
    .environmentVariable("CURSEFORGE_API_KEY")
    .orElse(providers.gradleProperty("CURSEFORGE_API_KEY"))
    .orElse(
        providers.provider {
            val localPropsFile = rootProject.file("local.properties")
            if (localPropsFile.exists() && localPropsFile.isFile) {
                val props = Properties()
                localPropsFile.inputStream().use { props.load(it) }
                props.getProperty("CURSEFORGE_API_KEY")?.trim().orEmpty()
            } else {
                ""
            }
        }
    )

val generateVersionResource by tasks.registering {
    val version = appVersionProvider
    val outDir = generatedVersionDir
    inputs.property("appVersion", version)
    outputs.dir(outDir)
    doLast {
        val dir = outDir.get().asFile
        dir.mkdirs()
        dir.resolve("moddy-version.txt").writeText(version.get().trim())
    }
}

val generateBuildSecrets by tasks.registering {
    val apiKey = curseForgeApiKeyProvider
    val outDir = generatedSecretsDir
    inputs.property("hasCurseForgeApiKey", apiKey.map { it.isNotBlank() })
    inputs.property("curseForgeApiKeyHash", apiKey.map { it.hashCode() })
    outputs.dir(outDir)
    doLast {
        val dir = outDir.get().asFile
        dir.mkdirs()
        dir.resolve("moddy-curseforge-key.txt").writeText(apiKey.get().trim(), Charsets.UTF_8)
    }
}

val generateSkinsIndex by tasks.registering {
    val skinsSourceDir = layout.projectDirectory.dir("src/commonMain/resources/skins")
    val outDir = generatedSkinsIndexDir
    inputs.dir(skinsSourceDir).optional()
    outputs.dir(outDir)
    doLast {
        val dir = outDir.get().asFile.resolve("skins")
        dir.mkdirs()
        val pngNames = skinsSourceDir.asFile
            .takeIf { it.exists() && it.isDirectory }
            ?.listFiles()
            ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            ?.map { it.name }
            ?.sorted()
            .orEmpty()
        dir.resolve("skins_index.txt").writeText(pngNames.joinToString("\n"))
    }
}

val embedAutoUpdater by tasks.registering {
    val updaterJarTask = project(":autoupdater").tasks.named("fatJar")
    dependsOn(updaterJarTask)
    val jarFile = project(":autoupdater").layout.buildDirectory.file("libs/autoupdater.jar")
    val outDir = generatedAutoUpdaterDir
    inputs.file(jarFile)
    outputs.dir(outDir)
    doLast {
        val src = jarFile.get().asFile
        val targetDir = outDir.get().asFile.resolve("autoupdater")
        targetDir.mkdirs()
        val dst = targetDir.resolve("autoupdater.jar")
        src.copyTo(dst, overwrite = true)

        val digest = MessageDigest.getInstance("SHA-256")
        dst.inputStream().buffered().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        targetDir.resolve("autoupdater.sha256").writeText(sha256, Charsets.UTF_8)
    }
}

kotlin {
    jvm()

    androidLibrary {
        namespace = "com.moddy.moddylauncher.shared"
        compileSdk = 35
        minSdk = 26
        androidResources.enable = true
    }

    sourceSets {
        val commonMain by getting {
            resources.srcDir(generateVersionResource.map { generatedVersionDir.get() })
            resources.srcDir(generateBuildSecrets.map { generatedSecretsDir.get() })
            resources.srcDir(generateSkinsIndex.map { generatedSkinsIndexDir.get() })
        }

        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(libs.kotlinx.serialization.json)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.client.content.negotiation)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.navigation.compose)

            implementation(libs.touchlab.kermit)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }

        val jvmMain by getting {
            resources.srcDir(embedAutoUpdater.map { generatedAutoUpdaterDir.get() })
            dependencies {
                implementation(libs.ktor.client.cio)
                implementation(libs.slf4j.simple)
            }
        }

        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.androidx.core.ktx)
        }
    }
}