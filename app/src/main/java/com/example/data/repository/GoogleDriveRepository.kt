package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.AccountStatus
import com.example.data.model.AuthorizedEmail
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAILS
import com.example.data.model.EmailAuthUtils
import com.example.data.model.ScoutGroup
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveGroupFolders(
    val groupId: String,
    val groupFolderId: String,
    val mediaFolderId: String,
    val fundFolderId: String
)

data class DriveAssociationFolders(
    val rootFolderId: String,
    val backupFolderId: String,
    val groups: Map<String, DriveGroupFolders>
)

data class DriveUploadedFile(
    val id: String,
    val name: String,
    val webViewLink: String,
    val directViewUrl: String
)

data class DriveSyncSummary(
    val foldersReady: Int,
    val permissionsGranted: Int,
    val permissionsRevoked: Int
)

/**
 * Pure permission calculation enforcing the exact association rules:
 * - Backup folder: GENERAL_SUPERVISOR only.
 * - Group media & general reports folder: GENERAL_SUPERVISOR, CATEGORY_LEADER,
 *   plus GROUP_LEADER and GROUP_ADMIN of that group only.
 * - Group financial fund reports folder: GENERAL_SUPERVISOR, CATEGORY_LEADER,
 *   plus GROUP_LEADER of that group only (GROUP_ADMIN strictly excluded).
 */
object DrivePermissionPlanner {
    fun backupEmails(
        users: List<UserAccount>,
        authorizedEmails: List<AuthorizedEmail>,
        ownerEmail: String
    ): Set<String> {
        val owner = EmailAuthUtils.normalize(ownerEmail)
        val result = linkedSetOf<String>()
        BOOTSTRAPPED_ADMIN_EMAILS.forEach { result.add(EmailAuthUtils.normalize(it)) }
        users.filter {
            it.parsedStatus == AccountStatus.APPROVED &&
                it.parsedRole == UserRole.GENERAL_SUPERVISOR
        }.forEach { result.add(EmailAuthUtils.normalize(it.email)) }
        authorizedEmails.filter {
            it.parsedRole == UserRole.GENERAL_SUPERVISOR
        }.forEach { result.add(EmailAuthUtils.normalize(it.email)) }
        return result.filter { EmailAuthUtils.isValid(it) && it != owner }.toSet()
    }

    fun groupMediaEmails(
        groupId: String,
        users: List<UserAccount>,
        authorizedEmails: List<AuthorizedEmail>,
        ownerEmail: String
    ): Set<String> {
        val owner = EmailAuthUtils.normalize(ownerEmail)
        val result = linkedSetOf<String>()
        BOOTSTRAPPED_ADMIN_EMAILS.forEach { result.add(EmailAuthUtils.normalize(it)) }
        users.filter { u ->
            u.parsedStatus == AccountStatus.APPROVED && (
                u.parsedRole.canViewAllGroups ||
                    ((u.parsedRole == UserRole.GROUP_LEADER || u.parsedRole == UserRole.GROUP_ADMIN) && u.groupId == groupId)
                )
        }.forEach { result.add(EmailAuthUtils.normalize(it.email)) }
        authorizedEmails.filter { ae ->
            ae.parsedRole.canViewAllGroups ||
                ((ae.parsedRole == UserRole.GROUP_LEADER || ae.parsedRole == UserRole.GROUP_ADMIN) && ae.groupId == groupId)
        }.forEach { result.add(EmailAuthUtils.normalize(it.email)) }
        return result.filter { EmailAuthUtils.isValid(it) && it != owner }.toSet()
    }

