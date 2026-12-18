package com.audiocapture.subs.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R
import com.audiocapture.subs.ui.MainViewModel
import com.audiocapture.subs.ui.PermissionStatus
import com.audiocapture.subs.ui.PermissionStep
import com.audiocapture.subs.ui.components.ConnectionStatus
import com.audiocapture.subs.ui.components.KeyMissingWarning
import com.audiocapture.subs.ui.components.LanguagePairCard
import com.audiocapture.subs.ui.components.LiveBadge
import com.audiocapture.subs.ui.components.ProviderAvatar
import com.audiocapture.subs.ui.components.SectionCard
import com.audiocapture.subs.ui.components.StartButton
import com.audiocapture.subs.ui.components.UpdateBanner
import com.audiocapture.subs.update.AppUpdate
import com.audiocapture.subs.update.UpdateState
import com.audiocapture.subs.ui.components.providerDisplayName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    running: Boolean,
    paused: Boolean,
    permissions: PermissionStatus,
    onStartStop: () -> Unit,
    onPauseToggle: () -> Unit,
    onRequestPermission: (PermissionStep) -> Unit,
    onOpenProvider: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenHistory: () -> Unit,
    updateState: UpdateState,
    onUpdate: (AppUpdate) -> Unit,
    onGrantInstallPermission: () -> Unit,
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                navigationIcon = {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Filled.History, contentDescription = stringResource(R.string.title_history))
                    }
                },
                actions = {
                    IconButton(onClick = onOpenAppearance) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.title_appearance))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            UpdateBanner(updateState, onUpdate, onGrantInstallPermission)

            LanguagePairCard(
                source = viewModel.sourceLanguage,
                target = viewModel.targetLanguage,
                onSourceChange = viewModel::updateSourceLanguage,
                onTargetChange = viewModel::updateTargetLanguage,
                onSwap = viewModel::swapLanguages,
            )

            Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (running) LiveBadge(paused)
            }
            StartButton(running = running, paused = paused, onClick = onStartStop)
            Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                if (running) {
                    TextButton(onClick = onPauseToggle) {
                        Icon(if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (paused) R.string.action_resume else R.string.action_pause))
                    }
                } else {
                    Text(
                        stringResource(R.string.home_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            ProviderStatusCard(viewModel, onOpenProvider)

            AnimatedVisibility(visible = !permissions.allGranted) {
                PermissionChecklist(permissions, onRequestPermission)
            }

            Text(
                stringResource(R.string.hint_limitations),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ProviderStatusCard(viewModel: MainViewModel, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ProviderAvatar(viewModel.provider, size = 44)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.label_transcription_service),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${providerDisplayName(viewModel.provider)} · ${viewModel.model}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                if (viewModel.isProviderReady) {
                    ConnectionStatus(viewModel.connection)
                } else {
                    KeyMissingWarning()
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun PermissionChecklist(permissions: PermissionStatus, onRequest: (PermissionStep) -> Unit) {
    SectionCard(title = stringResource(R.string.permissions_title)) {
        Text(
            stringResource(R.string.permissions_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        PermissionRow(Icons.Filled.Layers, stringResource(R.string.permission_overlay_name), permissions.overlay) {
            onRequest(PermissionStep.OVERLAY)
        }
        PermissionRow(Icons.Filled.Mic, stringResource(R.string.permission_audio_name), permissions.audio) {
            onRequest(PermissionStep.AUDIO)
        }
        PermissionRow(
            Icons.Filled.Notifications,
            stringResource(R.string.permission_notifications_name),
            permissions.notifications,
        ) { onRequest(PermissionStep.NOTIFICATIONS) }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, label: String, granted: Boolean, onRequest: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onRequest)
            .padding(vertical = 6.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (granted) {
            Icon(Icons.Filled.CheckCircle, stringResource(R.string.permission_granted), tint = MaterialTheme.colorScheme.secondary)
        } else {
            FilledTonalButton(onClick = onRequest) { Text(stringResource(R.string.action_allow)) }
        }
    }
}

