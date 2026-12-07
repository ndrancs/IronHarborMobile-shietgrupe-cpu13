package org.vera20k

import android.app.AlertDialog
import android.content.Intent
import android.widget.Toast
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

internal object CrashRecoveryDialog {
    private val shownForSession = AtomicBoolean(false)

    @JvmStatic
    fun showIfPending(activity: VeraActivity) {
        if (activity.isFinishing || activity.isDestroyed) return
        val summary = SessionDiagnostics.pendingCrashSummary(activity) ?: return
        if (!shownForSession.compareAndSet(false, true)) return

        val safeModeNote = if (RendererCrashGuard.readState(activity).active) {
            "\n\nOpenGL ES safe-mode has been enabled automatically for this launch."
        } else {
            ""
        }

        activity.runOnUiThread {
            if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
            AlertDialog.Builder(activity)
                .setTitle("Previous Session Crash Detected")
                .setMessage(
                    "IronHarbor detected that the previous session ended unexpectedly:\n\n" +
                        summary +
                        safeModeNote +
                        "\n\nYou can export the full diagnostics ZIP before continuing.",
                )
                .setCancelable(true)
                .setPositiveButton("Share Crash Logs") { _, _ ->
                    val sharedRoot = safeSharedRoot(activity)
                    SessionDiagnostics.clearPendingCrash(activity)
                    Thread {
                        val result = runCatching { DiagnosticLogArchive.createZip(activity, sharedRoot).file }
                        activity.runOnUiThread {
                            result.fold(
                                onSuccess = { zip ->
                                    val uri = DiagnosticArchiveProvider.uriFor(activity, zip)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activity.startActivity(
                                        Intent.createChooser(share, "Share IronHarbor Crash Diagnostics"),
                                    )
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        activity,
                                        "Diagnostics ZIP failed: ${err.message}",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                },
                            )
                        }
                    }.start()
                }
                .setNeutralButton("Save Diagnostics ZIP") { _, _ ->
                    val sharedRoot = safeSharedRoot(activity)
                    SessionDiagnostics.clearPendingCrash(activity)
                    Thread {
                        val result = runCatching { DiagnosticLogArchive.createZipAndSave(activity, sharedRoot) }
                        activity.runOnUiThread {
                            result.fold(
                                onSuccess = { saved ->
                                    Toast.makeText(
                                        activity,
                                        "Saved diagnostics ZIP: ${saved.absolutePath}",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        activity,
                                        "Diagnostics ZIP failed: ${err.message}",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                },
                            )
                        }
                    }.start()
                }
                .setNegativeButton("Dismiss") { _, _ ->
                    SessionDiagnostics.clearPendingCrash(activity)
                }
                .setOnCancelListener {
                    SessionDiagnostics.clearPendingCrash(activity)
                }
                .show()
        }
    }

    private fun safeSharedRoot(activity: VeraActivity): File? =
        runCatching { SharedDataStorage(activity).directRootPath() }.getOrNull()
}
