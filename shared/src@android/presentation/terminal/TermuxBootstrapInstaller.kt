package com.nidoham.pocketide.presentation.terminal

import android.os.Build
import android.content.Context
import android.system.Os
import android.system.OsConstants
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

internal object TermuxBootstrapInstaller {
    const val version = "0.118.3"
    private const val BOOTSTRAP_VERSION = "2026.02.12-r1+apt.android-7"
    private const val OFFICIAL_TERMUX_DATA_DIR = "/data/data/com.termux"
    private const val OFFICIAL_TERMUX_FILES_DIR = "$OFFICIAL_TERMUX_DATA_DIR/files"
    private const val OFFICIAL_TERMUX_PREFIX = "/data/data/com.termux/files/usr"
    private val bootstrapBaseUrl =
        "https://github.com/termux/termux-packages/releases/download/bootstrap-${BOOTSTRAP_VERSION.replace("+", "%2B")}"

    private val checksums = mapOf(
        "aarch64" to "ea2aeba8819e517db711f8c32369e89e7c52cee73e07930ff91185e1ab93f4f3",
        "arm" to "a38f4d3b2f735f83be2bf54eff463e86dc32a3e2f9f861c1557c4378d249c018",
        "i686" to "f5bc0b025b9f3b420b5fcaeefc064f888f5f22a0d6fd7090f4aac0c33eb3555b",
        "x86_64" to "b7fd0f2e3a4de534be3144f9f91acc768630fc463eaf134ab2e64c545e834f7a",
    )

    fun prefix(filesDirectory: File): File = File(filesDirectory, "usr")

    fun ensureInstalled(filesDirectory: File): File {
        val prefix = prefix(filesDirectory)
        val shell = File(prefix, "bin/bash")
        val home = File(filesDirectory, "home")
        if (shell.isFile) {
            setOwnerPermissions(prefix)
            setOwnerPermissions(File(prefix, "bin"))
            ensureExecutableShell(shell)
            ensurePrivateDirectory(home, "Unable to create the Termux home directory.")
            ensurePrivateDirectory(File(prefix, "tmp"), "Unable to create the Termux temporary directory.")
            rewriteTermuxScripts(prefix, prefix)
            ensureAptConfiguration(filesDirectory, prefix)
            return prefix
        }

        val architecture = bootstrapArchitecture()
        val staging = File(filesDirectory, "usr-staging")
        val archive = File(filesDirectory, "termux-bootstrap.zip")
        if (staging.exists() && !staging.deleteRecursively()) {
            throw IOException("Unable to clear the previous Termux bootstrap staging directory.")
        }
        if (prefix.exists()) {
            throw IOException("The Termux prefix exists but is incomplete: ${prefix.absolutePath}")
        }
        if (!staging.mkdirs()) {
            throw IOException("Unable to create the Termux bootstrap staging directory.")
        }

        try {
            downloadBootstrap(architecture, archive)
            extractBootstrap(archive, staging)
            if (!File(staging, "bin/bash").isFile) {
                throw IOException("The official Termux bootstrap did not contain bash.")
            }
            rewriteTermuxScripts(staging, prefix)
            ensurePrivateDirectory(home, "Unable to create the Termux home directory.")
            val temp = File(staging, "tmp")
            ensurePrivateDirectory(temp, "Unable to create the Termux temporary directory.")
            setOwnerPermissions(staging)
            setOwnerPermissions(File(staging, "bin"))
            ensureExecutableShell(File(staging, "bin/bash"))
            if (!staging.renameTo(prefix)) {
                throw IOException("Unable to activate the Termux bootstrap.")
            }
            ensureAptConfiguration(filesDirectory, prefix)
            return prefix
        } catch (error: IOException) {
            staging.deleteRecursively()
            throw error
        } catch (error: android.system.ErrnoException) {
            staging.deleteRecursively()
            throw IOException("Unable to set up Termux filesystem permissions.", error)
        } finally {
            archive.delete()
        }
    }

