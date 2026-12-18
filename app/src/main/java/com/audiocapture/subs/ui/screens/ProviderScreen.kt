package com.audiocapture.subs.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R
import com.audiocapture.subs.ui.MainViewModel
import com.audiocapture.subs.ui.components.ApiKeySection
import com.audiocapture.subs.ui.components.CustomEndpointField
import com.audiocapture.subs.ui.components.ModelSelector
import com.audiocapture.subs.ui.components.ProviderPicker
import com.audiocapture.subs.ui.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_transcription_service)) },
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
            ProviderSetupContent(viewModel)
        }
    }
}

/** Provider picker plus model, endpoint and key settings; shared with onboarding. */
@Composable
fun ProviderSetupContent(viewModel: MainViewModel) {
    val provider = viewModel.provider
    Text(
        stringResource(R.string.provider_intro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ProviderPicker(selected = provider, onSelect = viewModel::selectProvider)

    if (provider.streaming) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Bolt, null, tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.provider_streaming_note), style = MaterialTheme.typography.bodySmall)
        }
    }

    if (provider.isCustom) {
        SectionCard(title = stringResource(R.string.section_endpoint)) {
            CustomEndpointField(viewModel.customBaseUrl, viewModel::updateCustomBaseUrl)
        }
    }

    SectionCard(title = stringResource(R.string.section_model)) {
        ModelSelector(provider = provider, model = viewModel.model, onModelChange = viewModel::updateModel)
    }

    SectionCard(title = stringResource(R.string.section_api_key)) {
        ApiKeySection(
            provider = provider,
            apiKey = viewModel.apiKey,
            onApiKeyChange = viewModel::updateApiKey,
            connection = viewModel.connection,
            canTest = viewModel.isProviderReady,
            onTest = viewModel::testConnection,
        )
    }
}
