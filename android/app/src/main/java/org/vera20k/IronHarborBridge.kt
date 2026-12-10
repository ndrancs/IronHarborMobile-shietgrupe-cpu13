package org.vera20k

import android.content.Context
import android.os.Build
import java.io.File

/**
 * Thin JNI bridge between the upstream-native Android UI (`VeraActivity` /
 * `IronHarborSettingsDialog`) and VERA20K's `config.toml` / `VERA.INI` owners.
 *
 * All game-file reads happen directly from the user-selected `GameRoot` without
 * copying into `Documents/RA2Harbor/` (`SharedDataRoot`).
 */
object IronHarborBridge {
    private const val PREFS_NAME = "ironharbor_roots"
    private const val KEY_GAME_ROOT = "game_root"

    init {
        if (Build.FINGERPRINT != "robolectric") {
            System.loadLibrary("vera20k_android")
        }
    }

    @JvmStatic
    fun sharedDataRoot(context: Context): File {
        // The running engine's root is fixed. Granting storage access must not
        // redirect settings to Documents/RA2Harbor behind the engine's back.
        if (context is VeraActivity) {
            context.engineConfigFile()?.parentFile?.parentFile?.let { return it }
        }
        val saved = File(context.filesDir, "launcher-data-root.txt")
        runCatching { File(saved.readText().trim()) }.getOrNull()
            ?.takeIf { it.isAbsolute && it.isDirectory && it.canRead() }
            ?.let { return it }
        return context.filesDir
    }

    @JvmStatic
    fun savedGameRoot(context: Context): String {
        val fromStorage = SharedDataStorage(context).gameSourcePath()
        if (fromStorage != null) return fromStorage.absolutePath
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GAME_ROOT, "")
            .orEmpty()
    }

    @JvmStatic
    fun saveGameRoot(context: Context, directory: File): Result<String> {
        if (!directory.isDirectory) {
            return Result.failure(IllegalArgumentException("Selected GameRoot does not exist: ${directory.absolutePath}"))
        }
        if (!DirectGameStorage.valid(directory)) {
            return Result.failure(
                IllegalArgumentException("GameRoot needs readable ra2.mix (and ra2md.mix for YR)"),
            )
        }
        val dataRoot = sharedDataRoot(context)
        val configOut = runCatching {
            nativeSetGameRoot(directory.absolutePath, dataRoot.absolutePath)
        }.getOrElse { err ->
            return Result.failure(err)
        }
        if (configOut.startsWith("ERROR:")) {
            return Result.failure(IllegalStateException(configOut.removePrefix("ERROR:").trim()))
        }
        val configFile = File(File(dataRoot, "Config"), "config.toml").apply { parentFile?.mkdirs() }
        runCatching {
            val temporary = java.nio.file.Files.createTempFile(configFile.parentFile!!.toPath(), ".config-", ".tmp")
            try {
                java.io.FileOutputStream(temporary.toFile()).use { output ->
                    output.write(configOut.toByteArray(Charsets.UTF_8))
                    output.fd.sync()
                }
                java.nio.file.Files.move(temporary, configFile.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                java.nio.file.Files.deleteIfExists(temporary)
            }
        }.getOrElse { return Result.failure(it) }
        SharedDataStorage(context).setGameSourcePath(directory)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GAME_ROOT, directory.absolutePath)
            .apply()
        return Result.success(directory.absolutePath)
    }

    @JvmStatic
    fun getRenderer(context: Context): String =
        runCatching { nativeGetRenderer(sharedDataRoot(context).absolutePath) }.getOrDefault("auto")

    @JvmStatic
    fun setRenderer(context: Context, renderer: String): String =
        runCatching { nativeSetRenderer(renderer, sharedDataRoot(context).absolutePath) }.getOrDefault("auto")

    @JvmStatic
    fun getAresSetting(context: Context): String =
        runCatching { nativeGetAresSetting(sharedDataRoot(context).absolutePath) }.getOrDefault("Auto")

    @JvmStatic
    fun setAresSetting(context: Context, value: String): String =
        runCatching { nativeSetAresSetting(value, sharedDataRoot(context).absolutePath) }.getOrDefault("Auto")

    @JvmStatic
    fun getIniProfile(context: Context): String =
        runCatching { nativeGetIniProfile(sharedDataRoot(context).absolutePath) }.getOrDefault("yr")

    @JvmStatic
    fun setIniProfile(context: Context, profile: String): String =
        runCatching { nativeSetIniProfile(profile, sharedDataRoot(context).absolutePath) }.getOrDefault("yr")

    @JvmStatic
    external fun nativeSetGameRoot(gameRoot: String, dataDirectory: String): String

    @JvmStatic
    external fun nativeGetRenderer(dataDirectory: String): String

    @JvmStatic
    external fun nativeSetRenderer(renderer: String, dataDirectory: String): String

    @JvmStatic
    external fun nativeGetAresSetting(dataDirectory: String): String

    @JvmStatic
    external fun nativeSetAresSetting(value: String, dataDirectory: String): String

    @JvmStatic
    external fun nativeGetIniProfile(dataDirectory: String): String

    @JvmStatic
    external fun nativeSetIniProfile(profile: String, dataDirectory: String): String
}
