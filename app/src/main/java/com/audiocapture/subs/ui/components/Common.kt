package com.audiocapture.subs.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audiocapture.subs.R
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.language.SupportedLanguages
import com.audiocapture.subs.overlay.OverlayTheme
import com.audiocapture.subs.ui.theme.Brand

/** A rounded card with a title, used for every settings group. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
            }
            content()
        }
    }
}

/** "Hebrew ⇄ English" pair with a swap button. */
@Composable
fun LanguagePairCard(
    source: Language,
    target: Language,
    onSourceChange: (Language) -> Unit,
    onTargetChange: (Language) -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var swapTurns by remember { mutableFloatStateOf(0f) }
    val rotation by animateFloatAsState(swapTurns * 180f, label = "swap")
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LanguageSlot(
                label = stringResource(R.string.label_source_language),
                language = source,
                options = SupportedLanguages.sources,
                onChange = onSourceChange,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(
                onClick = {
                    swapTurns += 1f
                    onSwap()
                },
                enabled = !source.isAuto,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(
                    Icons.Filled.SwapHoriz,
                    contentDescription = stringResource(R.string.action_swap_languages),
                    modifier = Modifier.rotate(rotation),
                )
            }
            LanguageSlot(
                label = stringResource(R.string.label_target_language),
                language = target,
                options = SupportedLanguages.all,
                onChange = onTargetChange,
                modifier = Modifier.weight(1f),
            )
        }
        if (source.isAuto) {
            Text(
                stringResource(R.string.hint_auto_detect),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun languageName(language: Language): String =
    if (language.isAuto) stringResource(R.string.language_auto) else language.displayName()

@Composable
private fun LanguageSlot(
    label: String,
    language: Language,
    options: List<Language>,
    onChange: (Language) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(languageName(language), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(languageName(option)) },
                    onClick = {
                        onChange(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** The large round start/stop button on the home screen. */
@Composable
fun StartButton(
    running: Boolean,
    paused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val pulse = rememberInfiniteTransition(label = "pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "ring",
    )
    val colors = MaterialTheme.colorScheme
    val brush = if (running) {
        Brush.linearGradient(listOf(Brand.Live, colors.tertiary))
    } else {
        Brush.linearGradient(listOf(colors.primary, colors.secondary))
    }
    val ringColor by animateColorAsState(
        if (running) Brand.Live.copy(alpha = 0.22f) else colors.primary.copy(alpha = 0.14f),
        label = "ringColor",
    )

    Box(modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(196.dp)
                .scale(if (running && !paused) ringScale else 1f)
                .clip(CircleShape)
                .background(ringColor),
        )
        Box(
            modifier = Modifier
                .size(168.dp)
                .shadow(16.dp, CircleShape)
                .clip(CircleShape)
                .background(brush)
                .clickable(role = Role.Button) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (running) Icons.Filled.Stop else Icons.Filled.ClosedCaption,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(if (running) R.string.action_stop else R.string.action_start),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

/** Small "● LIVE" / "PAUSED" pill shown above the start button while running. */
@Composable
fun LiveBadge(paused: Boolean) {
    val color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else Brand.Live
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Icon(
            if (paused) Icons.Filled.Pause else Icons.Filled.ClosedCaption,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(if (paused) R.string.status_paused else R.string.badge_live),
            color = color,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** Renders a sample subtitle exactly as the overlay will, for the appearance screen. */
@Composable
fun SubtitlePreview(
    theme: OverlayTheme,
    textSizeSp: Float,
    showOriginal: Boolean,
    modifier: Modifier = Modifier,
) {
    val outline = theme == OverlayTheme.OUTLINE
    val shadow = if (outline) Shadow(Color.Black, blurRadius = 10f) else null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Brush.linearGradient(listOf(Color(0xFF1F2937), Color(0xFF6B7280), Color(0xFF93C5FD))))
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 48.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    when (theme) {
                        OverlayTheme.DARK -> Color(0xEB141218)
                        OverlayTheme.TRANSLUCENT -> Color(0x80000000)
                        OverlayTheme.OUTLINE -> Color.Transparent
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (showOriginal) {
                Text(
                    stringResource(R.string.preview_original),
                    style = TextStyle(color = Color(0xFFC9C5D6), fontSize = (textSizeSp * 0.78f).sp, shadow = shadow),
                )
            }
            Text(
                stringResource(R.string.preview_translation),
                style = TextStyle(
                    color = Color.White,
                    fontSize = textSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = shadow,
                ),
            )
        }
    }
}

/** A phone sketch with a video and floating subtitles, used on the first onboarding page. */
@Composable
fun OverlayIllustration(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .width(200.dp)
            .aspectRatio(0.55f)
            .clip(RoundedCornerShape(32.dp))
            .border(6.dp, colors.onSurface.copy(alpha = 0.85f), RoundedCornerShape(32.dp))
            .background(colors.surfaceContainerHighest),
    ) {
        Box(
            Modifier
                .padding(top = 48.dp, start = 14.dp, end = 14.dp)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 10.dp, end = 10.dp, bottom = 56.dp)
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xEB141218))
                .padding(10.dp),
        ) {
            Text(stringResource(R.string.preview_original), color = Color(0xFFC9C5D6), fontSize = 10.sp, maxLines = 1)
            Text(
                stringResource(R.string.preview_translation),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
            )
        }
    }
}

/** Sketch of the system share dialog with "Entire screen" highlighted. */
@Composable
fun ScreenShareIllustration(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceContainerHighest)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.share_sketch_title), style = MaterialTheme.typography.labelLarge)
        listOf(
            stringResource(R.string.share_sketch_one_app) to false,
            stringResource(R.string.share_sketch_entire_screen) to true,
        ).forEach { (label, highlighted) ->
            Text(
                text = label,
                textAlign = TextAlign.Start,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
                color = if (highlighted) colors.onPrimaryContainer else colors.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (highlighted) colors.primaryContainer else Color.Transparent)
                    .then(
                        if (highlighted) Modifier.border(2.dp, colors.primary, MaterialTheme.shapes.small)
                        else Modifier
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
