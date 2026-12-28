import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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
            "-Dfile.encoding=UTF-8",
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
            description = "Open-source Minecraft launcher with modern Epic-inspired UI, Personalization, 3D Skin Library, Statistics, About hub, Activity Logs export, Instance Export/Import with Sandbox safety, Forge/NeoForge 1.20+ & 26.1+ support, and EN/ES XML i18n."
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
                fileAssociation(
                    mimeType = "application/x-moddyinst",
                    extension = "moddyinst",
                    description = "ModdyLauncher Instance Package",
                    iconFile = project.file("src/main/resources/icon.ico"),
                )
            }

            linux {
                shortcut = true
                menuGroup = "Game"
                debPackageVersion = appVersion
                iconFile.set(project.file("src/main/resources/icon.png"))
                fileAssociation(
                    mimeType = "application/x-moddyinst",
                    extension = "moddyinst",
                    description = "ModdyLauncher Instance Package",
                    iconFile = project.file("src/main/resources/icon.png"),
                )
            }

            macOS {
                bundleID = "com.moddy.moddylauncher"
                dockName = "ModdyLauncher"
                packageVersion = appVersion
                val icnsFile = project.file("src/main/resources/icon.icns")
                if (icnsFile.exists()) {
                    iconFile.set(icnsFile)
                }
                fileAssociation(
                    mimeType = "application/x-moddyinst",
                    extension = "moddyinst",
                    description = "ModdyLauncher Instance Package",
                    iconFile = icnsFile.takeIf { it.exists() },
                )
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSHighResolutionCapable</key>
                        <true/>
                        <key>LSApplicationCategoryType</key>
                        <string>public.app-category.games</string>
                        <key>CFBundleDocumentTypes</key>
                        <array>
                            <dict>
                                <key>CFBundleTypeName</key>
                                <string>ModdyLauncher Instance Package</string>
                                <key>CFBundleTypeRole</key>
                                <string>Editor</string>
                                <key>LSHandlerRank</key>
                                <string>Owner</string>
                                <key>CFBundleTypeIconFile</key>
                                <string>ModdyLauncher.icns</string>
                                <key>CFBundleTypeExtensions</key>
                                <array>
                                    <string>moddyinst</string>
                                </array>
                                <key>CFBundleTypeMIMETypes</key>
                                <array>
                                    <string>application/x-moddyinst</string>
                                </array>
                                <key>LSItemContentTypes</key>
                                <array>
                                    <string>com.moddy.moddylauncher.instance</string>
                                </array>
                            </dict>
                        </array>
                        <key>UTExportedTypeDeclarations</key>
                        <array>
                            <dict>
                                <key>UTTypeIdentifier</key>
                                <string>com.moddy.moddylauncher.instance</string>
                                <key>UTTypeDescription</key>
                                <string>ModdyLauncher Instance Package</string>
                                <key>UTTypeConformsTo</key>
                                <array>
                                    <string>public.zip-archive</string>
                                    <string>public.data</string>
                                </array>
                                <key>UTTypeTagSpecification</key>
                                <dict>
                                    <key>public.filename-extension</key>
                                    <array>
                                        <string>moddyinst</string>
                                    </array>
                                    <key>public.mime-type</key>
                                    <string>application/x-moddyinst</string>
                                </dict>
                            </dict>
                        </array>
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

val desktopAppVersionProvider = providers.gradleProperty("appVersion")
val normalizedOsName: String = System.getProperty("os.name").lowercase().let { os ->
    when {
        os.contains("win") -> "windows"
        os.contains("mac") || os.contains("darwin") -> "macos"
        else -> "linux"
    }
}
val normalizedOsArch: String = System.getProperty("os.arch").lowercase().let { arch ->
    when {
        arch.contains("aarch64") || arch.contains("arm64") -> "arm64"
        else -> "x64"
    }
}

val packagePortableForCurrentOS by tasks.registering {
    group = "compose desktop"
    description = "Packages createDistributable into a versioned portable archive (ModdyLauncher-<version>-<os>-<arch>)."
    dependsOn("createDistributable")

    val versionProvider = desktopAppVersionProvider
    val osName = normalizedOsName
    val osArch = normalizedOsArch
    val appDir = layout.buildDirectory.dir("compose/binaries/main/app")
    val outDir = layout.buildDirectory.dir("compose/binaries/main/portable")

    inputs.property("appVersion", versionProvider)
    inputs.property("osName", osName)
    inputs.property("osArch", osArch)
    outputs.dir(outDir)

    doLast {
        val ver = versionProvider.get().trim()
        val sourceRoot = appDir.get().asFile
        val destDir = outDir.get().asFile.apply { mkdirs() }
        if (osName == "windows") {
            val zipTarget = destDir.resolve("ModdyLauncher-$ver-$osName-$osArch.zip")
            val baseDir = sourceRoot.resolve("ModdyLauncher")
            ZipOutputStream(zipTarget.outputStream().buffered()).use { zos ->
                baseDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val entryName = file.relativeTo(baseDir).path.replace('\\', '/')
                    zos.putNextEntry(ZipEntry(entryName))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        } else {
            val tarTarget = destDir.resolve("ModdyLauncher-$ver-$osName-$osArch.tar.gz")
            val entryName = if (osName == "macos") "ModdyLauncher.app" else "ModdyLauncher"
            val proc = ProcessBuilder("tar", "-czf", tarTarget.absolutePath, "-C", sourceRoot.absolutePath, entryName)
                .inheritIO()
                .start()
            check(proc.waitFor() == 0) { "Failed to create versioned portable archive: ${tarTarget.name}" }
        }
    }
}