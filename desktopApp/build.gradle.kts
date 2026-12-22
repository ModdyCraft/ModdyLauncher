import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "com.moddy.moddylauncher.MainKt"

        // Cross-platform JVM memory & GC tuning (applies to Linux, Windows, and macOS).
        // Keeps the launcher lightweight while Minecraft itself runs in its own JVM process.
        jvmArgs(
            "-Xms32m",
            "-Xmx256m",
            "-XX:+UseG1GC",
            "-XX:MaxGCPauseMillis=50",
            "-XX:+UseStringDeduplication",
            "-XX:MinHeapFreeRatio=15",
            "-XX:MaxHeapFreeRatio=35",
            "-XX:G1PeriodicGCInterval=30000",
            "-XX:G1PeriodicGCSystemLoadThreshold=0.5",
            "-XX:+G1PeriodicGCInvokesConcurrent",
            "-XX:SoftRefLRUPolicyMSPerMB=50",
        )

        nativeDistributions {
            val appVersion = providers.gradleProperty("appVersion").get()
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ModdyLauncher"
            packageVersion = appVersion
            description = "Open-source Minecraft launcher with modern Epic-inspired UI, Personalization, 3D mouse-tracking Skin Viewer/Editor, Statistics, About hub, Activity Logs export, Instance Export/Import with Sandbox safety, Forge/NeoForge 1.20+ & 26.1+ support, and EN/ES XML i18n."
            vendor = "ModdyCraft"

            modules(
                "java.sql",
                "java.xml",
                "java.desktop",
                "java.naming",
                "java.management",
                "java.logging",
                "java.instrument",
                "java.net.http",
                "jdk.crypto.ec",
            )

            windows {
                shortcut = true
                menu = true
                menuGroup = "ModdyLauncher"
                dirChooser = true
                upgradeUuid = "7e4c53f9-2c2b-4a91-9e1d-88f64b5b6c09"
                iconFile.set(project.file("src/main/resources/icon.ico"))
            }

            linux {
                shortcut = true
                menuGroup = "Game"
                debPackageVersion = appVersion
                iconFile.set(project.file("src/main/resources/icon.png"))
            }

            macOS {
                bundleID = "com.moddy.moddylauncher"
                dockName = "ModdyLauncher"
                packageVersion = appVersion
                val icnsFile = project.file("src/main/resources/icon.icns")
                if (icnsFile.exists()) {
                    iconFile.set(icnsFile)
                }
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSHighResolutionCapable</key>
                        <true/>
                        <key>LSApplicationCategoryType</key>
                        <string>public.app-category.games</string>
                    """.trimIndent()
                }
            }
        }

        buildTypes {
            release {
                proguard {
                    configurationFiles.from(
                        project.file("proguard-rules.pro")
                    )
                }
            }
        }
    }
}