    fun environment(context: Context, prefix: File): Array<String> {
        val filesDirectory = context.filesDir
        val home = File(filesDirectory, "home")
        val values = linkedMapOf(
            "HOME" to home.absolutePath,
            "PREFIX" to prefix.absolutePath,
            "PATH" to "${prefix.absolutePath}/bin",
            "SHELL" to "${prefix.absolutePath}/bin/bash",
            "TMPDIR" to "${prefix.absolutePath}/tmp",
            "LD_LIBRARY_PATH" to "${prefix.absolutePath}/lib",
            "APT_CONFIG" to File(prefix, "etc/apt/pocketide-apt.conf").absolutePath,
            "CURL_CA_BUNDLE" to File(prefix, "etc/tls/cert.pem").absolutePath,
            "SSL_CERT_FILE" to File(prefix, "etc/tls/cert.pem").absolutePath,
            "DPKG_ADMINDIR" to File(prefix, "var/lib/dpkg").absolutePath,
            "PIP_CONFIG_FILE" to File(prefix, "etc/pip.conf").absolutePath,
            "TERM" to "xterm-256color",
            "TERMINFO" to File(prefix, "share/terminfo").absolutePath,
            "TERMINFO_DIRS" to File(prefix, "share/terminfo").absolutePath,
            "LANG" to "en_US.UTF-8",
            "TERMUX_VERSION" to version,
            "TERMUX_APP_PACKAGE_MANAGER" to "apt",
            "TERMUX_MAIN_PACKAGE_FORMAT" to "debian",
            "TERMUX__PREFIX" to prefix.absolutePath,
            "TERMUX__ROOTFS_DIR" to prefix.absolutePath,
            "TERMUX__HOME" to home.absolutePath,
            "TERMUX__APP__PACKAGE_NAME" to context.packageName,
            "TERMUX__APP__FILES_DIR" to filesDirectory.absolutePath,
            "TERMUX__APP__TARGET_SDK" to context.applicationInfo.targetSdkVersion.toString(),
            "TERMUX__APP__UID" to context.applicationInfo.uid.toString(),
            "TERMUX__APP__PID" to android.os.Process.myPid().toString(),
            "ANDROID_DATA" to "/data",
            "ANDROID_ROOT" to "/system",
        )
        val termuxExec = File(prefix, "lib/libtermux-exec.so")
        if (termuxExec.isFile) {
            values["LD_PRELOAD"] = termuxExec.absolutePath
        }
        return values.map { (name, value) -> "$name=$value" }.toTypedArray()
    }

    fun defaultWorkingDirectory(filesDirectory: File, workspaceDirectory: String?): String {
        val workspace = workspaceDirectory?.let(::File)
        return if (
            workspace?.isDirectory == true &&
            workspace.canRead() &&
            workspace.canWrite() &&
            workspace.canExecute()
        ) {
            workspace.absolutePath
        } else {
            File(filesDirectory, "home").absolutePath
        }
    }

