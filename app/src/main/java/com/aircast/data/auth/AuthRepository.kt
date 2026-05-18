package com.aircast.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.aircast.app.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

sealed class AuthState {
    data object SignedOut : AuthState()
    data class SignedIn(
        val displayName: String,
        val email: String,
        val photoUrl: String?
    ) : AuthState()
}

@Singleton
class AuthRepository @Inject constructor(
    private val credentialManager: CredentialManager,
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val AUTH_NAME_KEY = stringPreferencesKey("auth_name")
        val AUTH_EMAIL_KEY = stringPreferencesKey("auth_email")
        val AUTH_PHOTO_KEY = stringPreferencesKey("auth_photo")
    }

    val authState: Flow<AuthState> = dataStore.data.map { prefs ->
        val email = prefs[AUTH_EMAIL_KEY]
        if (email != null) {
            AuthState.SignedIn(
                displayName = prefs[AUTH_NAME_KEY] ?: email,
                email = email,
                photoUrl = prefs[AUTH_PHOTO_KEY]
            )
        } else {
            AuthState.SignedOut
        }
    }

    suspend fun signIn(activityContext: Context): Result<Unit> {
        return try {
            val credential = trySignIn(activityContext, filterByAuthorizedAccounts = true)
                ?: trySignIn(activityContext, filterByAuthorizedAccounts = false)
                ?: return Result.failure(Exception("No credentials available"))

            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
            val displayName = googleIdToken.displayName ?: googleIdToken.id
            val email = googleIdToken.id
            val photoUrl = googleIdToken.profilePictureUri?.toString()

            dataStore.edit { prefs ->
                prefs[AUTH_NAME_KEY] = displayName
                prefs[AUTH_EMAIL_KEY] = email
                if (photoUrl != null) {
                    prefs[AUTH_PHOTO_KEY] = photoUrl
                } else {
                    prefs.remove(AUTH_PHOTO_KEY)
                }
            }
            Result.success(Unit)
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception("Sign-in cancelled"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun trySignIn(
        activityContext: Context,
        filterByAuthorizedAccounts: Boolean
    ): androidx.credentials.Credential? {
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(filterByAuthorizedAccounts)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(filterByAuthorizedAccounts)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activityContext, request)
            result.credential
        } catch (e: NoCredentialException) {
            null
        }
    }

    suspend fun signOut() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // clearCredentialState can throw if there's nothing to clear — ignore
        }
        dataStore.edit { prefs ->
            prefs.remove(AUTH_NAME_KEY)
            prefs.remove(AUTH_EMAIL_KEY)
            prefs.remove(AUTH_PHOTO_KEY)
        }
    }
}
