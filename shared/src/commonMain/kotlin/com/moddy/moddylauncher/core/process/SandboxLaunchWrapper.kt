package com.moddy.moddylauncher.core.process

import com.moddy.moddylauncher.core.config.LauncherPaths
import java.io.File

enum class SandboxMechanism {
    LINUX_BUBBLEWRAP,
    LINUX_FIREJAIL,
    WINDOWS_JOB_OBJECT,
    MACOS_SANDBOX_EXEC,
    ENV_ISOLATION_FALLBACK,
}

data class SandboxLaunchConfig(
    val enabled: Boolean = false,
    val readOnlySharedDirs: Boolean = true,
    val blockNetwork: Boolean = false,
) {
    companion object {
        val DISABLED = SandboxLaunchConfig(enabled = false)
    }
}

data class SandboxEnvironmentInfo(
    val mechanism: SandboxMechanism,
    val toolAvailable: Boolean,
    val toolPath: String? = null,
    val platformName: String,
    val supportsNetworkIsolation: Boolean,
    val supportsFilesystemIsolation: Boolean,
)

data class SandboxedCommandSpec(
    val command: List<String>,
    val environmentOverrides: Map<String, String>,
    val mechanism: SandboxMechanism,
    val logs: List<String>,
)

/**
 * Platform-aware optional Sandbox Mode wrapper for modded Minecraft launches.
 *
 * Isolation hierarchy:
 * - Linux: prefers Bubblewrap (`bwrap`) with mount/PID namespaces, read-only system/JRE/meta
 *   binds, private `/tmp`, writable bind restricted exclusively to the active instance folder,
 *   and optional `--unshare-net`. Falls back to `firejail` if `bwrap` is absent.
 * - Windows: uses a native PowerShell Win32 Job Object wrapper (`JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE`
 *   + UI restrictions blocking clipboard/desktop/exit-window abuse) combined with an isolated
 *   per-instance `USERPROFILE`/`APPDATA`/`LOCALAPPDATA`/`TEMP` directory.
 * - Fallback (when host OS sandboxing tool is not installed): warns explicitly in the instance
 *   console and applies environment/temp-directory containment inside `<profile>/.sandbox_home`.
 */
object SandboxLaunchWrapper {

    fun detectEnvironment(): SandboxEnvironmentInfo {
        return when {
            LauncherPaths.isLinux -> {
                val bwrap = findExecutableOnPath("bwrap", listOf("/usr/bin/bwrap", "/bin/bwrap", "/usr/local/bin/bwrap"))
                if (bwrap != null) {
                    SandboxEnvironmentInfo(
                        mechanism = SandboxMechanism.LINUX_BUBBLEWRAP,
                        toolAvailable = true,
                        toolPath = bwrap.absolutePath,
                        platformName = "Linux",
                        supportsNetworkIsolation = true,
                        supportsFilesystemIsolation = true,
                    )
                } else {
                    val firejail = findExecutableOnPath("firejail", listOf("/usr/bin/firejail", "/usr/local/bin/firejail"))
                    if (firejail != null) {
                        SandboxEnvironmentInfo(
                            mechanism = SandboxMechanism.LINUX_FIREJAIL,
                            toolAvailable = true,
                            toolPath = firejail.absolutePath,
                            platformName = "Linux",
                            supportsNetworkIsolation = true,
                            supportsFilesystemIsolation = true,
                        )
                    } else {
                        SandboxEnvironmentInfo(
                            mechanism = SandboxMechanism.ENV_ISOLATION_FALLBACK,
                            toolAvailable = false,
                            toolPath = null,
                            platformName = "Linux",
                            supportsNetworkIsolation = false,
                            supportsFilesystemIsolation = false,
                        )
                    }
                }
            }

            LauncherPaths.isWindows -> {
                val ps = findExecutableOnPath(
                    "powershell.exe",
                    listOf(
                        "C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe",
                    ),
                )
                SandboxEnvironmentInfo(
                    mechanism = if (ps != null) SandboxMechanism.WINDOWS_JOB_OBJECT else SandboxMechanism.ENV_ISOLATION_FALLBACK,
                    toolAvailable = ps != null,
                    toolPath = ps?.absolutePath,
                    platformName = "Windows",
                    supportsNetworkIsolation = false,
                    supportsFilesystemIsolation = false,
                )
            }

            LauncherPaths.isMac -> {
                val sandboxExec = File("/usr/bin/sandbox-exec").takeIf { it.exists() && it.canExecute() }
                SandboxEnvironmentInfo(
                    mechanism = if (sandboxExec != null) SandboxMechanism.MACOS_SANDBOX_EXEC else SandboxMechanism.ENV_ISOLATION_FALLBACK,
                    toolAvailable = sandboxExec != null,
                    toolPath = sandboxExec?.absolutePath,
                    platformName = "macOS",
                    supportsNetworkIsolation = sandboxExec != null,
                    supportsFilesystemIsolation = sandboxExec != null,
                )
            }

            else -> SandboxEnvironmentInfo(
                mechanism = SandboxMechanism.ENV_ISOLATION_FALLBACK,
                toolAvailable = false,
                toolPath = null,
                platformName = LauncherPaths.os,
                supportsNetworkIsolation = false,
                supportsFilesystemIsolation = false,
            )
        }
    }

