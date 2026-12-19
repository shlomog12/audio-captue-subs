package com.audiocapture.subs.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R
import com.audiocapture.subs.provider.ProviderCatalog
import com.audiocapture.subs.provider.TranscriptionProvider
import com.audiocapture.subs.ui.ConnectionState

@Composable
fun ProviderAvatar(provider: TranscriptionProvider, size: Int = 40) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(provider.brandColor)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = provider.displayName.take(1),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun providerDisplayName(provider: TranscriptionProvider): String =
    if (provider.isCustom) stringResource(R.string.provider_custom) else provider.displayName

@Composable
private fun providerDescription(provider: TranscriptionProvider): String = stringResource(
    when (provider.id) {
        ProviderCatalog.GROQ.id -> R.string.provider_desc_groq
        ProviderCatalog.OPENAI.id -> R.string.provider_desc_openai
        ProviderCatalog.GEMINI.id -> R.string.provider_desc_gemini
        ProviderCatalog.DEEPGRAM.id -> R.string.provider_desc_deepgram
        ProviderCatalog.ELEVENLABS.id -> R.string.provider_desc_elevenlabs
        else -> R.string.provider_desc_custom
    }
)

/** Two-column grid of provider cards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderPicker(
    selected: TranscriptionProvider,
    onSelect: (TranscriptionProvider) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2,
    ) {
        ProviderCatalog.all.forEach { provider ->
            ProviderCard(
                provider = provider,
                selected = provider == selected,
                onClick = { onSelect(provider) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProviderCard(
    provider: TranscriptionProvider,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        ),
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderAvatar(provider, size = 32)
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(providerDisplayName(provider), style = MaterialTheme.typography.titleSmall)
            Text(
                providerDescription(provider),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (provider.hasFreeTier) Tag(stringResource(R.string.tag_free), colors.secondary)
                if (provider.streaming) Tag(stringResource(R.string.tag_realtime), colors.tertiary)
            }
        }
    }
}

@Composable
fun Tag(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Model chooser: the provider's known models, plus free text for anything else. */
@Composable
fun ModelSelector(
    provider: TranscriptionProvider,
    model: String,
    onModelChange: (String) -> Unit,
) {
    val known = provider.models.map { it.id }
    var customSelected by rememberSaveable(provider.id) {
        mutableStateOf(provider.models.isEmpty() || model !in known)
    }
    var customText by rememberSaveable(provider.id) { mutableStateOf(if (model in known) "" else model) }

    Column {
        provider.models.forEach { option ->
            SelectableRow(
                selected = !customSelected && model == option.id,
                onClick = {
                    customSelected = false
                    onModelChange(option.id)
                },
            ) {
                Text(option.id, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                if (option.recommendedForHebrew) {
                    Spacer(Modifier.width(8.dp))
                    Tag(stringResource(R.string.tag_recommended_hebrew), MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (provider.models.isNotEmpty()) {
            SelectableRow(selected = customSelected, onClick = {
                customSelected = true
                if (customText.isNotBlank()) onModelChange(customText)
            }) {
                Text(stringResource(R.string.model_other), style = MaterialTheme.typography.bodyLarge)
            }
        }
        AnimatedVisibility(visible = customSelected) {
            OutlinedTextField(
                value = customText,
                onValueChange = {
                    customText = it
                    onModelChange(it)
                },
                label = { Text(stringResource(R.string.label_model_name)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun SelectableRow(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        content()
    }
}

/** API key entry with paste, show/hide, "create key" link and connection test. */
@Composable
fun ApiKeySection(
    provider: TranscriptionProvider,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    connection: ConnectionState,
    canTest: Boolean,
    onTest: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var visible by remember(provider.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = { Text(stringResource(R.string.label_api_key)) },
            placeholder = { provider.keyPrefixes.firstOrNull()?.let { Text("$it…") } },
            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(
                            if (visible) R.string.action_hide_key else R.string.action_show_key
                        ),
                    )
                }
            },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
            isError = provider.keyLooksWrong(apiKey),
            supportingText = if (provider.keyLooksWrong(apiKey)) {
                { Text(stringResource(R.string.warning_key_prefix, providerDisplayName(provider), provider.keyPrefixes.joinToString(" / "))) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { clipboard.getText()?.text?.let { onApiKeyChange(it.trim()) } },
            ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_paste))
            }
            provider.keyUrl?.let { url ->
                OutlinedButton(onClick = { uriHandler.openUri(url) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_create_key))
                }
            }
        }
        if (provider.keyUrl != null) {
            Text(
                stringResource(R.string.hint_create_key, providerDisplayName(provider)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ConnectionRow(connection = connection, canTest = canTest, onTest = onTest)

        provider.pricingUrl?.let { url ->
            TextButton(onClick = { uriHandler.openUri(url) }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.action_view_pricing, providerDisplayName(provider)))
            }
        }
    }
}

@Composable
private fun ConnectionRow(connection: ConnectionState, canTest: Boolean, onTest: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { ConnectionStatus(connection) }
        OutlinedButton(onClick = onTest, enabled = canTest && connection != ConnectionState.Testing) {
            Text(stringResource(R.string.action_test_connection))
        }
    }
}

@Composable
fun ConnectionStatus(connection: ConnectionState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        when (connection) {
            ConnectionState.Testing -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            ConnectionState.Connected -> Icon(Icons.Filled.CheckCircle, null, tint = colors.secondary, modifier = Modifier.size(20.dp))
            is ConnectionState.Failed -> Icon(Icons.Filled.ErrorOutline, null, tint = colors.error, modifier = Modifier.size(20.dp))
            ConnectionState.Unchecked -> Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = when (connection) {
                ConnectionState.Testing -> stringResource(R.string.connection_testing)
                ConnectionState.Connected -> stringResource(R.string.connection_ok)
                is ConnectionState.Failed -> connection.message
                ConnectionState.Unchecked -> stringResource(R.string.connection_unchecked)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = when (connection) {
                ConnectionState.Connected -> colors.secondary
                is ConnectionState.Failed -> colors.error
                else -> colors.onSurfaceVariant
            },
        )
    }
}

@Composable
fun CustomEndpointField(url: String, onUrlChange: (String) -> Unit) {
    OutlinedTextField(
        value = url,
        onValueChange = onUrlChange,
        label = { Text(stringResource(R.string.label_api_base_url)) },
        placeholder = { Text("https://example.com/v1") },
        supportingText = { Text(stringResource(R.string.hint_custom_endpoint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun KeyMissingWarning(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(Icons.Filled.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.provider_needs_key), color = MaterialTheme.colorScheme.error)
    }
}