    fun groupFundEmails(
        groupId: String,
        users: List<UserAccount>,
        authorizedEmails: List<AuthorizedEmail>,
        ownerEmail: String
    ): Set<String> {
        val owner = EmailAuthUtils.normalize(ownerEmail)
        val result = linkedSetOf<String>()
        BOOTSTRAPPED_ADMIN_EMAILS.forEach { result.add(EmailAuthUtils.normalize(it)) }
        users.filter { u ->
            u.parsedStatus == AccountStatus.APPROVED && (
                u.parsedRole.canViewAllGroups ||
                    (u.parsedRole == UserRole.GROUP_LEADER && u.groupId == groupId)
                )
        }.forEach { result.add(EmailAuthUtils.normalize(it.email)) }
        authorizedEmails.filter { ae ->
            ae.parsedRole.canViewAllGroups ||
                (ae.parsedRole == UserRole.GROUP_LEADER && ae.groupId == groupId)
        }.forEach { result.add(EmailAuthUtils.normalize(it.email)) }
        return result.filter { EmailAuthUtils.isValid(it) && it != owner }.toSet()
    }
}

/**
 * Real Google Drive REST API v3 client using OkHttp and org.json.
 * Every call uses the caller's short-lived `drive.file` OAuth access token.
 */
object GoogleDriveRepository {
    private const val API_BASE = "https://www.googleapis.com/drive/v3"
    private const val UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3/files"
    private const val FOLDER_MIME = "application/vnd.google-apps.folder"
    private const val ROOT_FOLDER_NAME = "كشافة الموعود الإسلامية"
    private const val BACKUP_FOLDER_NAME = "النسخ الاحتياطية"
    private const val MEDIA_FOLDER_NAME = "صور الأنشطة والتقارير العامة"
    private const val FUND_FOLDER_NAME = "التقارير المالية للصندوق"

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    fun extractDriveFileId(rawUrl: String): String? {
        val clean = rawUrl.trim()
        if (!clean.contains("drive.google.com", ignoreCase = true)) return null
        val idParam = Regex("[?&]id=([a-zA-Z0-9_-]{10,})").find(clean)?.groupValues?.getOrNull(1)
        if (!idParam.isNullOrBlank()) return idParam
        val pathId = Regex("/file/d/([a-zA-Z0-9_-]{10,})").find(clean)?.groupValues?.getOrNull(1)
        return pathId
    }

    fun directViewUrl(fileId: String): String =
        "https://drive.google.com/uc?export=view&id=$fileId"