    private fun ensurePrivateDirectory(directory: File, failureMessage: String) {
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException(failureMessage)
        }
        setOwnerPermissions(directory)
    }

    private fun ensureAptConfiguration(filesDirectory: File, prefix: File) {
        val appDataDirectory = filesDirectory.parentFile
            ?: throw IOException("Unable to resolve the PocketIDE app data directory.")
        // Termux package archives store their prefix relative to /data/data/com.termux.
        val dpkgRootAliasParent = File(appDataDirectory, "data/data")
        ensurePrivateDirectory(
            dpkgRootAliasParent,
            "Unable to create the Termux package installation directory.",
        )
        val dpkgRootAlias = File(dpkgRootAliasParent, "com.termux")
        if (dpkgRootAlias.exists()) {
            if (dpkgRootAlias.canonicalPath != appDataDirectory.canonicalPath) {
                throw IOException("The Termux package installation path is already occupied.")
            }
        } else {
            try {
                Os.symlink(appDataDirectory.absolutePath, dpkgRootAlias.absolutePath)
            } catch (error: android.system.ErrnoException) {
                throw IOException("Unable to prepare the Termux package installation path.", error)
            }
        }
        val aptDirectory = File(prefix, "etc/apt")
        val directories = listOf(
            File(aptDirectory, "apt.conf.d"),
            File(aptDirectory, "sources.list.d"),
            File(prefix, "var/lib/apt/lists/partial"),
            File(prefix, "var/cache/apt/archives/partial"),
            File(prefix, "var/log/apt"),
            File(appDataDirectory, "cache/apt/archives"),
        )
        directories.forEach {
            ensurePrivateDirectory(it, "Unable to create the Termux APT configuration directory.")
        }
        ensureDefaultMirror(prefix, aptDirectory)
        ensureDpkgScriptRelocator(filesDirectory, prefix)

        val configFile = File(aptDirectory, "pocketide-apt.conf")
        val config = """
            Dir::Etc "${aptDirectory.absolutePath}";
            Dir::Etc::parts "${File(aptDirectory, "apt.conf.d").absolutePath}";
            Dir::Etc::main "${File(aptDirectory, "apt.conf").absolutePath}";
            Dir::Etc::sourcelist "${File(aptDirectory, "sources.list").absolutePath}";
            Dir::Etc::sourceparts "${File(aptDirectory, "sources.list.d").absolutePath}";
            Dir::Etc::trusted "${File(aptDirectory, "trusted.gpg").absolutePath}";
            Dir::Etc::trustedparts "${File(aptDirectory, "trusted.gpg.d").absolutePath}";
            Dir::State "${File(prefix, "var/lib/apt").absolutePath}";
            Dir::State::status "${File(prefix, "var/lib/dpkg/status").absolutePath}";
            Dir::State::lists "${File(prefix, "var/lib/apt/lists").absolutePath}";
            Dir::State::extended_states "${File(prefix, "var/lib/apt/extended_states").absolutePath}";
            Dir::Cache "${File(prefix, "var/cache/apt").absolutePath}";
            Dir::Cache::archives "${File(appDataDirectory, "cache/apt/archives").absolutePath}";
            Dir::Cache::pkgcache "";
            Dir::Cache::srcpkgcache "";
            Dir::Temp "${File(prefix, "tmp").absolutePath}";
            Dir::Log "${File(prefix, "var/log/apt").absolutePath}";
            Dir::Bin::methods "${File(prefix, "lib/apt/methods").absolutePath}";
            Acquire::https::CaInfo "${File(prefix, "etc/tls/cert.pem").absolutePath}";
            Acquire::https::Verify-Peer "true";
            Acquire::https::Verify-Host "true";
            Dir::Bin::solvers "${File(prefix, "lib/apt/solvers").absolutePath}";
            Dir::Bin::planners "${File(prefix, "lib/apt/planners").absolutePath}";
            Dir::Bin::dpkg "${File(prefix, "bin/dpkg").absolutePath}";
            Dir::Bin::gzip "${File(prefix, "bin/gzip").absolutePath}";
            Dir::Bin::bzip2 "${File(prefix, "bin/bzip2").absolutePath}";
            Dir::Bin::xz "${File(prefix, "bin/xz").absolutePath}";
            Dir::Bin::lz4 "${File(prefix, "bin/lz4").absolutePath}";
            Dir::Bin::zstd "${File(prefix, "bin/zstd").absolutePath}";
            Dir::Bin::lzma "${File(prefix, "bin/lzma").absolutePath}";
            Dir::Bin::apt-key "${File(prefix, "bin/apt-key").absolutePath}";
            Dir::Bin::gpgv "${File(prefix, "bin/gpgv").absolutePath}";
            DPkg::Path "${File(prefix, "bin").absolutePath}";
            DPkg::Pre-Invoke {
                "${File(prefix, "bin/pocketide-relocate-dpkg-scripts").absolutePath}";
            };
            DPkg::Options {
                "--instdir=${appDataDirectory.absolutePath}";
                "--admindir=${File(prefix, "var/lib/dpkg").absolutePath}";
                "--force-script-chrootless";
            };
        """.trimIndent()
        if (!configFile.isFile || configFile.readText() != config) {
            configFile.writeText(config)
        }
    }

    private fun ensureDefaultMirror(prefix: File, aptDirectory: File) {
        val termuxConfigurationDirectory = File(prefix, "etc/termux")
        val defaultMirror = File(termuxConfigurationDirectory, "mirrors/default")
        if (!defaultMirror.isFile) {
            throw IOException("The Termux bootstrap does not contain its default package mirror.")
        }

        val chosenMirrors = File(termuxConfigurationDirectory, "chosen_mirrors")
        if (chosenMirrors.exists()) return

        val mainMirror = readMirrorUrl(defaultMirror, "MAIN")
        val rootMirror = readMirrorUrl(defaultMirror, "ROOT")
        val x11Mirror = readMirrorUrl(defaultMirror, "X11")
        File(aptDirectory, "sources.list").writeText("deb $mainMirror stable main\n")
        val sourceParts = File(aptDirectory, "sources.list.d")
        File(sourceParts, "root.list")
            .takeIf(File::isFile)
            ?.writeText("deb $rootMirror root stable\n")
        File(sourceParts, "x11.list")
            .takeIf(File::isFile)
            ?.writeText("deb $x11Mirror x11 main\n")

        try {
            Os.symlink(defaultMirror.absolutePath, chosenMirrors.absolutePath)
        } catch (error: android.system.ErrnoException) {
            throw IOException("Unable to select the default Termux package mirror.", error)
        }
    }

    private fun ensureDpkgScriptRelocator(filesDirectory: File, prefix: File) {
        val appDataDirectory = filesDirectory.parentFile
            ?: throw IOException("Unable to resolve the PocketIDE app data directory.")
        val scriptFile = File(prefix, "bin/pocketide-relocate-dpkg-scripts")
        val script = buildString {
            appendLine("#!${File(prefix, "bin/bash").absolutePath}")
            appendLine("set -e")
            appendLine("prefix='${prefix.absolutePath}'")
            appendLine("for suffix in preinst postinst prerm postrm config triggers; do")
            appendLine("  for file in \"\$prefix/var/lib/dpkg/info/\"*.\"\$suffix\"; do")
            appendLine("    [ -f \"\$file\" ] || continue")
            appendLine("    \"\$prefix/bin/sed\" -i \\")
            appendLine("      -e 's|$OFFICIAL_TERMUX_PREFIX|${prefix.absolutePath}|g' \\")
            appendLine("      -e 's|$OFFICIAL_TERMUX_FILES_DIR|${filesDirectory.absolutePath}|g' \\")
            appendLine("      -e 's|$OFFICIAL_TERMUX_DATA_DIR|${appDataDirectory.absolutePath}|g' \\")
            appendLine("      \"\$file\"")
            appendLine("  done")
            appendLine("done")
        }
        if (!scriptFile.isFile || scriptFile.readText() != script) {
            scriptFile.writeText(script)
        }
        setOwnerPermissions(scriptFile)
    }

    private fun readMirrorUrl(mirrorFile: File, variableName: String): String {
        val line = mirrorFile.useLines { lines ->
            lines.firstOrNull { it.startsWith("$variableName=") }
        } ?: throw IOException("The default Termux mirror is missing its $variableName URL.")
        val url = line.substringAfter('=').trim().trim('"')
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw IOException("The default Termux mirror has an invalid $variableName URL.")
        }
        return url
    }

    private fun setOwnerPermissions(file: File) {
        try {
            Os.chmod(file.absolutePath, OsConstants.S_IRWXU)
        } catch (error: android.system.ErrnoException) {
            throw IOException("Unable to set Termux permissions for ${file.absolutePath}.", error)
        }
    }

    private fun ensureExecutableShell(shell: File) {
        setOwnerPermissions(shell)
        if (!shell.canExecute()) {
            throw IOException(
                "Android cannot execute the Termux shell from app storage. Install PocketIDE in internal storage and retry.",
            )
        }
    }

    private fun rewriteTermuxScripts(extractionRoot: File, installedPrefix: File) {
        val filesDirectory = installedPrefix.parentFile
            ?: throw IOException("Unable to resolve the Termux files directory.")
        val appDataDirectory = filesDirectory.parentFile
            ?: throw IOException("Unable to resolve the PocketIDE app data directory.")
        listOf("bin", "etc", "lib", "libexec", "share", "var")
            .map { File(extractionRoot, it) }
            .filter(File::isDirectory)
            .flatMap { it.walkTopDown().toList() }
            .forEach { file ->
                val mode = Os.lstat(file.absolutePath).st_mode
                if ((mode and OsConstants.S_IFMT) != OsConstants.S_IFLNK) return@forEach
                val target = Os.readlink(file.absolutePath)
                val relocatedTarget = target
                    .replace(OFFICIAL_TERMUX_PREFIX, installedPrefix.absolutePath)
                    .replace(OFFICIAL_TERMUX_FILES_DIR, filesDirectory.absolutePath)
                    .replace(OFFICIAL_TERMUX_DATA_DIR, appDataDirectory.absolutePath)
                if (target != relocatedTarget) {
                    Os.remove(file.absolutePath)
                    Os.symlink(relocatedTarget, file.absolutePath)
                }
            }
        listOf("bin", "etc", "libexec", "var/lib/dpkg/info")
            .map { File(extractionRoot, it) }
            .filter(File::isDirectory)
            .flatMap { it.walkTopDown().filter(File::isFile).toList() }
            .forEach { file ->
                if (file.absolutePath != file.canonicalPath || file.length() > 2_000_000) return@forEach
                val bytes = file.readBytes()
                if (bytes.any { it == 0.toByte() }) return@forEach
                val content = bytes.toString(Charsets.UTF_8)
                if (!content.toByteArray(Charsets.UTF_8).contentEquals(bytes)) return@forEach
                if (
                    OFFICIAL_TERMUX_PREFIX !in content &&
                    OFFICIAL_TERMUX_FILES_DIR !in content &&
                    OFFICIAL_TERMUX_DATA_DIR !in content
                ) return@forEach

                file.writeText(
                    content
                        .replace(OFFICIAL_TERMUX_PREFIX, installedPrefix.absolutePath)
                        .replace(OFFICIAL_TERMUX_FILES_DIR, filesDirectory.absolutePath)
                        .replace(OFFICIAL_TERMUX_DATA_DIR, appDataDirectory.absolutePath),
                    Charsets.UTF_8,
                )
            }
    }

    private fun bootstrapArchitecture(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            throw IOException("The Termux APT bootstrap requires Android 7.0 or later.")
        }
        val supportedAbi = Build.SUPPORTED_ABIS.firstOrNull()
            ?: throw IOException("This device did not report a supported Termux architecture.")
        return when (supportedAbi) {
            "arm64-v8a" -> "aarch64"
            "armeabi-v7a" -> "arm"
            "x86" -> "i686"
            "x86_64" -> "x86_64"
            else -> throw IOException("Termux does not support this device architecture: $supportedAbi")
        }
    }

    private fun downloadBootstrap(architecture: String, destination: File) {
        val connection = URL("$bootstrapBaseUrl/bootstrap-$architecture.zip")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = true
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("Termux bootstrap download failed with HTTP ${connection.responseCode}.")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            val expectedChecksum = checksums[architecture]
                ?: throw IOException("No checksum is configured for Termux architecture $architecture.")
            val actualChecksum = digest.digest().joinToString("") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
            if (actualChecksum != expectedChecksum) {
                throw IOException("The downloaded Termux bootstrap failed its SHA-256 checksum.")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractBootstrap(archive: File, staging: File) {
        val symlinks = mutableListOf<Pair<String, File>>()
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "SYMLINKS.txt") {
                    val reader = BufferedReader(InputStreamReader(zip, Charsets.UTF_8))
                    while (true) {
                        val line = reader.readLine() ?: break
                        val parts = line.split('\u2190')
                        if (parts.size != 2 || parts.any(String::isBlank)) {
                            throw IOException("The Termux bootstrap contains a malformed symlink entry.")
                        }
                        symlinks += parts[0] to resolveEntry(staging, parts[1])
                    }
                } else {
                    val target = resolveEntry(staging, entry.name)
                    if (entry.isDirectory) {
                        if (!target.isDirectory && !target.mkdirs()) {
                            throw IOException("Unable to create a Termux bootstrap directory.")
                        }
                    } else {
                        target.parentFile?.let { parent ->
                            if (!parent.isDirectory && !parent.mkdirs()) {
                                throw IOException("Unable to create a Termux bootstrap directory.")
                            }
                        }
                        FileOutputStream(target).use { output ->
                            while (true) {
                                val read = zip.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                            }
                        }
                        if (
                            entry.name.startsWith("bin/") ||
                            entry.name.startsWith("libexec") ||
                            entry.name.startsWith("lib/apt/apt-helper") ||
                            entry.name.startsWith("lib/apt/methods")
                        ) {
                            try {
                                Os.chmod(target.absolutePath, OsConstants.S_IRWXU)
                            } catch (error: android.system.ErrnoException) {
                                throw IOException("Unable to set executable permissions for Termux.", error)
                            }
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        if (symlinks.isEmpty()) {
            throw IOException("The Termux bootstrap did not contain its symlink manifest.")
        }
        symlinks.forEach { (target, link) ->
            try {
                Os.symlink(target, link.absolutePath)
            } catch (error: android.system.ErrnoException) {
                throw IOException("Unable to create a Termux bootstrap symlink.", error)
            }
        }
    }

    private fun resolveEntry(root: File, path: String): File {
        val normalized = path.replace('\\', '/')
        if (normalized.startsWith('/') || normalized.split('/').any { it == ".." }) {
            throw IOException("The Termux bootstrap contains a path outside its prefix.")
        }
        val rootPath = root.canonicalPath
        val result = File(root, normalized)
        if (!result.canonicalPath.startsWith("$rootPath${File.separator}")) {
            throw IOException("The Termux bootstrap contains a path outside its prefix.")
        }
        return result
    }
}
