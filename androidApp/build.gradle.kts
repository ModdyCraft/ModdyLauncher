import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.serialization)
}

val appVersionStr = providers.gradleProperty("appVersion").get().trim()

fun computeVersionCode(semver: String): Int {
    val parts = semver.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
    val major = parts.getOrElse(0) { 1 }
    val minor = parts.getOrElse(1) { 0 }
    val patch = parts.getOrElse(2) { 0 }
    return (major * 10000) + (minor * 100) + patch
}

// Automatically enable native CMake JNI bridge compilation when Android NDK + CMake are installed,
// or when explicitly forced via `-PenableNativeBridge=true`.
val androidSdkRoot = System.getenv("ANDROID_HOME")
    ?: System.getenv("ANDROID_SDK_ROOT")
    ?: ""
val hasLocalNdkAndCmake = androidSdkRoot.isNotBlank() &&
    file("$androidSdkRoot/ndk").listFiles()?.any { it.isDirectory } == true &&
    file("$androidSdkRoot/cmake").listFiles()?.any { it.isDirectory } == true
val enableNativeBridge = providers.gradleProperty("enableNativeBridge")
    .map { it.equals("true", ignoreCase = true) }
    .getOrElse(hasLocalNdkAndCmake)

android {
    namespace = "com.moddy.moddylauncher.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.moddy.moddylauncher.android"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = computeVersionCode(appVersionStr)
        versionName = appVersionStr

        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    if (enableNativeBridge) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    }

    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-android-exp"
        }
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties",
                "META-INF/DEPENDENCIES",
            )
        }
        jniLibs {
            // Keep .so libraries extracted to nativeLibraryDir so dlopen() can load GL4ES/LWJGL/bridge libs
            useLegacyPackaging = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutinesAndroid)
    implementation(libs.koin.core)
    implementation(libs.commons.compress)
    implementation(libs.tukaani.xz)
}
