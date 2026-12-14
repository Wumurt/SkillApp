package com.theskillapp.skillapp.ui.settings

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.theskillapp.skillapp.BuildConfig
import com.theskillapp.skillapp.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Duration

internal sealed interface AppUpdateState {
    object Idle : AppUpdateState
    object Checking : AppUpdateState
    data class Message(@StringRes val text: Int) : AppUpdateState
    data class Available(val release: UpdateResult.Available) : AppUpdateState
    data class Downloading(val percent: Int) : AppUpdateState
    data class Ready(val file: File) : AppUpdateState
}

private val checkInterval = Duration.ofHours(12).toMillis()
private val postponeInterval = Duration.ofDays(1).toMillis()

internal fun automaticCheckDue(lastCheck: Long, now: Long) = now - lastCheck !in 0 until checkInterval

internal fun shouldOfferUpdate(
    manual: Boolean, version: String, postponedVersion: String?, postponedUntil: Long, now: Long,
) = manual || version != postponedVersion || now >= postponedUntil

internal class AppUpdatesViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("app_updates", 0)
    private val mutableState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state = mutableState.asStateFlow()
    private var operation: Job? = null
    private var checking = false
    private var requestedManually = false

    suspend fun checkWhileForeground() {
        while (true) {
            val now = System.currentTimeMillis()
            val lastCheck = prefs.getLong("last_check", 0)
            if (automaticCheckDue(lastCheck, now)) {
                check(manual = false)
                delay(checkInterval)
            } else {
                delay(checkInterval - (now - lastCheck))
            }
        }
    }

    fun check(manual: Boolean = true) {
        if (checking) {
            if (manual) {
                requestedManually = true
                mutableState.value = AppUpdateState.Checking
            }
            return
        }
        if (operation?.isActive == true || state.value is AppUpdateState.Ready) return
        if (!manual && state.value != AppUpdateState.Idle) return
        val now = System.currentTimeMillis()
        prefs.edit().putLong("last_check", now).apply()
        checking = true
        requestedManually = manual
        if (manual) mutableState.value = AppUpdateState.Checking
        operation = viewModelScope.launch {
            try {
                val result = GitHubUpdates.check(BuildConfig.VERSION_NAME)
                mutableState.value = when (result) {
                    is UpdateResult.Available -> if (shouldOfferUpdate(requestedManually, result.version,
                            prefs.getString("postponed_version", null), prefs.getLong("postponed_until", 0), now)
                    ) AppUpdateState.Available(result) else AppUpdateState.Idle
                    UpdateResult.UpToDate -> messageIfManual(requestedManually, R.string.updates_up_to_date)
                    UpdateResult.NoPublicRelease -> messageIfManual(requestedManually, R.string.updates_no_release)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = messageIfManual(requestedManually, R.string.updates_failed)
            } finally {
                checking = false
            }
        }
    }

    fun postpone(version: String) {
        prefs.edit().putString("postponed_version", version)
            .putLong("postponed_until", System.currentTimeMillis() + postponeInterval).apply()
        dismiss()
    }

    fun download(release: UpdateResult.Available) {
        if (operation?.isActive == true) return
        mutableState.value = AppUpdateState.Downloading(0)
        operation = viewModelScope.launch {
            val directory = File(getApplication<Application>().cacheDir, "updates")
            val partial = File(directory, "download.partial.apk")
            val apk = File(directory, "SkillApp.apk")
            try {
                withContext(Dispatchers.IO) {
                    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create update cache")
                    GitHubUpdates.download(release, partial) { mutableState.value = AppUpdateState.Downloading(it) }
                    verifyArchive(partial, release.version)
                    if (apk.exists() && !apk.delete()) throw IOException("Cannot replace cached update")
                    if (!partial.renameTo(apk)) throw IOException("Cannot move verified update")
                }
                mutableState.value = AppUpdateState.Ready(apk)
            } catch (error: CancellationException) {
                mutableState.value = AppUpdateState.Idle
                throw error
            } catch (_: Exception) {
                mutableState.value = AppUpdateState.Message(R.string.updates_download_failed)
            } finally {
                partial.delete()
            }
        }
    }

    fun cancelDownload() { operation?.cancel() }

    fun dismiss() { mutableState.value = AppUpdateState.Idle }

    private fun messageIfManual(manual: Boolean, @StringRes text: Int) =
        if (manual) AppUpdateState.Message(text) else AppUpdateState.Idle

    @Suppress("DEPRECATION")
    private fun verifyArchive(file: File, expectedVersion: String) {
        val application = getApplication<Application>()
        val manager = application.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES
        val installed = manager.getPackageInfo(application.packageName, flags)
        val candidate = manager.getPackageArchiveInfo(file.path, flags) ?: throw IOException("Invalid APK")
        if (candidate.packageName != installed.packageName || candidate.versionName != expectedVersion ||
            PackageInfoCompat.getLongVersionCode(candidate) <= PackageInfoCompat.getLongVersionCode(installed) ||
            candidate.signers().isEmpty() || candidate.signers() != installed.signers()
        ) throw IOException("APK does not match the installed app")
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.signers() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        signingInfo?.apkContentsSigners.orEmpty().toSet()
    } else signatures.orEmpty().toSet()
}
