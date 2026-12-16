package com.example.core

import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import com.example.BuildConfig
import io.appwrite.Client
import io.appwrite.ID
import io.appwrite.enums.OAuthProvider
import io.appwrite.exceptions.AppwriteException
import io.appwrite.services.Account
import io.appwrite.services.Databases
import io.appwrite.services.Realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class AppwriteAuthUser(
    val id: String,
    val email: String,
    val name: String,
    val emailVerification: Boolean
)

object AppwriteManager {
    private const val TAG = "AppwriteManager"
    private const val PLACEHOLDER_PROJECT = "YOUR_APPWRITE_PROJECT_ID"

    @Volatile
    private var clientInstance: Client? = null

    @Volatile
    private var accountInstance: Account? = null

    @Volatile
    private var databasesInstance: Databases? = null

    @Volatile
    private var realtimeInstance: Realtime? = null

    private val _authState = MutableStateFlow<AppwriteAuthUser?>(null)
    val authState: StateFlow<AppwriteAuthUser?> = _authState.asStateFlow()

    private val _sessionChecked = MutableStateFlow(false)
    val sessionChecked: StateFlow<Boolean> = _sessionChecked.asStateFlow()

    val endpoint: String
        get() = BuildConfig.APPWRITE_ENDPOINT.trim().ifBlank { "https://cloud.appwrite.io/v1" }

    val projectId: String
        get() = BuildConfig.APPWRITE_PROJECT_ID.trim()

    val databaseId: String
        get() = BuildConfig.APPWRITE_DATABASE_ID.trim().ifBlank { "uog_feedback_db" }

    val isConfigured: Boolean
        get() = projectId.isNotBlank() &&
            !projectId.equals(PLACEHOLDER_PROJECT, ignoreCase = true) &&
            !projectId.equals("your-appwrite-project-id", ignoreCase = true) &&
            (endpoint.startsWith("https://") || endpoint.startsWith("http://"))

    @Synchronized
    fun ensureInitialized(context: Context) {
        if (clientInstance != null) return
        val appContext = context.applicationContext
        val effectiveProject = projectId.ifBlank { PLACEHOLDER_PROJECT }
        val client = Client(appContext)
            .setEndpoint(endpoint)
            .setProject(effectiveProject)
        clientInstance = client
        accountInstance = Account(client)
        databasesInstance = Databases(client)
        realtimeInstance = Realtime(client)
    }

    fun account(context: Context? = null): Account {
        if (accountInstance == null && context != null) {
            ensureInitialized(context)
        }
        return checkNotNull(accountInstance) { "AppwriteManager must be initialized before use." }
    }

    fun databases(context: Context? = null): Databases {
        if (databasesInstance == null && context != null) {
            ensureInitialized(context)
        }
        return checkNotNull(databasesInstance) { "AppwriteManager must be initialized before use." }
    }

    fun realtime(context: Context? = null): Realtime {
        if (realtimeInstance == null && context != null) {
            ensureInitialized(context)
        }
        return checkNotNull(realtimeInstance) { "AppwriteManager must be initialized before use." }
    }

    suspend fun refreshSession(context: Context): AppwriteAuthUser? {
        ensureInitialized(context)
        if (!isConfigured) {
            _authState.value = null
            _sessionChecked.value = true
            return null
        }
        return withContext(Dispatchers.IO) {
            try {
                val user = account().get()
                val mapped = AppwriteAuthUser(
                    id = user.id,
                    email = user.email,
                    name = user.name,
                    emailVerification = user.emailVerification
                )
                _authState.value = mapped
                _sessionChecked.value = true
                mapped
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppwriteException) {
                if (e.code == 401 || e.type == "general_unauthorized_scope" || e.type == "user_unauthorized") {
                    _authState.value = null
                } else {
                    Log.w(TAG, "Appwrite session check failed (${e.code} / ${e.type}): ${e.message}")
                }
                _sessionChecked.value = true
                _authState.value
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error checking Appwrite session", e)
                _sessionChecked.value = true
                _authState.value
            }
        }
    }

