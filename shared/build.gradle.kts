import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.sqldelight)
}

val generatedVersionDir = layout.buildDirectory.dir("generated/moddyVersion")
val generatedSkinsIndexDir = layout.buildDirectory.dir("generated/moddySkinsIndex")
val generatedSecretsDir = layout.buildDirectory.dir("generated/moddySecrets")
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

kotlin {
    jvm()

    androidLibrary {
        namespace = "com.moddy.moddylauncher.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }

        androidResources {
            enable = true
        }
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

            implementation(libs.sqldelight.runtime)

            implementation(libs.navigation.compose)

            implementation(libs.touchlab.kermit)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }

        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)

            implementation(libs.sqldelight.driver)
            implementation(libs.sqlite.jdbc)

            implementation(libs.slf4j.simple)
        }

        androidMain.dependencies {
            implementation(libs.ktor.client.cio)
            implementation(libs.sqldelight.android.driver)
            implementation(libs.kotlinx.coroutinesAndroid)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)
        }
    }
}

sqldelight {
    databases {
        create("AppDatabase") {
            packageName.set("com.moddy.moddylauncher.cache")
        }
    }
}