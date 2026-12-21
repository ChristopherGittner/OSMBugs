package org.gittner.osmbugs.data

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ClientSecretBasic
import net.openid.appauth.ResponseTypeValues
import timber.log.Timber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Handles the OAuth 2 login at openstreetmap.org, which is needed to change notes */
class OsmLogin(context: Context, private val store: SettingsStore) {
    private val service = AuthorizationService(context)

    private val configuration = AuthorizationServiceConfiguration(AUTHORIZE_URL.toUri(), TOKEN_URL.toUri())

    private val mLoggedIn = MutableStateFlow(token != null)
    val loggedIn: StateFlow<Boolean> = mLoggedIn.asStateFlow()

    /** OpenStreetMap tokens do not expire */
    val token: String?
        get() = store.login?.let {
            runCatching { AuthState.jsonDeserialize(it).accessToken }
                .onFailure { error -> Timber.w(error, "The stored login cannot be read") }
                .getOrNull()
        }

    /** Opens the login page in a browser */
    fun createIntent(): Intent = service.getAuthorizationRequestIntent(
        AuthorizationRequest.Builder(configuration, CLIENT_ID, ResponseTypeValues.CODE, CALLBACK_URL.toUri())
            .setScope("write_notes")
            .build()
    )

    /**
     * Finishes the login with the answer of the browser
     * @return false when the user cancelled the login
     */
    suspend fun complete(data: Intent?): Boolean {
        if (data == null) return false

        val error = AuthorizationException.fromIntent(data)
        if (error == AuthorizationException.GeneralErrors.USER_CANCELED_AUTH_FLOW) return false

        val response = AuthorizationResponse.fromIntent(data) ?: throw error ?: IllegalStateException("No response")
        val state = AuthState(response, error)

        suspendCancellableCoroutine { continuation ->
            service.performTokenRequest(
                response.createTokenExchangeRequest(),
                ClientSecretBasic(CLIENT_SECRET)
            ) { tokenResponse, tokenError ->
                state.update(tokenResponse, tokenError)
                if (tokenResponse != null) {
                    continuation.resume(Unit)
                } else {
                    continuation.resumeWithException(tokenError ?: IllegalStateException("No token"))
                }
            }
        }

        store.login = state.jsonSerializeString()
        mLoggedIn.value = true
        return true
    }

    fun logout() {
        store.login = null
        mLoggedIn.value = false
    }

    private companion object {
        const val AUTHORIZE_URL = "https://www.openstreetmap.org/oauth2/authorize"
        const val TOKEN_URL = "https://www.openstreetmap.org/oauth2/token"

        const val CALLBACK_URL = "osmbugs://org.gittner.osmbugs/auth"

        const val CLIENT_ID = "PJqrMYJtFFQ0Al3KDySlyZxcUIc7_xnavtcWzH7QdNs"
        const val CLIENT_SECRET = "TF5Dt0tj3-CNDeelwjKsdVEO9KIREd8IUJ7QzH1m6aw"
    }
}