    fun openFolderInDrive(context: Context, folderId: String): Boolean {
        val clean = folderId.trim()
        if (clean.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/folders/$clean"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun ensureAssociationFolders(
        accessToken: String,
        groups: List<ScoutGroup>,
        existingRootId: String = "",
        existingBackupId: String = ""
    ): Result<DriveAssociationFolders> = withContext(Dispatchers.IO) {
        runCatching {
            val rootId = existingRootId.takeIf { it.isNotBlank() && folderExists(accessToken, it) }
                ?: findOrCreateFolder(accessToken, ROOT_FOLDER_NAME, null, "mawuood_root")

            val backupId = existingBackupId.takeIf { it.isNotBlank() && folderExists(accessToken, it) }
                ?: findOrCreateFolder(accessToken, BACKUP_FOLDER_NAME, rootId, "mawuood_backups")

            val groupMap = linkedMapOf<String, DriveGroupFolders>()
            groups.forEach { group ->
                val gid = group.groupId.ifBlank { group.id }
                if (gid.isBlank()) return@forEach
                val groupLabel = group.name.ifBlank { group.shortName.ifBlank { gid } }
                val gFolderId = group.driveFolderId.takeIf { it.isNotBlank() && folderExists(accessToken, it) }
                    ?: findOrCreateFolder(accessToken, groupLabel, rootId, "mawuood_grp_$gid")
                val mediaId = group.driveMediaFolderId.takeIf { it.isNotBlank() && folderExists(accessToken, it) }
                    ?: findOrCreateFolder(accessToken, MEDIA_FOLDER_NAME, gFolderId, "mawuood_media_$gid")
                val fundId = group.driveFundFolderId.takeIf { it.isNotBlank() && folderExists(accessToken, it) }
                    ?: findOrCreateFolder(accessToken, FUND_FOLDER_NAME, gFolderId, "mawuood_fund_$gid")

                groupMap[gid] = DriveGroupFolders(
                    groupId = gid,
                    groupFolderId = gFolderId,
                    mediaFolderId = mediaId,
                    fundFolderId = fundId
                )
            }

            DriveAssociationFolders(
                rootFolderId = rootId,
                backupFolderId = backupId,
                groups = groupMap
            )
        }
    }

    suspend fun syncAllPermissions(
        accessToken: String,
        folders: DriveAssociationFolders,
        users: List<UserAccount>,
        authorizedEmails: List<AuthorizedEmail>,
        ownerEmail: String
    ): Result<DriveSyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            var granted = 0
            var revoked = 0

            val backupTarget = DrivePermissionPlanner.backupEmails(users, authorizedEmails, ownerEmail)
            val (bg, br) = syncFolderPermissions(accessToken, folders.backupFolderId, backupTarget, ownerEmail, "writer")
            granted += bg
            revoked += br

            folders.groups.forEach { (groupId, gf) ->
                val mediaTarget = DrivePermissionPlanner.groupMediaEmails(groupId, users, authorizedEmails, ownerEmail)
                val (mg, mr) = syncFolderPermissions(accessToken, gf.mediaFolderId, mediaTarget, ownerEmail, "writer")
                granted += mg
                revoked += mr

                val fundTarget = DrivePermissionPlanner.groupFundEmails(groupId, users, authorizedEmails, ownerEmail)
                val (fg, fr) = syncFolderPermissions(accessToken, gf.fundFolderId, fundTarget, ownerEmail, "writer")
                granted += fg
                revoked += fr
            }

            DriveSyncSummary(
                foldersReady = folders.groups.size,
                permissionsGranted = granted,
                permissionsRevoked = revoked
            )
        }
    }

    suspend fun uploadFile(
        accessToken: String,
        file: File,
        mimeType: String,
        targetFolderId: String,
        displayName: String = file.name
    ): Result<DriveUploadedFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists()) { "الملف المطلوب رفعه غير موجود." }
            require(targetFolderId.isNotBlank()) { "مجلد Google Drive غير مهيّأ بعد." }

            val metadata = JSONObject().apply {
                put("name", displayName)
                put("parents", JSONArray().put(targetFolderId))
            }

            val body = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadata.toString().toRequestBody(JSON_MEDIA))
                .addPart(file.asRequestBody(mimeType.toMediaType()))
                .build()

            val request = Request.Builder()
                .url("$UPLOAD_BASE?uploadType=multipart&fields=id,name,webViewLink")
                .addHeader("Authorization", "Bearer $accessToken")
                .post(body)
                .build()

            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("فشل الرفع إلى Google Drive (${resp.code}): ${extractApiError(raw)}")
                }
                val json = JSONObject(raw)
                val id = json.getString("id")
                val name = json.optString("name", displayName)
                val webLink = json.optString("webViewLink", "https://drive.google.com/file/d/$id/view")
                DriveUploadedFile(
                    id = id,
                    name = name,
                    webViewLink = webLink,
                    directViewUrl = directViewUrl(id)
                )
            }
        }
    }

    fun downloadAuthorizedBytes(accessToken: String, fileId: String): ByteArray? {
        if (accessToken.isBlank() || fileId.isBlank()) return null
        return runCatching {
            val request = Request.Builder()
                .url("$API_BASE/files/$fileId?alt=media")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.bytes()
            }
        }.getOrNull()
    }

    private fun folderExists(accessToken: String, folderId: String): Boolean {
        val request = Request.Builder()
            .url("$API_BASE/files/$folderId?fields=id,trashed,mimeType")
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val json = JSONObject(resp.body?.string().orEmpty())
                !json.optBoolean("trashed", false) && json.optString("mimeType") == FOLDER_MIME
            }
        }.getOrDefault(false)
    }

    private fun findOrCreateFolder(
        accessToken: String,
        name: String,
        parentId: String?,
        appKey: String
    ): String {
        val queryParts = mutableListOf(
            "mimeType = '$FOLDER_MIME'",
            "trashed = false",
            "appProperties has { key='mawuoodKey' and value='${escapeQuery(appKey)}' }"
        )
        if (!parentId.isNullOrBlank()) {
            queryParts.add("'${escapeQuery(parentId)}' in parents")
        }
        val encodedQ = URLEncoder.encode(queryParts.joinToString(" and "), "UTF-8")
        val searchReq = Request.Builder()
            .url("$API_BASE/files?q=$encodedQ&fields=files(id,name)&pageSize=5")
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(searchReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files")
                if (files != null && files.length() > 0) {
                    return files.getJSONObject(0).getString("id")
                }
            }
        }

        val payload = JSONObject().apply {
            put("name", name)
            put("mimeType", FOLDER_MIME)
            put("appProperties", JSONObject().put("mawuoodKey", appKey))
            if (!parentId.isNullOrBlank()) {
                put("parents", JSONArray().put(parentId))
            }
        }
        val createReq = Request.Builder()
            .url("$API_BASE/files?fields=id")
            .addHeader("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        client.newCall(createReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("تعذّر إنشاء مجلد «$name» على Drive (${resp.code}): ${extractApiError(raw)}")
            }
            return JSONObject(raw).getString("id")
        }
    }

    private fun syncFolderPermissions(
        accessToken: String,
        folderId: String,
        targetEmails: Set<String>,
        ownerEmail: String,
        role: String
    ): Pair<Int, Int> {
        val ownerLower = EmailAuthUtils.normalize(ownerEmail)
        val listReq = Request.Builder()
            .url("$API_BASE/files/$folderId/permissions?fields=permissions(id,type,role,emailAddress)")
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()

        val existingByEmail = mutableMapOf<String, Pair<String, String>>() // email -> (permId, role)
        client.newCall(listReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("تعذّر قراءة صلاحيات مجلد Drive (${resp.code}): ${extractApiError(raw)}")
            }
            val arr = JSONObject(raw).optJSONArray("permissions") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                if (p.optString("type") != "user") continue
                val pRole = p.optString("role")
                val email = EmailAuthUtils.normalize(p.optString("emailAddress"))
                val permId = p.optString("id")
                if (email.isNotBlank() && permId.isNotBlank()) {
                    existingByEmail[email] = permId to pRole
                }
            }
        }

        var granted = 0
        var revoked = 0

        targetEmails.forEach { email ->
            val clean = EmailAuthUtils.normalize(email)
            if (clean.isBlank() || clean == ownerLower || clean in existingByEmail) return@forEach
            val body = JSONObject().apply {
                put("type", "user")
                put("role", role)
                put("emailAddress", clean)
            }
            val addReq = Request.Builder()
                .url("$API_BASE/files/$folderId/permissions?sendNotificationEmail=false")
                .addHeader("Authorization", "Bearer $accessToken")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(addReq).execute().use { resp ->
                if (resp.isSuccessful) granted++
            }
        }

        existingByEmail.forEach { (email, pair) ->
            val (permId, pRole) = pair
            if (pRole == "owner" || email == ownerLower || email in targetEmails) return@forEach
            val delReq = Request.Builder()
                .url("$API_BASE/files/$folderId/permissions/$permId")
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(delReq).execute().use { resp ->
                if (resp.isSuccessful) revoked++
            }
        }

        return granted to revoked
    }

    private fun escapeQuery(value: String): String =
        value.replace("\\", "\\\\").replace("'", "\\'")

    private fun extractApiError(raw: String): String {
        return runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").ifBlank { raw.take(160) }
    }
}
