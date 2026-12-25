package com.example.data.repository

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
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    allowDeviceAccountPicker: Boolean = true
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
    val authorizedOnlyOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val authorizedOnlyRequest = GetCredentialRequest.Builder()
        .addCredentialOption(authorizedOnlyOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, authorizedOnlyRequest).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
                return@launch
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            if (!allowDeviceAccountPicker) {
                onUnauthenticated()
                return@launch
            }
            // Fall through to show all Google accounts already on the device (in-app One Tap sheet).
        } catch (_: Exception) {
            onUnauthenticated()
            return@launch
        }

        if (!allowDeviceAccountPicker) {
            onUnauthenticated()
            return@launch
        }

        try {
            val allAccountsOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val allAccountsRequest = GetCredentialRequest.Builder()
                .addCredentialOption(allAccountsOption)
                .build()
            val cred = credentialManager.getCredential(activity, allAccountsRequest).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

private suspend fun completeGoogleCredentialSignIn(
    credentialManager: CredentialManager,
    idToken: String,
    normalizedExpected: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    val signedInEmail = authResult.user?.email?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    if (normalizedExpected != null && signedInEmail != normalizedExpected) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
            } finally {
                Firebase.auth.signOut()
            }
        }
        onAuthError("الحساب المختار ($signedInEmail) لا يطابق البريد المُدخل ($normalizedExpected). يرجى اختيار الحساب الصحيح.")
        return
    }
    onAuthSuccess()
}

private fun isSignatureOrConfigError(message: String?): Boolean {
    val msg = message?.lowercase(java.util.Locale.ROOT).orEmpty()
    return msg.contains("developer_error") ||
        msg.contains("reauth failed") ||
        msg.contains("28444") ||
        msg.contains("10:") ||
        msg.contains("sha") ||
        msg.contains("unregistered") ||
        msg.contains("caller is not allowed") ||
        msg.contains("client_id")
}

private fun friendlyAuthError(e: Exception): String {
    val raw = e.localizedMessage.orEmpty()
    return when {
        isSignatureOrConfigError(raw) ->
            "تعذّر تسجيل الدخول عبر Google بسبب عدم تطابق بصمة توقيع التطبيق (SHA-1) مع إعدادات Firebase. استخدم النسخة الموقّعة من AI Studio أو أضف بصمة SHA-1 في Firebase Console."
        raw.contains("network", ignoreCase = true) ->
            "تعذّر الاتصال بخدمات Google. تحقق من اتصال الإنترنت وحاول مرة أخرى."
        raw.isNotBlank() ->
            "فشل تسجيل الدخول بحساب Google: $raw"
        else ->
            "فشل تسجيل الدخول بحساب Google"
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    expectedEmail: String? = null
) {
    val activity = context.findActivity() ?: run {
        onAuthError("تعذّر فتح نافذة تسجيل الدخول من هذا السياق")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("إعداد تسجيل الدخول بحساب Google غير متوفر")
        return
    }
    val normalizedExpected = expectedEmail?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf { it.isNotBlank() }
    scope.launch {
        // For pre-authorized email flow, prefer the in-app One Tap account sheet first (no page redirect).
        if (normalizedExpected != null) {
            try {
                val oneTapOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val oneTapRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(oneTapOption)
                    .build()
                val cred = credentialManager.getCredential(activity, oneTapRequest).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    completeGoogleCredentialSignIn(credentialManager, token, normalizedExpected, onAuthSuccess, onAuthError)
                    return@launch
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google One Tap sheet cancelled or dismissed: ${e.message}", e)
                if (isSignatureOrConfigError(e.message)) {
                    onAuthError(friendlyAuthError(e))
                } else {
                    onAuthCancelled()
                }
                return@launch
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "One Tap unavailable, falling back to Sign-In with Google dialog: ${e.message}")
            }
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                completeGoogleCredentialSignIn(credentialManager, token, normalizedExpected, onAuthSuccess, onAuthError)
            } else {
                onAuthError("نوع بيانات الاعتماد غير متوقع")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            if (isSignatureOrConfigError(e.message)) {
                onAuthError(friendlyAuthError(e))
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(friendlyAuthError(e))
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
