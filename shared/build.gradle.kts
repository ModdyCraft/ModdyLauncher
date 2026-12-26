plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.sqldelight)
}

val generatedVersionDir = layout.buildDirectory.dir("generated/moddyVersion")
val generatedSkinsIndexDir = layout.buildDirectory.dir("generated/moddySkinsIndex")
val appVersionProvider = providers.gradleProperty("appVersion")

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

    sourceSets {
        val commonMain by getting {
            resources.srcDir(generateVersionResource.map { generatedVersionDir.get() })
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
            implementation(libs.sqlite.jdbc)

            implementation(libs.navigation.compose)

            implementation(libs.touchlab.kermit)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }

        jvmMain.dependencies {
            implementation(libs.ktor.client.cio)

            implementation(libs.sqldelight.driver)

            implementation(libs.slf4j.simple)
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