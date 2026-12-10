package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.audio.GeminiChildVoiceEngine
import com.example.core.audio.NeuralVoiceState
import com.example.core.audio.SoundManager
import kotlin.math.abs
import kotlin.math.roundToInt

private data class SpeedPreset(
    val emoji: String,
    val label: String,
    val speed: Float,
    val englishPreview: String,
    val hindiPreview: String,
    val testTag: String
)

private val SPEED_PRESETS = listOf(
    SpeedPreset(
        emoji = "🐢",
        label = "Gentle",
        speed = 0.80f,
        englishPreview = "Hello little friend! Let's go nice and slow!",
        hindiPreview = "चलो बच्चों, धीरे-धीरे प्यार से सीखते हैं!",
        testTag = "settings_speed_preset_slow"
    ),
    SpeedPreset(
        emoji = "👧🏽",
        label = "Normal",
        speed = 1.00f,
        englishPreview = "Hey little champ! Ready to learn and play?",
        hindiPreview = "अरे वाह! चलो आज कुछ नया सीखते हैं!",
        testTag = "settings_speed_preset_normal"
    ),
    SpeedPreset(
        emoji = "🐇",
        label = "Lively",
        speed = 1.15f,
        englishPreview = "Woohoo! Super fun and super bright!",
        hindiPreview = "वाह! मज़ा आ गया! चलो जल्दी से खेलते हैं!",
        testTag = "settings_speed_preset_lively"
    )
)

/**
 * Friendly, interactive bilingual AI Child Voice Studio where parents and kids can:
 * - Switch between Indian English (en-IN) and Hindi (hi-IN)
 * - Choose kid-friendly speaking speed presets or fine-tune speed with a slider
 * - Adjust AI child voice loudness independently from background music/chimes
 * - Tap playful bilingual sample phrases or type custom words to hear Chutki live
 */
