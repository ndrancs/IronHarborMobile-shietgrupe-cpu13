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
        val shared = SharedDataStorage(context).directRootPath()
        if (shared != null) {
            LauncherDataRootPointer.publish(context.filesDir, shared)
            return shared
        }
        LauncherDataRootPointer.clear(context.filesDir)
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
        val missing = GameFolderValidation.missingRequiredArchives(directory, "auto", true)
        if (missing.isNotEmpty()) {
            return Result.failure(
                IllegalArgumentException("Missing required retail archives in GameRoot: ${missing.joinToString()}"),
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
        configFile.writeText(configOut)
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
