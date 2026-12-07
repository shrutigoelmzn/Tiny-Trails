package com.example.feature.namestudio

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.SoundManager
import com.example.core.designsystem.components.KidsButton
import com.example.core.designsystem.components.KidsTopBar
import com.example.core.designsystem.components.ParticleExplosionEffect
import com.example.core.designsystem.components.RewardAwardPill
import com.example.data.content.CharacterRepository
import com.example.data.model.CharacterContent
import com.example.data.model.RewardAwardSummary
import com.example.data.repository.AdventureRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.UnifiedRewardDispatcher
import com.example.domain.tracing.NormalizedPoint
import com.example.domain.tracing.TraceCharacterDef
import com.example.domain.tracing.TraceStroke
import com.example.domain.tracing.TraceValidator
import com.example.domain.tracing.TracingFeedback
import com.example.domain.tracing.TracingState
import com.example.feature.tracing.DemoState
import com.example.feature.tracing.TraceUiState
import com.example.feature.tracing.TracingCanvas
import com.example.feature.tracing.isInputAllowed
import com.example.ui.theme.LocalCustomThemeTokens
import com.example.ui.theme.StarGold
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class NameStudioPhase {
    SETUP,
    TRACING,
    COMPLETED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NameStudioScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val soundManager = remember { SoundManager.getInstance(context) }
    val profileRepo = remember { ProfileRepository.getInstance(context) }
    val adventureRepo = remember { AdventureRepository.getInstance(context) }
    val rewardDispatcher = remember { UnifiedRewardDispatcher.getInstance(context) }

    val activeProfile by profileRepo.activeProfileFlow.collectAsState()
    val adventureState by adventureRepo.stateFlow.collectAsState()
    val themeTokens = LocalCustomThemeTokens.current

    val defaultSeedName = remember(activeProfile.id, activeProfile.name) {
        activeProfile.name.filter { it.isLetter() }.take(10).ifBlank { "MAYA" }
    }

    var rawNameInput by remember(defaultSeedName) { mutableStateOf(defaultSeedName) }
    var useTitleCase by remember(activeProfile.ageTier) {
        mutableStateOf(activeProfile.difficultyConfig.defaultTitleCaseName)
    }
    var phase by remember { mutableStateOf(NameStudioPhase.SETUP) }

    // Tracing session state
    var formattedLetters by remember { mutableStateOf<List<CharacterContent>>(emptyList()) }
    var formattedNameDisplay by remember { mutableStateOf("") }
    var activeLetterIndex by remember { mutableIntStateOf(0) }
    var totalErrorsAcrossName by remember { mutableIntStateOf(0) }
    var validator by remember { mutableStateOf<TraceValidator?>(null) }
    var tracingState by remember { mutableStateOf<TracingState?>(null) }
    var demoState by remember { mutableStateOf(DemoState()) }
    var traceUiState by remember { mutableStateOf<TraceUiState>(TraceUiState.ReadyToTrace) }
    var demoJob by remember { mutableStateOf<Job?>(null) }
    var celebrationTrigger by remember { mutableIntStateOf(0) }
    var rewardSummary by remember { mutableStateOf<RewardAwardSummary?>(null) }
    var earnedStars by remember { mutableIntStateOf(3) }

    BackHandler {
        demoJob?.cancel()
        if (phase != NameStudioPhase.SETUP) {
            phase = NameStudioPhase.SETUP
        } else {
            onBack()
        }
    }

    fun formatName(input: String, titleCase: Boolean): String {
        val clean = input.filter { it.isLetter() }.take(10)
        if (clean.isEmpty()) return ""
        return if (titleCase) {
            clean.first().uppercaseChar() + clean.drop(1).lowercase()
        } else {
            clean.uppercase()
        }
    }

    fun runDemoFor(def: TraceCharacterDef) {
        demoJob?.cancel()
        demoJob = scope.launch {
            traceUiState = TraceUiState.Demo
            demoState = DemoState(
                isPlaying = true,
                currentStrokeIndex = 0,
                progress = 0f,
                pointerPos = def.strokes.firstOrNull()?.startPoint
            )
            delay(220)
            for (sIdx in def.strokes.indices) {
                val stroke = def.strokes[sIdx]
                val steps = 34
                for (step in 0..steps) {
                    val p = step / steps.toFloat()
                    demoState = DemoState(
                        isPlaying = true,
                        currentStrokeIndex = sIdx,
                        progress = p,
                        pointerPos = pointAtFraction(stroke, p)
                    )
                    delay(28)
                }
                delay(180)
            }
            val fresh = TraceValidator(TracingState(def), activeProfile.difficultyConfig)
            validator = fresh
            tracingState = fresh.getCurrentState()
            demoState = DemoState(isPlaying = false)
            traceUiState = TraceUiState.ReadyToTrace
        }
    }

    fun loadLetterAt(index: Int, playDemo: Boolean = true) {
        val content = formattedLetters.getOrNull(index) ?: return
        activeLetterIndex = index
        val v = TraceValidator(TracingState(content.traceDefinition), activeProfile.difficultyConfig)
        validator = v
        tracingState = v.getCurrentState()
        soundManager.speak("Trace the letter ${content.displayValue}!")
        if (playDemo) {
            runDemoFor(content.traceDefinition)
        } else {
            demoJob?.cancel()
            demoState = DemoState(isPlaying = false)
            traceUiState = TraceUiState.ReadyToTrace
        }
    }

    fun startTracingSession(nameRaw: String) {
        val display = formatName(nameRaw, useTitleCase)
        if (display.length < 2) return
        val letters = display.mapNotNull { CharacterRepository.findLetter(it) }
        if (letters.isEmpty()) return

        formattedNameDisplay = display
        formattedLetters = letters
        totalErrorsAcrossName = 0
        rewardSummary = null
        phase = NameStudioPhase.TRACING
        loadLetterAt(0, playDemo = true)
    }

    fun handleLetterCompleted(completedState: TracingState) {
        totalErrorsAcrossName += completedState.totalErrorTouches
        val finishedLetter = formattedLetters.getOrNull(activeLetterIndex)
        soundManager.playToneSparkle()

        val nextIdx = activeLetterIndex + 1
        if (nextIdx < formattedLetters.size) {
            traceUiState = TraceUiState.Completed
            soundManager.speak("Great ${finishedLetter?.displayValue ?: ""}! Next letter!")
            scope.launch {
                delay(750)
                if (phase == NameStudioPhase.TRACING) {
                    loadLetterAt(nextIdx, playDemo = false)
                }
            }
        } else {
            traceUiState = TraceUiState.Completed
            val avgErrors = totalErrorsAcrossName.toFloat() / formattedLetters.size.coerceAtLeast(1)
            val stars = when {
                avgErrors <= 2f -> 3
                avgErrors <= 5f -> 2
                else -> 1
            }
            earnedStars = stars
            rewardSummary = rewardDispatcher.awardNameCompletion(formattedNameDisplay, stars)
            celebrationTrigger += 1
            phase = NameStudioPhase.COMPLETED

            val spelled = formattedNameDisplay.toCharArray().joinToString("... ")
            soundManager.playCompletionChimes()
            soundManager.speak("Hooray! $spelled! You traced $formattedNameDisplay!")
        }
    }

    val sanitizedPreview = formatName(rawNameInput, useTitleCase)
    val isNameValid = sanitizedPreview.length in 2..10

    Scaffold(
        topBar = {
            KidsTopBar(
                title = "Trace My Name ✍️",
                onBackClick = {
                    demoJob?.cancel()
                    if (phase != NameStudioPhase.SETUP) {
                        phase = NameStudioPhase.SETUP
                    } else {
                        onBack()
                    }
                },
                onAudioClick = {
                    if (phase == NameStudioPhase.TRACING) {
                        val current = formattedLetters.getOrNull(activeLetterIndex)
                        if (current != null) soundManager.speak("Trace ${current.displayValue} in $formattedNameDisplay!")
                    } else {
                        soundManager.speak("Type your name and trace every single letter to earn stars and treats for Pip!")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (phase) {
                NameStudioPhase.SETUP -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .shadow(6.dp, RoundedCornerShape(26.dp)),
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(2.dp, themeTokens.cardBorder),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(text = activeProfile.avatarEmoji, fontSize = 36.sp)
                                    Column {
                                        Text(
                                            text = "Create Your Name Worksheet",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${activeProfile.ageTier.shortBadge} • ${if (useTitleCase) "Title Case" else "ALL CAPS"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = rawNameInput,
                                    onValueChange = { next ->
                                        rawNameInput = next.filter { it.isLetter() }.take(10)
                                    },
                                    label = { Text("Child's Name (2–10 letters)") },
                                    placeholder = { Text("e.g. Maya or Leo") },
                                    singleLine = true,
                                    isError = rawNameInput.isNotEmpty() && !isNameValid,
                                    supportingText = {
                                        Text(
                                            if (isNameValid) "Ready to trace: $sanitizedPreview"
                                            else "Type 2 to 10 letters like Maya or Leo!"
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { if (isNameValid) startTracingSession(rawNameInput) }
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("name_studio_input")
                                )

                                // Save Name persistently to active learner profile
                                val isAlreadySaved = isNameValid &&
                                    sanitizedPreview.equals(activeProfile.name.trim(), ignoreCase = true)
                                if (isNameValid && !isAlreadySaved) {
                                    OutlinedButton(
                                        onClick = {
                                            profileRepo.updateProfile(activeProfile.copy(name = sanitizedPreview))
                                            soundManager.playCorrectChime()
                                            Toast.makeText(
                                                context,
                                                "Saved \"$sanitizedPreview\" as your name! ✓",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("name_studio_save_name_button")
                                    ) {
                                        Text(
                                            text = "Save \"$sanitizedPreview\" as My Name 💾",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else if (isAlreadySaved) {
                                    Text(
                                        text = "✓ Saved as ${activeProfile.name}'s profile name",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SuccessGreen,
                                        modifier = Modifier.testTag("name_studio_saved_badge")
                                    )
                                }

                                // Letter Casing Toggle Chips
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = !useTitleCase,
                                        onClick = {
                                            soundManager.playButtonTap()
                                            useTitleCase = false
                                        },
                                        label = { Text("ALL CAPS (3–5)", fontWeight = FontWeight.SemiBold) },
                                        modifier = Modifier.testTag("name_case_upper")
                                    )
                                    FilterChip(
                                        selected = useTitleCase,
                                        onClick = {
                                            soundManager.playButtonTap()
                                            useTitleCase = true
                                        },
                                        label = { Text("Title Case (5–7)", fontWeight = FontWeight.SemiBold) },
                                        modifier = Modifier.testTag("name_case_title")
                                    )
                                }

                                // Live Letter Preview Tiles
                                if (sanitizedPreview.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        sanitizedPreview.forEach { ch ->
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = ch.toString(),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }

                                KidsButton(
                                    text = if (isNameValid) "Start Tracing $sanitizedPreview ✨" else "Enter 2–10 Letters",
                                    onClick = {
                                        if (isNameValid) {
                                            soundManager.playButtonTap()
                                            startTracingSession(rawNameInput)
                                        } else {
                                            soundManager.playToneGentlePulse()
                                        }
                                    },
                                    backgroundColor = if (isNameValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isNameValid) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "name_studio_start_button"
                                )
                            }
                        }

                        // Quick Preset Names & Saved Keepsakes
                        val quickNames = remember(activeProfile.name) {
                            listOf(activeProfile.name.filter { it.isLetter() }.take(10), "MAYA", "LEO", "ARIA", "SAM", "ZOE")
                                .filter { it.length in 2..10 }
                                .distinctBy { it.uppercase() }
                                .take(5)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Quick Pick Names ✨",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    quickNames.forEach { preset ->
                                        val formatted = formatName(preset, useTitleCase)
                                        OutlinedButton(
                                            onClick = {
                                                soundManager.playButtonTap()
                                                rawNameInput = preset
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.testTag("name_preset_${preset.lowercase()}")
                                        ) {
                                            Text(text = formatted, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        if (adventureState.completedNames.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 560.dp),
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "My Name Keepsakes 🏅",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        adventureState.completedNames.take(6).forEach { rec ->
                                            Card(
                                                modifier = Modifier
                                                    .clickable {
                                                        rawNameInput = rec.name
                                                        startTracingSession(rec.name)
                                                    }
                                                    .testTag("name_keepsake_${rec.name.lowercase()}"),
                                                shape = RoundedCornerShape(16.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(rec.name, fontWeight = FontWeight.Bold)
                                                    Text("⭐".repeat(rec.stars), fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                NameStudioPhase.TRACING -> {
                    val activeState = tracingState
                    val activeChar = formattedLetters.getOrNull(activeLetterIndex)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Letter Progress Ribbon
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            formattedLetters.forEachIndexed { idx, letterContent ->
                                val isDone = idx < activeLetterIndex
                                val isActive = idx == activeLetterIndex
                                val tileScale by animateFloatAsState(
                                    targetValue = if (isActive) 1.12f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "name_tile_scale"
                                )
                                Box(
                                    modifier = Modifier
                                        .scale(tileScale)
                                        .size(48.dp)
                                        .shadow(if (isActive) 6.dp else 2.dp, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            when {
                                                isDone -> SuccessGreen
                                                isActive -> StarGold
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .testTag("name_ribbon_tile_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isDone) "✓" else letterContent.displayValue,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isDone -> MaterialTheme.colorScheme.onPrimary
                                            isActive -> MaterialTheme.colorScheme.onSurface
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }

                        // Prompt Banner
                        Text(
                            text = if (demoState.isPlaying) {
                                "Watch how to trace '${activeChar?.displayValue ?: ""}'..."
                            } else {
                                "Letter ${activeLetterIndex + 1} of ${formattedLetters.size}: Trace '${activeChar?.displayValue ?: ""}'"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Smooth Tracing Canvas Card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .shadow(8.dp, RoundedCornerShape(28.dp)),
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(2.dp, themeTokens.cardBorder),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            if (activeState != null) {
                                TracingCanvas(
                                    state = activeState,
                                    demoState = demoState,
                                    traceUiState = traceUiState,
                                    onTouchDown = { pt ->
                                        if (!traceUiState.isInputAllowed) return@TracingCanvas
                                        val v = validator ?: return@TracingCanvas
                                        val prev = v.getCurrentState()
                                        val next = v.onTouchDown(pt)
                                        tracingState = next
                                        if (next.feedback == TracingFeedback.START_LOCKED) {
                                            traceUiState = TraceUiState.Tracing
                                            if (prev.feedback != TracingFeedback.START_LOCKED) soundManager.playToneSparkle()
                                        } else if (next.feedback == TracingFeedback.WAITING_FOR_START) {
                                            soundManager.playToneGentlePulse()
                                        }
                                    },
                                    onTouchMove = { pt ->
                                        if (!traceUiState.isInputAllowed) return@TracingCanvas
                                        val v = validator ?: return@TracingCanvas
                                        val prev = v.getCurrentState()
                                        val next = v.onTouchMove(pt)
                                        tracingState = next
                                        if (next.isCharacterCompleted) {
                                            handleLetterCompleted(next)
                                        } else if (next.completedStrokes.size > prev.completedStrokes.size) {
                                            traceUiState = TraceUiState.ReadyToTrace
                                            soundManager.playToneSparkle()
                                        }
                                    },
                                    onTouchUp = {
                                        if (!traceUiState.isInputAllowed) return@TracingCanvas
                                        val v = validator ?: return@TracingCanvas
                                        val prev = v.getCurrentState()
                                        val next = v.onTouchUp()
                                        tracingState = next
                                        if (next.isCharacterCompleted) {
                                            handleLetterCompleted(next)
                                        } else {
                                            traceUiState = TraceUiState.ReadyToTrace
                                            if (next.completedStrokes.size > prev.completedStrokes.size) {
                                                soundManager.playToneSparkle()
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // Action Controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    activeChar?.let { runDemoFor(it.traceDefinition) }
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("name_studio_demo_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Watch Demo")
                                Text("Demo", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    activeChar?.let {
                                        soundManager.playTonePop()
                                        soundManager.speak("${it.displayValue}! ${it.exampleWord}!")
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("name_studio_hear_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear Letter")
                                Text("Hear", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    soundManager.playTonePop()
                                    loadLetterAt(activeLetterIndex, playDemo = false)
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("name_studio_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Clear Letter")
                                Text("Clear", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                NameStudioPhase.COMPLETED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 480.dp)
                                    .shadow(12.dp, RoundedCornerShape(32.dp))
                                    .testTag("name_studio_keepsake_card"),
                                shape = RoundedCornerShape(32.dp),
                                border = BorderStroke(3.dp, StarGold),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = activeProfile.avatarEmoji, fontSize = 38.sp)
                                    }

                                    Text(
                                        text = "Name Superstar! 🎉",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Text(
                                        text = formattedNameDisplay,
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )

                                    Text(
                                        text = "⭐".repeat(earnedStars),
                                        fontSize = 32.sp
                                    )

                                    rewardSummary?.let { summary ->
                                        RewardAwardPill(summary = summary)
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    KidsButton(
                                        text = "Trace Again ✍️",
                                        onClick = {
                                            soundManager.playButtonTap()
                                            startTracingSession(formattedNameDisplay)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "name_studio_trace_again_button"
                                    )

                                    OutlinedButton(
                                        onClick = {
                                            soundManager.playButtonTap()
                                            phase = NameStudioPhase.SETUP
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("name_studio_new_name_button")
                                    ) {
                                        Text("Try Another Name", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (celebrationTrigger > 0) {
                ParticleExplosionEffect(
                    modifier = Modifier.fillMaxSize(),
                    isTriggered = true,
                    triggerKey = celebrationTrigger
                )
            }
        }
    }
}

private fun pointAtFraction(stroke: TraceStroke, fraction: Float): NormalizedPoint {
    val checkpoints = stroke.checkpoints
    if (checkpoints.isEmpty()) return stroke.startPoint
    val idx = (fraction.coerceIn(0f, 1f) * (checkpoints.size - 1)).toInt()
    return checkpoints[idx.coerceIn(0, checkpoints.size - 1)]
}