@Composable
fun VoiceStudioCard(
    soundManager: SoundManager,
    currentLanguage: String,
    audioFeedbackEnabled: Boolean,
    voiceSpeed: Float,
    voiceVolume: Float,
    onLanguageChange: (String) -> Unit,
    onEnableAudioFeedback: () -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoiceVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val neuralVoiceState by soundManager.voiceState.collectAsState()
    val isHindiActive = currentLanguage == "hi"
    val isSpeakingOrBusy = neuralVoiceState is NeuralVoiceState.Speaking ||
        neuralVoiceState is NeuralVoiceState.Synthesizing
    var customPhrase by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun speakWithAutoUnmute(text: String, isHindi: Boolean) {
        if (!audioFeedbackEnabled) {
            onEnableAudioFeedback()
            soundManager.setSfxEnabled(true)
        }
        soundManager.speak(text, isHindi = isHindi)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isSpeakingOrBusy) 1.12f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_pulse"
    )

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(28.dp))
            .testTag("settings_voice_studio_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // ==========================================
            // HERO HEADER WITH CHUTKI AVATAR & STOP BUTTON
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Animated Avatar Halo
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = 3.dp,
                                color = if (isSpeakingOrBusy) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "👧🏽", fontSize = 32.sp)
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.voice_studio_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.voice_studio_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = "Gemini Neural TTS • Voice: ${GeminiChildVoiceEngine.VOICE_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (isSpeakingOrBusy) {
                        FilledTonalButton(
                            onClick = { soundManager.stopSpeaking() },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_voice_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = stringResource(R.string.voice_stop_action),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.voice_stop_action),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // ==========================================
                // LIVE VOICE STATUS / MUTED NOTICE BANNER
                // ==========================================
                AnimatedVisibility(visible = !audioFeedbackEnabled) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.voice_muted_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            TextButton(
                                onClick = {
                                    onEnableAudioFeedback()
                                    soundManager.setSfxEnabled(true)
                                    soundManager.playButtonTap()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_voice_unmute_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_unmute_action),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                VoiceStatusPill(neuralVoiceState = neuralVoiceState)

                // ==========================================
                // 1. BILINGUAL LANGUAGE SWITCHER
                // ==========================================
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.language_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoiceLanguageChip(
                            flag = "🇮🇳",
                            label = "English (India)",
                            subLabel = "Indian Child Voice",
                            isSelected = !isHindiActive,
                            onClick = {
                                soundManager.playButtonTap()
                                onLanguageChange("en")
                                soundManager.setPreferredLanguage("en")
                                speakWithAutoUnmute(
                                    "Hey little champ! Are you ready to learn?",
                                    isHindi = false
                                )
                            },
                            modifier = Modifier.weight(1f),
                            tag = "settings_lang_en"
                        )

                        VoiceLanguageChip(
                            flag = "🇮🇳",
                            label = "हिन्दी",
                            subLabel = "नन्ही हिंदी आवाज़",
                            isSelected = isHindiActive,
                            onClick = {
                                soundManager.playButtonTap()
                                onLanguageChange("hi")
                                soundManager.setPreferredLanguage("hi")
                                speakWithAutoUnmute(
                                    "अरे वाह! चलो बच्चों, आज कुछ नया सीखते हैं!",
                                    isHindi = true
                                )
                            },
                            modifier = Modifier.weight(1f),
                            tag = "settings_lang_hi"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // ==========================================
                // 2. SPEAKING SPEED PRESETS + FINE SLIDER
                // ==========================================
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.voice_speed_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${String.format("%.2f", voiceSpeed)}x • ${speedDescriptor(voiceSpeed)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("settings_voice_speed_badge")
                            )
                        }
                    }

                    // Kid-friendly 3-preset row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SPEED_PRESETS.forEach { preset ->
                            val isSelected = abs(voiceSpeed - preset.speed) < 0.06f
                            SpeedPresetChip(
                                emoji = preset.emoji,
                                label = preset.label,
                                speedLabel = "${String.format("%.2f", preset.speed)}x",
                                isSelected = isSelected,
                                onClick = {
                                    soundManager.playButtonTap()
                                    onVoiceSpeedChange(preset.speed)
                                    val preview = if (isHindiActive) preset.hindiPreview else preset.englishPreview
                                    speakWithAutoUnmute(preview, isHindi = isHindiActive)
                                },
                                modifier = Modifier.weight(1f),
                                tag = preset.testTag
                            )
                        }
                    }

                    // Fine Speed Slider (0.70x - 1.30x)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "🐢",
                            fontSize = 20.sp,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                        Slider(
                            value = voiceSpeed.coerceIn(0.70f, 1.30f),
                            onValueChange = { raw ->
                                // Snap gently to 0.05 increments for tidy display
                                val stepped = (raw * 20f).roundToInt() / 20f
                                onVoiceSpeedChange(stepped.coerceIn(0.70f, 1.30f))
                            },
                            onValueChangeFinished = {
                                if (!isSpeakingOrBusy) {
                                    val sample = if (isHindiActive) {
                                        "शाबाश! मेरी आवाज़ कैसी लग रही है?"
                                    } else {
                                        "Yay! How does my voice sound now?"
                                    }
                                    speakWithAutoUnmute(sample, isHindi = isHindiActive)
                                }
                            },
                            valueRange = 0.70f..1.30f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_slider_voice_speed")
                        )
                        Text(
                            text = "🐇",
                            fontSize = 20.sp,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // ==========================================
                // 3. AI VOICE VOLUME SLIDER + QUICK TEST
                // ==========================================
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.voice_volume_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${(voiceVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("settings_voice_volume_badge")
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    val testLine = if (isHindiActive) {
                                        "नमस्ते! क्या मेरी आवाज़ अच्छे से सुनाई दे रही है?"
                                    } else {
                                        "Hi friend! Can you hear my voice clearly?"
                                    }
                                    speakWithAutoUnmute(testLine, isHindi = isHindiActive)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_voice_test_volume_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Test AI voice volume",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Test",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeDown,
                            contentDescription = "Softer voice",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Slider(
                            value = voiceVolume.coerceIn(0.10f, 1.0f),
                            onValueChange = { raw ->
                                onVoiceVolumeChange(raw.coerceIn(0.10f, 1.0f))
                            },
                            valueRange = 0.10f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_slider_voice_volume")
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Louder voice",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    val showReset = abs(voiceSpeed - 0.95f) > 0.03f || abs(voiceVolume - 0.90f) > 0.03f
                    AnimatedVisibility(visible = showReset) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    soundManager.playButtonTap()
                                    onVoiceSpeedChange(0.95f)
                                    onVoiceVolumeChange(0.90f)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_voice_reset_defaults")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.voice_reset_defaults),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // ==========================================
                // 4. BILINGUAL SAMPLE PHRASE TESTER
                // ==========================================
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.voice_test_samples_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                speakWithAutoUnmute(
                                    "Hey little champ! Are you ready to learn? Let's learn some new words!",
                                    isHindi = false
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("settings_voice_sample_en_greet")
                        ) {
                            Text(
                                text = "🇮🇳 English Hi",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                speakWithAutoUnmute(
                                    "Wow! That's amazing! Yay! You got it right!",
                                    isHindi = false
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("settings_voice_sample_en_cheer")
                        ) {
                            Text(
                                text = "🎉 English Yay",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                speakWithAutoUnmute(
                                    "अरे वाह! बहुत अच्छे! चलो बच्चों, आज कुछ नया सीखते हैं!",
                                    isHindi = true
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("settings_voice_sample_hi_greet")
                        ) {
                            Text(
                                text = "🇮🇳 हिन्दी नमस्ते",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                speakWithAutoUnmute(
                                    "शाबाश! तुमने बिल्कुल सही जवाब दिया! वाह! कितना प्यारा जानवर है!",
                                    isHindi = true
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("settings_voice_sample_hi_cheer")
                        ) {
                            Text(
                                text = "🐾 हिन्दी शाबाश",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // ==========================================
                // 5. CUSTOM PHRASE TESTER ("TRY YOUR OWN WORDS")
                // ==========================================
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.voice_custom_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customPhrase,
                            onValueChange = { if (it.length <= 120) customPhrase = it },
                            placeholder = {
                                Text(
                                    text = stringResource(
                                        if (isHindiActive) R.string.voice_custom_hint_hi
                                        else R.string.voice_custom_hint_en
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            trailingIcon = {
                                if (customPhrase.isNotEmpty()) {
                                    IconButton(
                                        onClick = { customPhrase = "" },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear custom phrase"
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    val trimmed = customPhrase.trim()
                                    if (trimmed.isNotEmpty()) {
                                        speakWithAutoUnmute(trimmed, isHindi = isHindiActive)
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_voice_custom_input")
                        )

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                val textToSpeak = customPhrase.trim().ifEmpty {
                                    if (isHindiActive) {
                                        "अरे वाह! तुम बहुत होशियार हो!"
                                    } else {
                                        "Yay! You are a superstar learner!"
                                    }
                                }
                                speakWithAutoUnmute(textToSpeak, isHindi = isHindiActive)
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("settings_voice_custom_speak_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = stringResource(R.string.voice_speak_action),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.voice_speak_action),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceStatusPill(neuralVoiceState: NeuralVoiceState) {
    val containerColor = when (neuralVoiceState) {
        is NeuralVoiceState.Synthesizing -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        is NeuralVoiceState.Speaking -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.70f)
        is NeuralVoiceState.Error -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
        NeuralVoiceState.Idle -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    val contentColor = when (neuralVoiceState) {
        is NeuralVoiceState.Synthesizing -> MaterialTheme.colorScheme.onPrimaryContainer
        is NeuralVoiceState.Speaking -> MaterialTheme.colorScheme.onSecondaryContainer
        is NeuralVoiceState.Error -> MaterialTheme.colorScheme.onErrorContainer
        NeuralVoiceState.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (neuralVoiceState) {
                is NeuralVoiceState.Synthesizing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.5.dp,
                        color = contentColor
                    )
                    Text(
                        text = if (neuralVoiceState.isHindi) {
                            "✨ हिंदी में प्यारी आवाज़ तैयार हो रही है..."
                        } else {
                            "✨ Creating cute Indian child voice..."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                }

                is NeuralVoiceState.Speaking -> {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (neuralVoiceState.fromCache) {
                            "🔊 Chutki is speaking (instant cached neural voice)"
                        } else {
                            "🔊 Chutki is speaking live in ${if (neuralVoiceState.isHindi) "Hindi" else "Indian English"}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                }

                is NeuralVoiceState.Error -> {
                    Text(
                        text = "⚠️ Neural voice note: ${neuralVoiceState.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                        modifier = Modifier.testTag("settings_voice_error_text")
                    )
                }

                NeuralVoiceState.Idle -> {
                    Text(
                        text = "✨ Adjust speed or volume below, then tap any phrase to hear Chutki!",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedPresetChip(
    emoji: String,
    label: String,
    speedLabel: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        label = "speed_chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "speed_chip_border"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
            .heightIn(min = 70.dp)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = emoji, fontSize = 22.sp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Text(
                text = speedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VoiceLanguageChip(
    flag: String,
    label: String,
    subLabel: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "lang_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        label = "lang_bg"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        modifier = modifier
            .heightIn(min = 84.dp)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(text = flag, fontSize = 24.sp)
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun speedDescriptor(speed: Float): String = when {
    speed < 0.88f -> "Gentle"
    speed > 1.08f -> "Lively"
    else -> "Playful"
}
