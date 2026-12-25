package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun isEmailPasswordUser(): Boolean {
    val user = Firebase.auth.currentUser ?: return false
    return user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
}

/**
 * Returns true when the signed-in user created an email/password account that still needs
 * email verification. Google Sign-In accounts are already verified by Google and never gated.
 */
fun needsEmailVerification(user: FirebaseUser): Boolean {
    if (user.isEmailVerified) return false
    if (user.email.isNullOrBlank()) return false
    val isGoogle = user.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
    if (isGoogle) return false
    val isEmailPassword = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
    return isEmailPassword
}

suspend fun sendVerificationEmailLink(): Result<Unit> {
    val user = Firebase.auth.currentUser
        ?: return Result.failure(IllegalStateException("Please sign in again."))
    return try {
        user.sendEmailVerification().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Verification link", e)
        Result.failure(IllegalStateException(friendlyAuthError(e)))
    }
}

suspend fun reloadAndCheckEmailVerified(): Result<Boolean> {
    val user = Firebase.auth.currentUser
        ?: return Result.failure(IllegalStateException("Please sign in again."))
    return try {
        user.reload().await()
        Result.success(Firebase.auth.currentUser?.isEmailVerified == true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Reload user", e)
        Result.failure(IllegalStateException(friendlyAuthError(e)))
    }
}

private fun isExpectedUserAuthError(e: Exception): Boolean = when (e) {
    is FirebaseAuthInvalidCredentialsException,
    is FirebaseAuthInvalidUserException,
    is FirebaseAuthWeakPasswordException,
    is FirebaseAuthUserCollisionException,
    -> true
    is FirebaseAuthException -> e.errorCode in setOf(
        "ERROR_INVALID_EMAIL",
        "ERROR_TOO_MANY_REQUESTS",
        "ERROR_REQUIRES_RECENT_LOGIN",
    )
    else -> false
}

private fun logAuthFailure(action: String, e: Exception) {
    if (isExpectedUserAuthError(e)) {
        Log.w(TAG, "$action rejected: ${e.message}")
    } else {
        Log.e(TAG, "$action failed", e)
    }
}

private fun friendlyAuthError(
    e: Exception,
    isSignIn: Boolean = false,
    isPasswordChange: Boolean = false,
): String {
    return when (e) {
        is FirebaseAuthWeakPasswordException -> "Password needs at least 6 characters."
        is FirebaseAuthInvalidCredentialsException -> when {
            isPasswordChange -> "Your current password is incorrect. Please check and try again."
            isSignIn -> "Incorrect email or password. If you signed up with Google, use Continue with Google instead — or tap Create an account / Forgot password."
            else -> "Please check your email and password and try again."
        }
        is FirebaseAuthInvalidUserException -> "No account found with that email."
        is FirebaseAuthUserCollisionException -> "An account with this email already exists. Try signing in instead."
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" -> "Email/password sign-in isn't enabled yet in Firebase Console."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
            "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
            "ERROR_REQUIRES_RECENT_LOGIN" -> "Please sign out and sign back in, then try again."
            else -> e.localizedMessage ?: "Something went wrong. Please try again."
        }
        else -> e.localizedMessage ?: "Something went wrong. Please try again."
    }
}

suspend fun signInWithEmail(email: String, password: String): Result<Unit> {
    return try {
        Firebase.auth.signInWithEmailAndPassword(email.trim(), password).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Email sign-in", e)
        Result.failure(IllegalStateException(friendlyAuthError(e, isSignIn = true)))
    }
}

suspend fun signUpWithEmail(email: String, password: String, nickname: String): Result<Unit> {
    return try {
        val result = Firebase.auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val safeNick = cleanNickname(nickname)
        if (safeNick.isNotBlank() && result.user != null) {
            try {
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .setDisplayName(safeNick)
                    .build()
                result.user!!.updateProfile(profileUpdate).await()
            } catch (e: Exception) {
                Log.w(TAG, "Could not set initial nickname on auth profile", e)
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Email sign-up", e)
        Result.failure(IllegalStateException(friendlyAuthError(e)))
    }
}

suspend fun sendPasswordReset(email: String): Result<Unit> {
    return try {
        Firebase.auth.sendPasswordResetEmail(email.trim()).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Password reset", e)
        Result.failure(IllegalStateException(friendlyAuthError(e)))
    }
}

suspend fun requestEmailChange(newEmail: String): Result<Unit> {
    val user = Firebase.auth.currentUser
        ?: return Result.failure(IllegalStateException("Please sign in again."))
    return try {
        user.verifyBeforeUpdateEmail(newEmail.trim()).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Email change", e)
        Result.failure(IllegalStateException(friendlyAuthError(e)))
    }
}

suspend fun changeUserPassword(currentPassword: String, newPassword: String): Result<Unit> {
    val user = Firebase.auth.currentUser
        ?: return Result.failure(IllegalStateException("Please sign in again."))
    val email = user.email
        ?: return Result.failure(IllegalStateException("No email linked to this account."))
    return try {
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(credential).await()
        user.updatePassword(newPassword).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logAuthFailure("Password change", e)
        Result.failure(IllegalStateException(friendlyAuthError(e, isPasswordChange = true)))
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            onUnauthenticated()
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope,
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available: ${e.message}", e)
            onAuthError("No Google account found on this device. You can sign in with email instead.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Something went wrong. Please try again.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching {
                    com.example.notifications.NudgeScheduler.syncFcmTopics(
                        signedIn = false,
                        trendsEnabled = false,
                    )
                }
                ImageUtils.clearCache()
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
