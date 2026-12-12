package com.theskillapp.skillapp.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.AccountPicker
import com.google.android.gms.common.api.Scope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

internal class GoogleDriveAccess @Inject constructor(@ApplicationContext context: Context) {
    private val client by lazy { Identity.getAuthorizationClient(context) }

    fun chooseAccount(): Intent = AccountPicker.newChooseAccountIntent(
        AccountPicker.AccountChooserOptions.Builder()
            .setAllowableAccountsTypes(listOf(GOOGLE_ACCOUNT))
            .setAlwaysShowAccountPicker(true)
            .build(),
    )

    suspend fun authorize(email: String): AuthorizationResult = client.authorize(
        AuthorizationRequest.builder()
            .setAccount(Account(email, GOOGLE_ACCOUNT))
            .setRequestedScopes(listOf(Scope(DRIVE_APP_DATA_SCOPE)))
            .build(),
    ).await()

    fun consentResult(data: Intent): AuthorizationResult = client.getAuthorizationResultFromIntent(data)

    suspend fun clearToken(token: String) {
        client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
    }

    companion object {
        const val GOOGLE_ACCOUNT = "com.google"
    }
}