    suspend fun signInWithEmail(
        context: Context,
        email: String,
        password: String
    ): Result<AppwriteAuthUser> {
        ensureInitialized(context)
        if (!isConfigured) {
            return Result.failure(IllegalStateException(missingConfigMessage()))
        }
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 8) {
            return Result.failure(IllegalArgumentException("Password must be at least 8 characters."))
        }
        return withContext(Dispatchers.IO) {
            try {
                // Clear stale active session if one exists on device before creating a new session
                runCatching { account().deleteSession("current") }
                account().createEmailPasswordSession(
                    email = cleanEmail,
                    password = password
                )
                val user = account().get()
                val mapped = AppwriteAuthUser(
                    id = user.id,
                    email = user.email,
                    name = user.name,
                    emailVerification = user.emailVerification
                )
                _authState.value = mapped
                _sessionChecked.value = true
                Result.success(mapped)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Email sign-in failed", e)
                Result.failure(Exception(formatError(e), e))
            }
        }
    }

    suspend fun registerWithEmail(
        context: Context,
        fullName: String,
        email: String,
        password: String
    ): Result<AppwriteAuthUser> {
        ensureInitialized(context)
        if (!isConfigured) {
            return Result.failure(IllegalStateException(missingConfigMessage()))
        }
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Full name must be at least 2 characters."))
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 8) {
            return Result.failure(IllegalArgumentException("Password must be at least 8 characters."))
        }
        return withContext(Dispatchers.IO) {
            try {
                account().create(
                    userId = ID.unique(),
                    email = cleanEmail,
                    password = password,
                    name = cleanName
                )
                runCatching { account().deleteSession("current") }
                account().createEmailPasswordSession(
                    email = cleanEmail,
                    password = password
                )
                val user = account().get()
                val mapped = AppwriteAuthUser(
                    id = user.id,
                    email = user.email,
                    name = user.name,
                    emailVerification = user.emailVerification
                )
                _authState.value = mapped
                _sessionChecked.value = true
                Result.success(mapped)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Email registration failed", e)
                Result.failure(Exception(formatError(e), e))
            }
        }
    }

    suspend fun signInWithGoogle(activity: ComponentActivity): Result<AppwriteAuthUser> {
        ensureInitialized(activity)
        if (!isConfigured) {
            return Result.failure(IllegalStateException(missingConfigMessage()))
        }
        return try {
            account().createOAuth2Session(
                activity = activity,
                provider = OAuthProvider.GOOGLE
            )
            val user = withContext(Dispatchers.IO) { account().get() }
            val mapped = AppwriteAuthUser(
                id = user.id,
                email = user.email,
                name = user.name,
                emailVerification = user.emailVerification
            )
            _authState.value = mapped
            _sessionChecked.value = true
            Result.success(mapped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google OAuth2 sign-in failed", e)
            Result.failure(Exception(formatError(e), e))
        }
    }

    suspend fun signOut(context: Context) {
        ensureInitialized(context)
        withContext(NonCancellable + Dispatchers.IO) {
            try {
                account().deleteSession("current")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete Appwrite session: ${e.message}")
            } finally {
                _authState.value = null
            }
        }
    }

    fun missingConfigMessage(): String =
        "Appwrite Project ID is not configured. Set APPWRITE_PROJECT_ID, APPWRITE_ENDPOINT, and APPWRITE_DATABASE_ID in AI Studio Secrets."

    fun formatError(error: Throwable): String {
        if (error is AppwriteException) {
            val type = error.type.orEmpty()
            return when {
                type == "user_invalid_credentials" -> "Invalid email or password."
                type == "user_already_exists" -> "An account with this email already exists. Try signing in instead."
                type == "user_blocked" -> "This account has been blocked by an administrator."
                type == "project_not_found" -> "Appwrite project not found. Check APPWRITE_PROJECT_ID in AI Studio Secrets."
                type == "database_not_found" -> "Appwrite database '${databaseId}' not found. Create it using appwrite.json."
                type == "collection_not_found" -> "Required Appwrite collection is missing. Provision collections from appwrite.json."
                error.code == 401 -> "Your Appwrite session expired or is unauthorized. Please sign in again."
                error.code == 403 -> "Permission denied by Appwrite for this resource."
                else -> error.message?.takeIf { it.isNotBlank() } ?: "Appwrite request failed (HTTP ${error.code})."
            }
        }
        return error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Appwrite operation failed."
    }
}
