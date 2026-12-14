package com.theskillapp.skillapp.ui.sync

import android.accounts.AccountManager
import android.app.Activity
import android.os.Bundle
import android.view.View
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.shared.Dimension.Companion.dp
import com.theskillapp.skillapp.shared.dialog.showSnackbar
import com.theskillapp.skillapp.sync.DriveSelection
import com.theskillapp.skillapp.sync.DriveSyncState
import com.theskillapp.skillapp.sync.DriveSyncStatus
import com.theskillapp.skillapp.sync.GoogleDriveAccess
import com.theskillapp.skillapp.sync.GoogleDriveSync
import com.theskillapp.skillapp.sync.SyncHistory
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.theskillapp.skillapp.shared.time.displayDateTime
import java.time.ZoneId
import javax.inject.Inject

@AndroidEntryPoint
class GoogleDriveSyncFragment : PreferenceFragmentCompat() {
    @Inject internal lateinit var driveSync: GoogleDriveSync
    @Inject internal lateinit var access: GoogleDriveAccess

    private var pendingAccount: String? = null
    private var pendingSelection: DriveSelection? = null
    private var pickingAccount = false
    private var awaitingConsent = false

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pickingAccount = false
        val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (result.resultCode == Activity.RESULT_OK && !email.isNullOrBlank()) authorize(email)
        else render(driveSync.state.value)
    }

    private val consent = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        try {
            val data = result.data
            if (result.resultCode == Activity.RESULT_OK && data != null) {
                finishAuthorization(access.consentResult(data))
            } else {
                clearAuthorization()
            }
        } catch (_: Exception) {
            authorizationFailed()
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.google_drive_sync, rootKey)
        pickingAccount = savedInstanceState?.getBoolean("picking_account") ?: false
        pendingAccount = savedInstanceState?.getString("pending_account")
        awaitingConsent = pendingAccount != null
        val fingerprint = savedInstanceState?.getString("selection_fingerprint")
        if (savedInstanceState != null && fingerprint != null) {
            pendingSelection = DriveSelection(
                fingerprint,
                savedInstanceState.getStringArrayList("selection_heads").orEmpty().toSet(),
                savedInstanceState.getString("selection_revision"),
            )
        }
        preference("drive_account").setOnPreferenceClickListener {
            pickAccount()
            true
        }
        preference("drive_sync_now").setOnPreferenceClickListener {
            driveSync.state.value.account?.let { authorize(it) }
            true
        }
        preference("drive_versions").setOnPreferenceClickListener {
            driveSync.state.value.history?.let(::showVersions)
            true
        }
        preference("drive_disconnect").setOnPreferenceClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.drive_disconnect)
                .setMessage(R.string.drive_disconnect_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.drive_disconnect) { _, _ ->
                    lifecycleScope.launch { driveSync.disconnect() }
                }
                .show()
            true
        }
        render(driveSync.state.value)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.setPadding(12.dp.toPx(requireContext()), 0, 0, 0)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                driveSync.state.collect(::render)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("picking_account", pickingAccount)
        if (awaitingConsent) {
            outState.putString("pending_account", pendingAccount)
            pendingSelection?.let {
                outState.putString("selection_fingerprint", it.localFingerprint)
                outState.putStringArrayList("selection_heads", ArrayList(it.headIds))
                outState.putString("selection_revision", it.revisionId)
            }
        }
    }

    private fun pickAccount() {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(requireContext()) != ConnectionResult.SUCCESS) {
            showSnackbar(R.string.drive_play_services_required)
            return
        }
        try {
            pickingAccount = true
            render(driveSync.state.value)
            picker.launch(access.chooseAccount())
        } catch (_: Exception) {
            pickingAccount = false
            authorizationFailed()
        }
    }

    private fun authorize(email: String, selection: DriveSelection? = null) {
        pendingAccount = email
        pendingSelection = selection
        render(driveSync.state.value)
        lifecycleScope.launch {
            try {
                val result = access.authorize(email)
                val resolution = result.pendingIntent
                if (result.hasResolution() && resolution != null) {
                    awaitingConsent = true
                    consent.launch(IntentSenderRequest.Builder(resolution).build())
                } else {
                    finishAuthorization(result)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                authorizationFailed()
            }
        }
    }

    private fun finishAuthorization(result: AuthorizationResult) {
        val email = pendingAccount
        val selection = pendingSelection
        val token = result.accessToken?.takeUnless { result.hasResolution() || it.isBlank() }
        if (email == null || token == null) {
            authorizationFailed()
            return
        }
        clearAuthorization()
        lifecycleScope.launch { driveSync.run(email, token, selection) }
    }

    private fun clearAuthorization() {
        pendingAccount = null
        pendingSelection = null
        awaitingConsent = false
        render(driveSync.state.value)
    }

    private fun authorizationFailed() {
        clearAuthorization()
        view?.showSnackbar(R.string.drive_authorization_failed)
    }

    private fun showVersions(history: SyncHistory) {
        val email = driveSync.state.value.account ?: return
        val display = requireContext().displayDateTime
        val revisions = history.revisions
        val labels = listOf(getString(R.string.drive_device_version)) + revisions.map { revision ->
            val date = display.dateTime(revision.createdAt.atZone(ZoneId.systemDefault()).toLocalDateTime())
            val label = if (revision.id in history.headIds) R.string.drive_current_version else R.string.drive_saved_version
            getString(label, date)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.drive_versions)
            .setItems(labels.toTypedArray()) { _, index ->
                val id = revisions.getOrNull(index - 1)?.id
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(labels[index])
                    .setMessage(R.string.drive_choose_version_message)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.drive_use_version) { _, _ ->
                        authorize(email, DriveSelection(history.localFingerprint, history.headIds, id))
                    }
                    .show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun render(state: DriveSyncState) {
        val attached = state.account != null
        val busy = pickingAccount || pendingAccount != null || state.status == DriveSyncStatus.Working
        preference("drive_account").apply {
            setTitle(if (attached) R.string.drive_account else R.string.drive_connect)
            summary = state.account ?: getString(R.string.drive_connect_summary)
            isSelectable = !attached
            isEnabled = !busy
        }
        preference("drive_status").apply {
            isVisible = attached
            setSummary(if (pendingAccount != null) R.string.drive_working else state.status.text())
        }
        preference("drive_sync_now").apply {
            isVisible = attached
            isEnabled = !busy
        }
        preference("drive_versions").apply {
            isVisible = attached && state.history?.revisions?.isNotEmpty() == true
            isEnabled = !busy
        }
        preference("drive_disconnect").apply {
            isVisible = attached
            isEnabled = !busy
        }
    }

    private fun preference(key: String) = requireNotNull(findPreference<Preference>(key))

    private fun DriveSyncStatus.text() = when (this) {
        DriveSyncStatus.Idle -> R.string.drive_connected
        DriveSyncStatus.Working -> R.string.drive_working
        DriveSyncStatus.Synced -> R.string.drive_synced
        DriveSyncStatus.Conflict -> R.string.drive_conflict
        DriveSyncStatus.LocalChanged -> R.string.drive_local_changed
        DriveSyncStatus.ActiveTimer -> R.string.drive_active_timer
        DriveSyncStatus.RemoteChanged -> R.string.drive_remote_changed
        DriveSyncStatus.NeedsAuthorization -> R.string.drive_authorization_failed
        DriveSyncStatus.Failed -> R.string.drive_sync_failed
    }
}
