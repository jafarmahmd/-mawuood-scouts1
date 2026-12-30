package com.example.data.repository

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Failed(val message: String) : DriveAuthOutcome()
}

/**
 * Manages short-lived OAuth access tokens for Google Drive using Google Identity Services
 * AuthorizationClient with the least-privilege `drive.file` scope.
 * Tokens are kept in memory only and never persisted in preferences or source code.
 */
object DriveAuthHelper {
    @Volatile
    private var cachedToken: String? = null

    fun currentCachedToken(): String? = cachedToken

    fun clearCache() {
        cachedToken = null
    }

    fun cacheToken(token: String) {
        if (token.isNotBlank()) cachedToken = token
    }

    suspend fun requestAccess(context: Context): DriveAuthOutcome {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(context).authorize(request).await()
            if (result.hasResolution()) {
                val pending = result.pendingIntent
                    ?: return DriveAuthOutcome.Failed("تعذّر فتح نافذة موافقة Google Drive.")
                DriveAuthOutcome.NeedsConsent(pending)
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthOutcome.Failed("لم يرجع Google رمز وصول صالح لخدمة Drive.")
                } else {
                    cachedToken = token
                    DriveAuthOutcome.Authorized(token)
                }
            }
        } catch (e: Exception) {
            DriveAuthOutcome.Failed(e.localizedMessage ?: "تعذّر التفويض للوصول إلى Google Drive.")
        }
    }

    fun parseConsentResult(context: Context, data: Intent?): DriveAuthOutcome {
        return try {
            val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                DriveAuthOutcome.Failed("لم تكتمل صلاحية Google Drive.")
            } else {
                cachedToken = token
                DriveAuthOutcome.Authorized(token)
            }
        } catch (e: Exception) {
            DriveAuthOutcome.Failed(e.localizedMessage ?: "تم إلغاء ربط Google Drive أو تعذّر إكماله.")
        }
    }
}
