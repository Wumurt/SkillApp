package com.theskillapp.skillapp.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.theskillapp.skillapp.R
import com.theskillapp.skillapp.model.Theme
import com.theskillapp.skillapp.shared.Dimension.Companion.dp
import com.theskillapp.skillapp.shared.dialog.showSnackbar
import com.theskillapp.skillapp.shared.extensions.navigateAnimated
import com.theskillapp.skillapp.shared.extensions.setTheme
import com.theskillapp.skillapp.shared.fragment.showTimePicker
import com.theskillapp.skillapp.shared.settings.DayStartTimeSummaryProvider
import com.theskillapp.skillapp.shared.settings.TimePickerPreference
import dagger.hilt.android.AndroidEntryPoint
import com.mikepenz.aboutlibraries.LibsBuilder
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.theskillapp.skillapp.BuildConfig
import com.theskillapp.skillapp.ui.intro.FirstRunIntro
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SettingsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.settings, rootKey)

        findPreference<ListPreference>("theme")!!.setOnPreferenceChangeListener { _, newValue ->
            setTheme(Theme.valueOf(newValue as String))
            true
        }

        requireNotNull(findPreference<Preference>("version")).apply {
            summary = BuildConfig.VERSION_NAME
            setOnPreferenceClickListener {
                checkForUpdates(this)
                true
            }
        }

        setOnPreferenceClickedListener("local_backup", failIfPreferenceNotFound = true) {
            findNavController().navigateAnimated(R.id.shared_storage_backup_fragment_dest)
        }

        setOnPreferenceClickedListener("google_drive_sync", failIfPreferenceNotFound = true) {
            findNavController().navigateAnimated(R.id.google_drive_sync_fragment_dest)
        }

        findPreference<Preference>("day_start_time")!!.summaryProvider = DayStartTimeSummaryProvider()

        setOnPreferenceClickedListener("introduction") {
            FirstRunIntro.show(requireActivity())
        }

        setOnPreferenceClickedListener("source_code") {
            openUri(Intent.ACTION_VIEW, R.string.source_code_url, R.string.browser_not_found)
        }

        setOnPreferenceClickedListener("report_bug") {
            openUri(Intent.ACTION_SENDTO, R.string.report_bug_uri, R.string.mail_app_not_found)
        }

        setOnPreferenceClickedListener("privacy_policy") {
            openUri(Intent.ACTION_VIEW, R.string.privacy_policy_url, R.string.browser_not_found)
        }

        setOnPreferenceClickedListener("contact_developer") {
            openUri(Intent.ACTION_SENDTO, R.string.mail_dev_uri, R.string.mail_app_not_found)
        }

        setOnPreferenceClickedListener("oss_licences") { 
            LibsBuilder().start(requireContext())
        }
    }

    private fun checkForUpdates(preference: Preference) {
        preference.isEnabled = false
        preference.setSummary(R.string.updates_checking)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                when (val result = GitHubUpdates.check(BuildConfig.VERSION_NAME)) {
                    is UpdateResult.Available -> MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.updates_available)
                        .setMessage(getString(R.string.updates_available_version, result.version))
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.updates_open_release) { _, _ ->
                            openUri(Intent.ACTION_VIEW, Uri.parse(GitHubUpdates.releasesPage), R.string.browser_not_found)
                        }
                        .show()
                    UpdateResult.UpToDate -> showSnackbar(R.string.updates_up_to_date)
                    UpdateResult.NoPublicRelease -> showSnackbar(R.string.updates_no_release)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                showSnackbar(R.string.updates_failed)
            } finally {
                preference.summary = BuildConfig.VERSION_NAME
                preference.isEnabled = true
            }
        }
    }

    override fun onDisplayPreferenceDialog(preference: Preference) {
        if (preference !is TimePickerPreference) {
            return super.onDisplayPreferenceDialog(preference)
        }

        childFragmentManager.showTimePicker(
            requireContext(),
            R.string.select_day_start_time,
            preference.value,
        ) { time ->
            preference.value = time
        }
    }

    private fun openUri(action: String, uriResId: Int, errorMessageResId: Int) =
        openUri(action, Uri.parse(getString(uriResId)), errorMessageResId)

    private fun openUri(action: String, uri: Uri, errorMessageResId: Int) {
        try {
            startActivity(Intent(action, uri))
        } catch (e: Exception) {
            showSnackbar(errorMessageResId)
        }
    }

    private fun setOnPreferenceClickedListener(
        preferenceName: String,
        failIfPreferenceNotFound: Boolean = false,
        onClicked: () -> Unit,
    ) {
        val preference = findPreference<Preference>(preferenceName)

        if (failIfPreferenceNotFound) require(preference != null)

        findPreference<Preference>(preferenceName)?.setOnPreferenceClickListener {
            onClicked()
            true
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.setPadding(12.dp.toPx(requireContext()), 0, 0, 0)
    }
}