    fun wrapCommand(
        javaCommand: List<String>,
        profileDir: File,
        jreRoot: File,
        metaDir: File,
        config: SandboxLaunchConfig,
        envInfo: SandboxEnvironmentInfo = detectEnvironment(),
    ): SandboxedCommandSpec {
        if (!config.enabled) {
            return SandboxedCommandSpec(
                command = javaCommand,
                environmentOverrides = emptyMap(),
                mechanism = envInfo.mechanism,
                logs = emptyList(),
            )
        }

        val sandboxHome = File(profileDir, ".sandbox_home").apply { mkdirs() }
        val sandboxTmp = File(sandboxHome, "tmp").apply { mkdirs() }
        val baseEnv = mutableMapOf(
            "MODDY_SANDBOX" to "1",
            "TMPDIR" to sandboxTmp.absolutePath,
            "TEMP" to sandboxTmp.absolutePath,
            "TMP" to sandboxTmp.absolutePath,
        )

        return when (envInfo.mechanism) {
            SandboxMechanism.LINUX_BUBBLEWRAP -> {
                val bwrapBin = envInfo.toolPath ?: "bwrap"
                val cmd = buildLinuxBubblewrapCommand(
                    bwrapBin = bwrapBin,
                    javaCommand = javaCommand,
                    profileDir = profileDir,
                    sandboxHome = sandboxHome,
                    jreRoot = jreRoot,
                    metaDir = metaDir,
                    readOnlySharedDirs = config.readOnlySharedDirs,
                    blockNetwork = config.blockNetwork,
                )
                val logs = buildList {
                    add("[SANDBOX] Active via Linux Bubblewrap ($bwrapBin): PID + mount namespace isolation.")
                    add("[SANDBOX] Writable path restricted to instance directory: ${profileDir.absolutePath}")
                    if (config.readOnlySharedDirs) {
                        add("[SANDBOX] Shared JRE & Minecraft meta libraries mounted read-only.")
                    }
                    if (config.blockNetwork) {
                        add("[SANDBOX] Network namespace unshared (--unshare-net): offline singleplayer mode.")
                    }
                }
                SandboxedCommandSpec(cmd, baseEnv, SandboxMechanism.LINUX_BUBBLEWRAP, logs)
            }

            SandboxMechanism.LINUX_FIREJAIL -> {
                val firejailBin = envInfo.toolPath ?: "firejail"
                val cmd = buildList {
                    add(firejailBin)
                    add("--noprofile")
                    add("--noroot")
                    add("--caps.drop=all")
                    add("--seccomp")
                    add("--private-tmp")
                    add("--whitelist=${profileDir.absolutePath}")
                    add("--read-only=${jreRoot.absolutePath}")
                    if (config.readOnlySharedDirs) {
                        add("--read-only=${metaDir.absolutePath}")
                    }
                    if (config.blockNetwork) {
                        add("--net=none")
                    }
                    add("--")
                    addAll(javaCommand)
                }
                val logs = listOf(
                    "[SANDBOX] Active via Linux Firejail ($firejailBin): seccomp + caps.drop=all + whitelisted instance dir.",
                    "[SANDBOX] Writable path restricted to instance directory: ${profileDir.absolutePath}",
                )
                SandboxedCommandSpec(cmd, baseEnv, SandboxMechanism.LINUX_FIREJAIL, logs)
            }

            SandboxMechanism.WINDOWS_JOB_OBJECT -> {
                val psBin = envInfo.toolPath ?: "powershell.exe"
                val scriptFile = writeWindowsJobObjectScript(sandboxHome, javaCommand, profileDir)
                val winEnv = baseEnv + mapOf(
                    "USERPROFILE" to sandboxHome.absolutePath,
                    "APPDATA" to File(sandboxHome, "AppData\\Roaming").apply { mkdirs() }.absolutePath,
                    "LOCALAPPDATA" to File(sandboxHome, "AppData\\Local").apply { mkdirs() }.absolutePath,
                )
                val cmd = listOf(
                    psBin,
                    "-NoProfile",
                    "-NonInteractive",
                    "-ExecutionPolicy",
                    "Bypass",
                    "-File",
                    scriptFile.absolutePath,
                )
                val logs = listOf(
                    "[SANDBOX] Active via Windows Job Object + isolated profile environment.",
                    "[SANDBOX] Process UI restrictions enabled (no clipboard/desktop hijack, kill-on-close).",
                    "[SANDBOX] USERPROFILE/APPDATA/TEMP redirected to ${sandboxHome.absolutePath}",
                )
                SandboxedCommandSpec(cmd, winEnv, SandboxMechanism.WINDOWS_JOB_OBJECT, logs)
            }

            SandboxMechanism.MACOS_SANDBOX_EXEC -> {
                val profileFile = writeMacSandboxProfile(
                    sandboxHome = sandboxHome,
                    profileDir = profileDir,
                    jreRoot = jreRoot,
                    metaDir = metaDir,
                    blockNetwork = config.blockNetwork,
                )
                val cmd = listOf(envInfo.toolPath ?: "/usr/bin/sandbox-exec", "-f", profileFile.absolutePath) + javaCommand
                val logs = listOf(
                    "[SANDBOX] Active via macOS sandbox-exec profile (writes restricted to instance directory).",
                )
                SandboxedCommandSpec(cmd, baseEnv, SandboxMechanism.MACOS_SANDBOX_EXEC, logs)
            }

            SandboxMechanism.ENV_ISOLATION_FALLBACK -> {
                val fallbackEnv = baseEnv + mapOf(
                    "HOME" to sandboxHome.absolutePath,
                    "USERPROFILE" to sandboxHome.absolutePath,
                    "XDG_CONFIG_HOME" to File(sandboxHome, ".config").apply { mkdirs() }.absolutePath,
                    "XDG_DATA_HOME" to File(sandboxHome, ".local/share").apply { mkdirs() }.absolutePath,
                )
                val logs = listOf(
                    "[WARN] [SANDBOX] OS sandbox tool (bwrap / firejail) not found on ${envInfo.platformName}.",
                    "[SANDBOX] Falling back to isolated HOME/TEMP directory containment inside ${sandboxHome.absolutePath}.",
                    "[SANDBOX] Install 'bubblewrap' on Linux for full filesystem & PID namespace isolation.",
                )
                SandboxedCommandSpec(javaCommand, fallbackEnv, SandboxMechanism.ENV_ISOLATION_FALLBACK, logs)
            }
        }
    }

