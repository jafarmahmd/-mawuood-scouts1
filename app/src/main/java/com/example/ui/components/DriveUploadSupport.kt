package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.DriveAuthHelper
import com.example.data.repository.DriveAuthOutcome
import com.example.data.repository.DriveUploadedFile
import com.example.data.repository.GoogleDriveRepository
import com.example.data.util.ExportUtils
import kotlinx.coroutines.launch
import java.io.File

/**
 * Reusable Compose controller that acquires a short-lived Google Drive `drive.file` access token,
 * transparently launching the official Google Play Services consent screen when needed.
 */
class DriveAuthController(
    val requestToken: (onAuthorized: (String) -> Unit) -> Unit
)

@Composable
fun rememberDriveAuthController(
    onMessage: (String) -> Unit
): DriveAuthController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnMessage by rememberUpdatedState(onMessage)
    var pendingCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val cb = pendingCallback
        pendingCallback = null
        when (val outcome = DriveAuthHelper.parseConsentResult(context, result.data)) {
            is DriveAuthOutcome.Authorized -> cb?.invoke(outcome.accessToken)
            is DriveAuthOutcome.Failed -> currentOnMessage(outcome.message)
            is DriveAuthOutcome.NeedsConsent -> currentOnMessage("لم تكتمل الموافقة على صلاحية Google Drive.")
        }
    }

    return remember(context) {
        DriveAuthController(
            requestToken = { onAuthorized ->
                scope.launch {
                    when (val outcome = DriveAuthHelper.requestAccess(context)) {
                        is DriveAuthOutcome.Authorized -> onAuthorized(outcome.accessToken)
                        is DriveAuthOutcome.NeedsConsent -> {
                            pendingCallback = onAuthorized
                            runCatching {
                                consentLauncher.launch(
                                    IntentSenderRequest.Builder(outcome.pendingIntent).build()
                                )
                            }.onFailure {
                                pendingCallback = null
                                currentOnMessage("تعذّر فتح شاشة موافقة Google Drive.")
                            }
                        }
                        is DriveAuthOutcome.Failed -> currentOnMessage(outcome.message)
                    }
                }
            }
        )
    }
}

data class PendingPdfDriveAction(
    val file: File,
    val title: String,
    val shareTitle: String,
    val targetFolderId: String,
    val folderLabel: String
)

/**
 * Shared dialog shown after a PDF is generated when Google Drive is configured for the group,
 * letting leaders share locally or upload directly into the right Drive folder.
 */
@Composable
fun PdfReadyDriveDialog(
    action: PendingPdfDriveAction,
    driveAuth: DriveAuthController,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    onUploaded: ((DriveUploadedFile) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!uploading) onDismiss() },
        title = {
            Text(
                text = "تم إنشاء ملف PDF",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "يمكنك مشاركة الملف الآن أو حفظ نسخة منه في Google Drive داخل مجلد: ${action.folderLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    enabled = !uploading,
                    onClick = {
                        driveAuth.requestToken { token ->
                            uploading = true
                            scope.launch {
                                val res = GoogleDriveRepository.uploadFile(
                                    accessToken = token,
                                    file = action.file,
                                    mimeType = "application/pdf",
                                    targetFolderId = action.targetFolderId,
                                    displayName = action.file.name
                                )
                                uploading = false
                                res.onSuccess { uploaded ->
                                    onUploaded?.invoke(uploaded)
                                    onMessage("تم رفع التقرير إلى Google Drive بنجاح: ${uploaded.name}")
                                    onDismiss()
                                }.onFailure { err ->
                                    onMessage(err.localizedMessage ?: "تعذّر رفع التقرير إلى Google Drive.")
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("upload_pdf_to_drive_button")
                ) {
                    if (uploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("جاري الرفع إلى Drive...")
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ نسخة في Google Drive")
                    }
                }
                OutlinedButton(
                    enabled = !uploading,
                    onClick = {
                        ExportUtils.shareFile(context, action.file, "application/pdf", action.shareTitle)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_generated_pdf_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة الملف الآن")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(enabled = !uploading, onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}
