package com.theskillapp.skillapp.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.ProgressBar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.shared.dialog.showSnackbar
import kotlinx.coroutines.launch

internal class AppUpdatePrompt(
    private val activity: AppCompatActivity,
    private val snackbar: View,
    private val updates: AppUpdatesViewModel,
) {
    private var dialog: AlertDialog? = null
    private var shown: AppUpdateState = AppUpdateState.Idle
    private var progress: ProgressBar? = null
    private val installPermission = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val ready = updates.state.value as? AppUpdateState.Ready ?: return@registerForActivityResult
        if (canInstall()) install(ready)
    }

    init {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { updates.checkWhileForeground() }
                updates.state.collect(::render)
            }
        }
        activity.lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) { dialog?.dismiss() }
        })
    }

    private fun render(state: AppUpdateState) {
        if (state == shown) return
        if (state is AppUpdateState.Downloading && shown is AppUpdateState.Downloading && progress != null) {
            progress?.progress = state.percent
            shown = state
            return
        }
        dialog?.dismiss()
        shown = state
        dialog = when (state) {
            AppUpdateState.Idle -> null
            AppUpdateState.Checking -> MaterialAlertDialogBuilder(activity)
                .setMessage(R.string.updates_checking)
                .setCancelable(false)
                .show()
            is AppUpdateState.Message -> {
                snackbar.showSnackbar(state.text)
                updates.dismiss()
                null
            }
            is AppUpdateState.Available -> available(state.release)
            is AppUpdateState.Downloading -> {
                val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    progress = state.percent
                }
                progress = bar
                MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.updates_downloading)
                    .setView(bar)
                    .setNegativeButton(android.R.string.cancel) { _, _ -> updates.cancelDownload() }
                    .setOnCancelListener { updates.cancelDownload() }
                    .show()
            }
            is AppUpdateState.Ready -> MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.updates_install)
                .setMessage(if (canInstall()) R.string.updates_install_ready else R.string.updates_install_permission)
                .setNegativeButton(android.R.string.cancel) { _, _ -> updates.dismiss() }
                .setPositiveButton(if (canInstall()) R.string.updates_install else R.string.settings) { _, _ ->
                    if (canInstall()) install(state) else askInstallPermission()
                }
                .setOnCancelListener { updates.dismiss() }
                .show()
        }
    }

    private fun available(release: UpdateResult.Available): AlertDialog {
        val builder = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.updates_available)
            .setMessage(activity.getString(
                if (release.apk == null) R.string.updates_no_apk else R.string.updates_available_version,
                release.version,
            ))
            .setNegativeButton(R.string.updates_postpone) { _, _ -> updates.postpone(release.version) }
            .setOnCancelListener { updates.dismiss() }
        if (release.apk != null) {
            builder.setPositiveButton(R.string.updates_download) { _, _ -> updates.download(release) }
        }
        return builder.show()
    }

    private fun canInstall() = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        activity.packageManager.canRequestPackageInstalls()

    private fun askInstallPermission() {
        try {
            // A denied request should show the ready screen again on return.
            shown = AppUpdateState.Idle
            installPermission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")))
        } catch (_: Exception) {
            snackbar.showSnackbar(R.string.updates_install_failed)
            updates.dismiss()
        }
    }

    private fun install(ready: AppUpdateState.Ready) {
        try {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.updates", ready.file)
            activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_: Exception) {
            snackbar.showSnackbar(R.string.updates_install_failed)
        } finally {
            updates.dismiss()
        }
    }
}