    internal fun buildLinuxBubblewrapCommand(
        bwrapBin: String,
        javaCommand: List<String>,
        profileDir: File,
        sandboxHome: File,
        jreRoot: File,
        metaDir: File,
        readOnlySharedDirs: Boolean,
        blockNetwork: Boolean,
    ): List<String> = buildList {
        add(bwrapBin)
        add("--unshare-pid")
        add("--die-with-parent")
        add("--new-session")
        if (blockNetwork) {
            add("--unshare-net")
        }

        // Standard read-only OS runtime trees
        listOf("/usr", "/lib", "/lib64", "/bin", "/sbin", "/etc").forEach { sysPath ->
            if (File(sysPath).exists()) {
                add("--ro-bind")
                add(sysPath)
                add(sysPath)
            }
        }

        // Minimal kernel/device filesystems required for OpenGL, Vulkan, ALSA/PulseAudio & JVM
        add("--proc"); add("/proc")
        add("--dev-bind"); add("/dev"); add("/dev")
        add("--tmpfs"); add("/tmp")
        add("--tmpfs"); add("/run")

        // Preserve display (X11 / Wayland) and audio sockets read-only without exposing user home
        val x11Dir = File("/tmp/.X11-unix")
        if (x11Dir.exists()) {
            add("--ro-bind"); add(x11Dir.absolutePath); add(x11Dir.absolutePath)
        }
        val xauth = System.getenv("XAUTHORITY")?.let(::File)?.takeIf { it.exists() }
        if (xauth != null) {
            add("--ro-bind"); add(xauth.absolutePath); add(xauth.absolutePath)
        }
        val xdgRuntime = System.getenv("XDG_RUNTIME_DIR")?.let(::File)?.takeIf { it.exists() }
        if (xdgRuntime != null) {
            add("--ro-bind"); add(xdgRuntime.absolutePath); add(xdgRuntime.absolutePath)
        }

        // Bind JRE & shared meta read-only (or writable if user disabled read-only shared dirs)
        val sharedBindFlag = if (readOnlySharedDirs) "--ro-bind" else "--bind"
        val jrePath = jreRoot.canonicalFile.absolutePath
        if (File(jrePath).exists()) {
            add(sharedBindFlag); add(jrePath); add(jrePath)
        }
        val metaPath = metaDir.canonicalFile.absolutePath
        if (File(metaPath).exists()) {
            add(sharedBindFlag); add(metaPath); add(metaPath)
        }

        // ONLY the active instance profile directory is writable
        val profilePath = profileDir.canonicalFile.absolutePath
        add("--bind"); add(profilePath); add(profilePath)
        add("--chdir"); add(profilePath)
        add("--setenv"); add("HOME"); add(sandboxHome.absolutePath)
        add("--setenv"); add("MODDY_SANDBOX"); add("1")

        add("--")
        addAll(javaCommand)
    }

