package com.audiocapture.subs.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R
import com.audiocapture.subs.ui.PermissionStep

/** Explains why a permission is needed before Android's own prompt appears. */
@Composable
fun PermissionDialog(step: PermissionStep, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val (icon, title, body) = when (step) {
        PermissionStep.OVERLAY -> Triple(Icons.Filled.Layers, R.string.permission_overlay_title, R.string.permission_overlay_body)
        PermissionStep.AUDIO -> Triple(Icons.Filled.Mic, R.string.permission_audio_title, R.string.permission_audio_body)
        PermissionStep.NOTIFICATIONS ->
            Triple(Icons.Filled.Notifications, R.string.permission_notifications_title, R.string.permission_notifications_body)
        PermissionStep.SCREEN_SHARE ->
            Triple(Icons.AutoMirrored.Filled.ScreenShare, R.string.permission_share_title, R.string.permission_share_body)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, contentDescription = null) },
        title = { Text(stringResource(title)) },
        text = {
            Column {
                Text(stringResource(body))
                if (step == PermissionStep.SCREEN_SHARE) {
                    Spacer(Modifier.height(16.dp))
                    ScreenShareIllustration()
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(if (step == PermissionStep.SCREEN_SHARE) R.string.action_continue else R.string.action_allow))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now)) } },
    )
}
