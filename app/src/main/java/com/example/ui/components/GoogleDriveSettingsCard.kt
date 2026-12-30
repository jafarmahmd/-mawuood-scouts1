package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.AuthorizedEmail
import com.example.data.model.ScoutGroup
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.repository.DriveAssociationFolders
import com.example.data.repository.GoogleDriveRepository
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent
import kotlinx.coroutines.launch
import java.io.File

/**
 * Admin panel card for configuring and operating the secondary Google Drive cloud storage
 * used for heavy assets (activity photos, official PDF reports, and JSON backups).
 */
@Composable
fun GoogleDriveSettingsCard(
    user: UserAccount,
    activeGroup: ScoutGroup?,
    groups: List<ScoutGroup>,
    users: List<UserAccount>,
    authorizedEmails: List<AuthorizedEmail>,
    settings: AppSettings?,
    onSaveDriveConfig: (DriveAssociationFolders, String) -> Unit,
    onCreateBackupFile: () -> File?,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val driveAuth = rememberDriveAuthController(onMessage)
    val isSupervisor = user.parsedRole == UserRole.GENERAL_SUPERVISOR
    val isConfigured = settings?.driveEnabled == true && settings.driveRootFolderId.isNotBlank()
    val ownerEmail = settings?.driveOwnerEmail.orEmpty()
    val backupFolderId = settings?.driveBackupFolderId.orEmpty()
    val mediaFolderId = activeGroup?.driveMediaFolderId.orEmpty()
    val fundFolderId = activeGroup?.driveFundFolderId.orEmpty()

    var syncing by remember { mutableStateOf(false) }
    var uploadingBackup by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ScoutGreenPrimary.copy(alpha = if (isConfigured) 0.35f else 0.18f))
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                        contentDescription = "Google Drive",
                        tint = if (isConfigured) StatusPresent else ScoutGold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "التخزين السحابي — Google Drive",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(
                    text = if (isConfigured) "مرتبط" else "غير مهيّأ",
                    color = if (isConfigured) StatusPresent else StatusPending
                )
            }

            Text(
                text = "سحابة ثانية لحفظ الملفات الأثقل (صور الأنشطة، تقارير PDF الرسمية، والنسخ الاحتياطية JSON) مع بقاء قاعدة بيانات Firestore للبيانات الفورية.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        "صلاحيات المشاركة المعتمدة تلقائياً:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "• صور الأنشطة والتقارير العامة: المشرف العام، قائد الفئة، قائد الفرقة وإداري الفرقة (لفرقتهم فقط).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "• التقارير المالية للصندوق: المشرف العام، قائد الفئة، وقائد الفرقة فقط (بدون إداري الفرقة).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "• النسخ الاحتياطية (JSON): المشرف العام فقط.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ownerEmail.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "الحساب المالك للمجلد الرئيسي: $ownerEmail",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (isSupervisor) {
                Button(
                    enabled = !syncing && !uploadingBackup,
                    onClick = {
                        if (groups.isEmpty()) {
                            onMessage("انتظر لحظة حتى تكتمل مزامنة بيانات الفرق الخمسة.")
                            return@Button
                        }
                        driveAuth.requestToken { token ->
                            syncing = true
                            scope.launch {
                                val effectiveOwner = ownerEmail.ifBlank { user.email }
                                val foldersRes = GoogleDriveRepository.ensureAssociationFolders(
                                    accessToken = token,
                                    groups = groups,
                                    existingRootId = settings?.driveRootFolderId.orEmpty(),
                                    existingBackupId = backupFolderId
                                )
                                foldersRes.onSuccess { folders ->
                                    val permRes = GoogleDriveRepository.syncAllPermissions(
                                        accessToken = token,
                                        folders = folders,
                                        users = users,
                                        authorizedEmails = authorizedEmails,
                                        ownerEmail = effectiveOwner
                                    )
                                    onSaveDriveConfig(folders, effectiveOwner)
                                    permRes.onSuccess { summary ->
                                        onMessage(
                                            "تمت تهيئة ${summary.foldersReady} فرقة ومزامنة صلاحيات القادة (إضافة: ${summary.permissionsGranted} | سحب: ${summary.permissionsRevoked})."
                                        )
                                    }.onFailure { err ->
                                        onMessage("تم إنشاء المجلدات لكن تعذّر تحديث بعض الصلاحيات: ${err.localizedMessage}")
                                    }
                                }.onFailure { err ->
                                    onMessage(err.localizedMessage ?: "تعذّر تهيئة مجلدات Google Drive.")
                                }
                                syncing = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("drive_setup_sync_button")
                ) {
                    if (syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("جاري تهيئة المجلدات والصلاحيات...")
                    } else {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isConfigured) "مزامنة صلاحيات القادة على Drive"
                            else "ربط Google Drive وإنشاء مجلدات الفرق"
                        )
                    }
                }

                if (backupFolderId.isNotBlank()) {
                    OutlinedButton(
                        enabled = !syncing && !uploadingBackup,
                        onClick = {
                            val file = onCreateBackupFile()
                            if (file == null) {
                                onMessage("تعذّر إنشاء ملف النسخة الاحتياطية.")
                                return@OutlinedButton
                            }
                            driveAuth.requestToken { token ->
                                uploadingBackup = true
                                scope.launch {
                                    val res = GoogleDriveRepository.uploadFile(
                                        accessToken = token,
                                        file = file,
                                        mimeType = "application/json",
                                        targetFolderId = backupFolderId,
                                        displayName = file.name
                                    )
                                    uploadingBackup = false
                                    res.onSuccess { uploaded ->
                                        onMessage("تم رفع النسخة الاحتياطية إلى Google Drive: ${uploaded.name}")
                                    }.onFailure { err ->
                                        onMessage(err.localizedMessage ?: "تعذّر رفع النسخة الاحتياطية إلى Drive.")
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("drive_upload_backup_button")
                    ) {
                        if (uploadingBackup) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("جاري رفع النسخة الاحتياطية...")
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("رفع نسخة احتياطية JSON الآن إلى Drive")
                        }
                    }
                }
            }

            if (mediaFolderId.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        if (!GoogleDriveRepository.openFolderInDrive(context, mediaFolderId)) {
                            onMessage("تعذّر فتح مجلد Google Drive.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_drive_media_folder_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("فتح مجلد صور وتقارير الفرقة في Drive")
                }
            }

            if (fundFolderId.isNotBlank() && user.parsedRole.canManageFund) {
                OutlinedButton(
                    onClick = {
                        if (!GoogleDriveRepository.openFolderInDrive(context, fundFolderId)) {
                            onMessage("تعذّر فتح مجلد التقارير المالية.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_drive_fund_folder_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("فتح مجلد التقارير المالية في Drive")
                }
            }

            if (!isConfigured && !isSupervisor) {
                Text(
                    "بانتظار قيام المشرف العام بتفعيل وربط Google Drive للجمعية.",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusPending
                )
            }
        }
    }
}