    private fun writeWindowsJobObjectScript(
        sandboxHome: File,
        javaCommand: List<String>,
        profileDir: File,
    ): File {
        val scriptFile = File(sandboxHome, "moddy_sandbox_launch.ps1")
        val exe = javaCommand.firstOrNull().orEmpty().replace("'", "''")
        val argArray = javaCommand.drop(1).joinToString(", ") { arg ->
            "'${arg.replace("'", "''")}'"
        }
        val workDir = profileDir.absolutePath.replace("'", "''")

        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            Add-Type -TypeDefinition @'
            using System;
            using System.Runtime.InteropServices;

            public static class ModdyWinSandbox {
                [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
                public static extern IntPtr CreateJobObject(IntPtr lpJobAttributes, string lpName);

                [DllImport("kernel32.dll", SetLastError = true)]
                public static extern bool SetInformationJobObject(IntPtr hJob, int infoType, IntPtr lpJobObjectInfo, uint cbJobObjectInfoLength);

                [DllImport("kernel32.dll", SetLastError = true)]
                public static extern bool AssignProcessToJobObject(IntPtr hJob, IntPtr hProcess);

                [StructLayout(LayoutKind.Sequential)]
                public struct JOBOBJECT_BASIC_LIMIT_INFORMATION {
                    public long PerProcessUserTimeLimit;
                    public long PerJobUserTimeLimit;
                    public uint LimitFlags;
                    public UIntPtr MinimumWorkingSetSize;
                    public UIntPtr MaximumWorkingSetSize;
                    public uint ActiveProcessLimit;
                    public UIntPtr Affinity;
                    public uint PriorityClass;
                    public uint SchedulingClass;
                }

                [StructLayout(LayoutKind.Sequential)]
                public struct IO_COUNTERS {
                    public ulong ReadOperationCount;
                    public ulong WriteOperationCount;
                    public ulong OtherOperationCount;
                    public ulong ReadTransferCount;
                    public ulong WriteTransferCount;
                    public ulong OtherTransferCount;
                }

                [StructLayout(LayoutKind.Sequential)]
                public struct JOBOBJECT_EXTENDED_LIMIT_INFORMATION {
                    public JOBOBJECT_BASIC_LIMIT_INFORMATION BasicLimitInformation;
                    public IO_COUNTERS IoInfo;
                    public UIntPtr ProcessMemoryLimit;
                    public UIntPtr JobMemoryLimit;
                    public UIntPtr PeakProcessMemoryUsed;
                    public UIntPtr PeakJobMemoryUsed;
                }

                [StructLayout(LayoutKind.Sequential)]
                public struct JOBOBJECT_BASIC_UI_RESTRICTIONS {
                    public uint UIRestrictionsClass;
                }

                public static IntPtr CreateHardenedJob() {
                    IntPtr job = CreateJobObject(IntPtr.Zero, null);
                    if (job == IntPtr.Zero) return IntPtr.Zero;

                    // JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE (0x2000)
                    var ext = new JOBOBJECT_EXTENDED_LIMIT_INFORMATION();
                    ext.BasicLimitInformation.LimitFlags = 0x2000;
                    int extSize = Marshal.SizeOf(typeof(JOBOBJECT_EXTENDED_LIMIT_INFORMATION));
                    IntPtr extPtr = Marshal.AllocHGlobal(extSize);
                    try {
                        Marshal.StructureToPtr(ext, extPtr, false);
                        SetInformationJobObject(job, 9, extPtr, (uint)extSize);
                    } finally {
                        Marshal.FreeHGlobal(extPtr);
                    }

                    // UI Restrictions: HANDLES (0x1) | READCLIPBOARD (0x2) | SYSTEMPARAMETERS (0x8) | EXITWINDOWS (0x40) | GLOBALATOMS (0x20)
                    var ui = new JOBOBJECT_BASIC_UI_RESTRICTIONS { UIRestrictionsClass = 0x1 | 0x2 | 0x8 | 0x20 | 0x40 };
                    int uiSize = Marshal.SizeOf(typeof(JOBOBJECT_BASIC_UI_RESTRICTIONS));
                    IntPtr uiPtr = Marshal.AllocHGlobal(uiSize);
                    try {
                        Marshal.StructureToPtr(ui, uiPtr, false);
                        SetInformationJobObject(job, 4, uiPtr, (uint)uiSize);
                    } finally {
                        Marshal.FreeHGlobal(uiPtr);
                    }
                    return job;
                }
            }
            '@

            ${'$'}psi = New-Object System.Diagnostics.ProcessStartInfo
            ${'$'}psi.FileName = '$exe'
            ${'$'}psi.WorkingDirectory = '$workDir'
            ${'$'}psi.UseShellExecute = ${'$'}false
            ${'$'}argList = @($argArray)
            ${'$'}psi.Arguments = (${'$'}argList | ForEach-Object {
                if (${'$'}_ -match '[\s"]') { '"' + (${'$'}_ -replace '"', '\"') + '"' } else { ${'$'}_ }
            }) -join ' '

            try {
                ${'$'}job = [ModdyWinSandbox]::CreateHardenedJob()
                ${'$'}proc = [System.Diagnostics.Process]::Start(${'$'}psi)
                if (${'$'}job -ne [IntPtr]::Zero) {
                    [void][ModdyWinSandbox]::AssignProcessToJobObject(${'$'}job, ${'$'}proc.Handle)
                }
                # Immediately scrub the launcher script containing tokens once the child process starts
                Remove-Item -LiteralPath ${'$'}PSCommandPath -Force -ErrorAction SilentlyContinue
                ${'$'}proc.WaitForExit()
                exit ${'$'}proc.ExitCode
            } finally {
                Remove-Item -LiteralPath ${'$'}PSCommandPath -Force -ErrorAction SilentlyContinue
            }
        """.trimIndent()

        scriptFile.writeText(script)
        return scriptFile
    }

    private fun writeMacSandboxProfile(
        sandboxHome: File,
        profileDir: File,
        jreRoot: File,
        metaDir: File,
        blockNetwork: Boolean,
    ): File {
        val sbFile = File(sandboxHome, "moddy_sandbox.sb")
        val netRule = if (blockNetwork) "(deny network*)" else "(allow network*)"
        val content = """
            (version 1)
            (allow default)
            (deny file-write*)
            (allow file-write*
                (subpath "${profileDir.canonicalFile.absolutePath}")
                (subpath "${sandboxHome.canonicalFile.absolutePath}")
                (subpath "/tmp")
                (subpath "/private/tmp")
                (subpath "/private/var/folders"))
            (allow file-read*
                (subpath "${jreRoot.canonicalFile.absolutePath}")
                (subpath "${metaDir.canonicalFile.absolutePath}"))
            $netRule
        """.trimIndent()
        sbFile.writeText(content)
        return sbFile
    }

    private fun findExecutableOnPath(name: String, knownLocations: List<String>): File? {
        for (loc in knownLocations) {
            val f = File(loc)
            if (f.exists() && f.isFile && (LauncherPaths.isWindows || f.canExecute())) {
                return f
            }
        }
        val pathEnv = System.getenv("PATH") ?: return null
        val sep = File.pathSeparatorChar
        for (dir in pathEnv.split(sep)) {
            if (dir.isBlank()) continue
            val candidate = File(dir, name)
            if (candidate.exists() && candidate.isFile && (LauncherPaths.isWindows || candidate.canExecute())) {
                return candidate
            }
        }
        return null
    }
}
