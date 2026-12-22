plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.serialization)
    alias(libs.plugins.sqldelight)
}

val generatedVersionDir = layout.buildDirectory.dir("generated/moddyVersion")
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

kotlin {
    jvm()

    sourceSets {
        val commonMain by getting {
            resources.srcDir(generateVersionResource.map { generatedVersionDir.get() })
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