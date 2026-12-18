package com.audiocapture.subs.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R
import com.audiocapture.subs.update.AppUpdate
import com.audiocapture.subs.update.UpdateState
import kotlin.math.roundToInt

/** Home-screen card shown while an update is available, downloading or installing. */
@Composable
fun UpdateBanner(
    state: UpdateState,
    onUpdate: (AppUpdate) -> Unit,
    onGrantInstallPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val update = when (state) {
        is UpdateState.Available -> state.update
        is UpdateState.NeedsInstallPermission -> state.update
        is UpdateState.Downloading -> state.update
        is UpdateState.Installing -> state.update
        is UpdateState.Failed -> state.update
        else -> null
    } ?: return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.update_available_title), style = MaterialTheme.typography.titleMedium)
                    Text(update.versionName, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (update.notes.isNotBlank() && state is UpdateState.Available) {
                Spacer(Modifier.height(8.dp))
                Text(update.notes, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            }
            Spacer(Modifier.height(12.dp))
            when (state) {
                is UpdateState.Available -> Button(onClick = { onUpdate(update) }) {
                    Text(stringResource(R.string.action_update_now))
                }
                is UpdateState.NeedsInstallPermission -> {
                    Text(stringResource(R.string.update_needs_permission), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onGrantInstallPermission) { Text(stringResource(R.string.action_allow)) }
                }
                is UpdateState.Downloading -> {
                    Text(
                        stringResource(R.string.update_downloading, (state.progress * 100).roundToInt()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.Installing -> {
                    Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.Failed -> {
                    Text(stringResource(R.string.update_failed), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onUpdate(update) }) { Text(stringResource(R.string.action_try_again)) }
                }
                else -> Unit
            }
        }
    }
}
