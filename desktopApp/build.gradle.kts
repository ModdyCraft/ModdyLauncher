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

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ModdyLauncher"
            packageVersion = "1.0.14"
            description = "Open-source Minecraft launcher with modern Epic-inspired UI, Personalization (OLED & Compact modes), embedded console, Forge/NeoForge 1.20+ & 26.1+ support, Repair, scoped in-instance mod browser, Modrinth/CurseForge storefront, Microsoft login, optional Sandbox Mode, and XML i18n."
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
                debPackageVersion = "1.0.13"
                iconFile.set(project.file("src/main/resources/icon.png"))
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