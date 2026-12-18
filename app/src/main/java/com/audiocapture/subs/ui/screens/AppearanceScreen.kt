package com.audiocapture.subs.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon as PlatformIcon
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R
import com.audiocapture.subs.overlay.OverlayTheme
import com.audiocapture.subs.settings.AppSettings
import com.audiocapture.subs.tile.CaptionsTileService
import com.audiocapture.subs.ui.MainViewModel
import com.audiocapture.subs.ui.components.SectionCard
import com.audiocapture.subs.ui.components.SubtitlePreview
import com.audiocapture.subs.ui.components.UpdateBanner
import com.audiocapture.subs.update.AppUpdate
import com.audiocapture.subs.update.UpdateManager
import com.audiocapture.subs.update.UpdateState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    viewModel: MainViewModel,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onUpdate: (AppUpdate) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_appearance)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SubtitlePreview(
                theme = viewModel.overlayTheme,
                textSizeSp = viewModel.subtitleTextSizeSp,
                showOriginal = viewModel.showOriginalText,
            )

            SectionCard(title = stringResource(R.string.section_subtitle_style)) {
                Text(stringResource(R.string.label_overlay_theme), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp)) {
                    val themes = OverlayTheme.entries
                    themes.forEachIndexed { index, theme ->
                        SegmentedButton(
                            selected = viewModel.overlayTheme == theme,
                            onClick = { viewModel.updateOverlayTheme(theme) },
                            shape = SegmentedButtonDefaults.itemShape(index, themes.size),
                        ) {
                            Text(stringResource(themeLabel(theme)))
                        }
                    }
                }
                Text(
                    stringResource(R.string.label_text_size, viewModel.subtitleTextSizeSp.roundToInt()),
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = viewModel.subtitleTextSizeSp,
                    onValueChange = { viewModel.updateSubtitleTextSize(it.roundToInt().toFloat()) },
                    valueRange = AppSettings.MIN_TEXT_SIZE_SP..AppSettings.MAX_TEXT_SIZE_SP,
                )
                SwitchRow(
                    title = stringResource(R.string.label_show_original),
                    checked = viewModel.showOriginalText,
                    onCheckedChange = viewModel::updateShowOriginalText,
                )
            }

            SectionCard(title = stringResource(R.string.section_behavior)) {
                SwitchRow(
                    title = stringResource(R.string.label_compact_when_quiet),
                    subtitle = stringResource(R.string.hint_compact_when_quiet),
                    checked = viewModel.compactWhenQuiet,
                    onCheckedChange = viewModel::updateCompactWhenQuiet,
                )
                SwitchRow(
                    title = stringResource(R.string.label_save_history),
                    subtitle = stringResource(R.string.hint_save_history),
                    checked = viewModel.saveHistory,
                    onCheckedChange = viewModel::updateSaveHistory,
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                QuickSettingsCard()
            }

            UpdatesCard(viewModel, updateState, onCheckForUpdates, onUpdate, onGrantInstallPermission)
        }
    }
}

private fun themeLabel(theme: OverlayTheme) = when (theme) {
    OverlayTheme.DARK -> R.string.theme_dark
    OverlayTheme.TRANSLUCENT -> R.string.theme_translucent
    OverlayTheme.OUTLINE -> R.string.theme_outline
}

@Composable
private fun QuickSettingsCard() {
    val context = LocalContext.current
    SectionCard(title = stringResource(R.string.section_quick_settings)) {
        Text(
            stringResource(R.string.hint_quick_settings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                        ComponentName(context, CaptionsTileService::class.java),
                        context.getString(R.string.app_name),
                        PlatformIcon.createWithResource(context, R.drawable.ic_subtitles),
                        context.mainExecutor,
                    ) { }
                }
            },
            modifier = Modifier.padding(top = 12.dp),
        ) {
            Icon(Icons.Filled.AddBox, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_add_tile))
        }
    }
}

@Composable
private fun UpdatesCard(
    viewModel: MainViewModel,
    state: UpdateState,
    onCheck: () -> Unit,
    onUpdate: (AppUpdate) -> Unit,
    onGrantInstallPermission: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.section_updates)) {
        Text(
            stringResource(R.string.label_current_version, UpdateManager.currentVersionName),
            style = MaterialTheme.typography.bodyMedium,
        )
        SwitchRow(
            title = stringResource(R.string.label_auto_check_updates),
            subtitle = stringResource(R.string.hint_auto_check_updates),
            checked = viewModel.autoCheckUpdates,
            onCheckedChange = viewModel::updateAutoCheckUpdates,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            FilledTonalButton(onClick = onCheck, enabled = state !is UpdateState.Checking) {
                Text(stringResource(R.string.action_check_updates))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = when (state) {
                    UpdateState.Checking -> stringResource(R.string.update_checking)
                    UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                    is UpdateState.Failed -> if (state.update == null) stringResource(R.string.update_check_failed) else ""
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        UpdateBanner(
            state = state,
            onUpdate = onUpdate,
            onGrantInstallPermission = onGrantInstallPermission,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
