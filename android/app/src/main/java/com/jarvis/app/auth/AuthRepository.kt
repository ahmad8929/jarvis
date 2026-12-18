package com.jarvis.app.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvis.app.network.api.JarvisApi
import com.jarvis.app.network.model.AuthUser
import com.jarvis.app.network.model.LoginRequest
import com.jarvis.app.network.model.LogoutRequest
import com.jarvis.app.network.model.RefreshTokenRequest
import com.jarvis.app.network.model.RegisterRequest
import com.jarvis.app.network.model.TokenPair
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

private const val PREFS_FILE      = "jarvis_auth"
private const val KEY_ACCESS_TOKEN  = "access_token"
private const val KEY_REFRESH_TOKEN = "refresh_token"
private const val KEY_USER_ID       = "user_id"
private const val KEY_USER_NAME     = "user_name"
private const val KEY_USER_EMAIL    = "user_email"

@Singleton
class AuthRepository @Inject constructor(
    private val api: JarvisApi,
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy { buildEncryptedPrefs() }

    private val _authState = MutableStateFlow(loadSavedAuthState())
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // ── Token access ──────────────────────────────────────────────────────────

    val accessToken: String? get() = prefs.getString(KEY_ACCESS_TOKEN, null)
    val refreshToken: String? get() = prefs.getString(KEY_REFRESH_TOKEN, null)
    val isLoggedIn: Boolean get() = accessToken != null

    // ── Auth operations ───────────────────────────────────────────────────────

    suspend fun register(name: String, email: String, password: String): Result<AuthUser> {
        return try {
            val response = api.register(RegisterRequest(name, email, password))
            Result.success(response.user)
        } catch (e: HttpException) {
            Result.failure(Exception(parseServerError(e) ?: "HTTP ${e.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(email: String, password: String): Result<AuthUser> {
        return try {
            val response = api.login(LoginRequest(email, password))
            saveSession(response.tokens, response.user)
            Result.success(response.user)
        } catch (e: HttpException) {
            Result.failure(Exception(parseServerError(e) ?: "HTTP ${e.code()}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseServerError(e: HttpException): String? {
        return try {
            val body = e.response()?.errorBody()?.string() ?: return null
            JSONObject(body).getString("error")
        } catch (_: Exception) { null }
    }

    suspend fun refresh(): Result<TokenPair> {
        val token = refreshToken ?: return Result.failure(Exception("not logged in"))
        return try {
            val response = api.refresh(RefreshTokenRequest(token))
            saveTokens(response.tokens)
            Result.success(response.tokens)
        } catch (e: Exception) {
            clearSession()
            Result.failure(e)
        }
    }

    suspend fun logout() {
        try {
            refreshToken?.let { api.logout(LogoutRequest(it)) }
        } catch (_: Exception) {}
        clearSession()
    }

    // ── Session management ────────────────────────────────────────────────────

    private fun saveSession(tokens: TokenPair, user: AuthUser) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN,  tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .putString(KEY_USER_ID,       user.id)
            .putString(KEY_USER_NAME,     user.name)
            .putString(KEY_USER_EMAIL,    user.email)
            .apply()
        _authState.value = AuthState.LoggedIn(user.id, user.name, user.email)
    }

    private fun saveTokens(tokens: TokenPair) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN,  tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .apply()
    }

    fun clearSession() {
        prefs.edit().clear().apply()
        _authState.value = AuthState.LoggedOut
    }

    private fun loadSavedAuthState(): AuthState {
        val id   = prefs.getString(KEY_USER_ID,    null) ?: return AuthState.LoggedOut
        val name = prefs.getString(KEY_USER_NAME,  null) ?: return AuthState.LoggedOut
        val email = prefs.getString(KEY_USER_EMAIL, null)
        return AuthState.LoggedIn(id, name, email)
    }

    private fun buildEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
}

sealed class AuthState {
    object LoggedOut : AuthState()
    data class LoggedIn(val userId: String, val name: String, val email: String?) : AuthState()
}
