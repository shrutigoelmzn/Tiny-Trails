package com.example.feature.wordbuilder

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.SoundManager
import com.example.core.designsystem.components.KidsButton
import com.example.core.designsystem.components.KidsTopBar
import com.example.core.designsystem.components.ParticleExplosionEffect
import com.example.core.designsystem.components.RewardAwardPill
import com.example.data.content.CharacterRepository
import com.example.data.content.PhonicsAndWordsCatalog
import com.example.data.content.WordCategory
import com.example.data.content.WordLesson
import com.example.data.model.AgeTier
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

@Composable
fun WordBuilderScreen(
    initialWordId: String? = null,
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

    var selectedCategory by remember { mutableStateOf<WordCategory?>(null) }
    var activeWord by remember { mutableStateOf<WordLesson?>(null) }
    var letterContents by remember { mutableStateOf<List<CharacterContent>>(emptyList()) }
    var activeLetterIdx by remember { mutableIntStateOf(0) }
    var totalErrors by remember { mutableIntStateOf(0) }
    var validator by remember { mutableStateOf<TraceValidator?>(null) }
    var tracingState by remember { mutableStateOf<TracingState?>(null) }
    var demoState by remember { mutableStateOf(DemoState()) }
    var traceUiState by remember { mutableStateOf<TraceUiState>(TraceUiState.ReadyToTrace) }
    var demoJob by remember { mutableStateOf<Job?>(null) }

    var blendingHighlightIdx by remember { mutableIntStateOf(-1) }
    var isWordCompleted by remember { mutableStateOf(false) }
    var celebrationTrigger by remember { mutableIntStateOf(0) }
    var rewardSummary by remember { mutableStateOf<RewardAwardSummary?>(null) }
    var earnedStars by remember { mutableIntStateOf(3) }

    val availableWords = remember(activeProfile.ageTier, selectedCategory) {
        PhonicsAndWordsCatalog.wordsForAgeTier(activeProfile.ageTier, selectedCategory)
    }

    val availableCategories = remember(activeProfile.ageTier) {
        if (activeProfile.ageTier == AgeTier.KINDERGARTEN_5_7) {
            WordCategory.entries.toList()
        } else {
            listOf(WordCategory.ANIMALS, WordCategory.NATURE, WordCategory.EVERYDAY)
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
            delay(200)
            for (sIdx in def.strokes.indices) {
                val stroke = def.strokes[sIdx]
                val steps = 32
                for (step in 0..steps) {
                    val p = step / steps.toFloat()
                    demoState = DemoState(
                        isPlaying = true,
                        currentStrokeIndex = sIdx,
                        progress = p,
                        pointerPos = wordPointAtFraction(stroke, p)
                    )
                    delay(26)
                }
                delay(160)
            }
            val v = TraceValidator(TracingState(def), activeProfile.difficultyConfig)
            validator = v
            tracingState = v.getCurrentState()
            demoState = DemoState(isPlaying = false)
            traceUiState = TraceUiState.ReadyToTrace
        }
    }

    fun loadLetter(word: WordLesson, idx: Int, playDemo: Boolean) {
        val letter = letterContents.getOrNull(idx) ?: return
        activeLetterIdx = idx
        val v = TraceValidator(TracingState(letter.traceDefinition), activeProfile.difficultyConfig)
        validator = v
        tracingState = v.getCurrentState()
        val phoneme = word.letterPhonemes.getOrElse(idx) { letter.displayValue }
        soundManager.speak("${letter.displayValue} says $phoneme!")
        if (playDemo) {
            runDemoFor(letter.traceDefinition)
        } else {
            demoJob?.cancel()
            demoState = DemoState(isPlaying = false)
            traceUiState = TraceUiState.ReadyToTrace
        }
    }

    fun startWord(word: WordLesson) {
        demoJob?.cancel()
        val useLower = activeProfile.ageTier == AgeTier.KINDERGARTEN_5_7
        val letters = word.word.mapIndexedNotNull { idx, ch ->
            val targetChar = if (useLower && idx > 0) ch.lowercaseChar() else ch.uppercaseChar()
            CharacterRepository.findLetter(targetChar)
        }
        if (letters.isEmpty()) return

        activeWord = word
        letterContents = letters
        totalErrors = 0
        isWordCompleted = false
        blendingHighlightIdx = -1
        rewardSummary = null
        loadLetter(word, 0, playDemo = true)
    }

    LaunchedEffect(initialWordId) {
        if (!initialWordId.isNullOrBlank()) {
            PhonicsAndWordsCatalog.findWordById(initialWordId)?.let { startWord(it) }
        }
    }

    BackHandler {
        demoJob?.cancel()
        if (activeWord != null && initialWordId.isNullOrBlank()) {
            activeWord = null
        } else {
            onBack()
        }
    }

    fun handleLetterFinished(completedState: TracingState) {
        val word = activeWord ?: return
        totalErrors += completedState.totalErrorTouches
        soundManager.playToneSparkle()

        val nextIdx = activeLetterIdx + 1
        if (nextIdx < letterContents.size) {
            traceUiState = TraceUiState.Completed
            val phoneme = word.letterPhonemes.getOrElse(activeLetterIdx) { "" }
            soundManager.speak("$phoneme! Awesome!")
            scope.launch {
                delay(650)
                if (activeWord?.id == word.id) {
                    loadLetter(word, nextIdx, playDemo = false)
                }
            }
        } else {
            traceUiState = TraceUiState.Completed
            val avgErr = totalErrors.toFloat() / letterContents.size.coerceAtLeast(1)
            val stars = when {
                avgErr <= 2f -> 3
                avgErr <= 5f -> 2
                else -> 1
            }
            earnedStars = stars
            rewardSummary = rewardDispatcher.awardWordCompletion(word.id, stars)
            soundManager.playCompletionChimes()

            // Animated phonics blending wave across tiles
            scope.launch {
                val blendSpeech = word.letterPhonemes.joinToString("... ") + "... ${word.word}!"
                soundManager.speak(blendSpeech)
                for (i in letterContents.indices) {
                    blendingHighlightIdx = i
                    soundManager.playStarEarnedSound(i.coerceAtMost(2))
                    delay(280)
                }
                blendingHighlightIdx = -1
                celebrationTrigger += 1
                isWordCompleted = true
            }
        }
    }

    Scaffold(
        topBar = {
            KidsTopBar(
                title = activeWord?.let { "Word: ${it.word} ${it.emoji}" } ?: "Word Builder 📖",
                onBackClick = {
                    demoJob?.cancel()
                    if (activeWord != null && initialWordId.isNullOrBlank()) {
                        activeWord = null
                    } else {
                        onBack()
                    }
                },
                onAudioClick = {
                    val word = activeWord
                    if (word != null) {
                        soundManager.speak("${word.word}! ${word.spokenHint}")
                    } else {
                        soundManager.speak("Pick a picture word to trace its letters and hear the sounds blend together!")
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
            val word = activeWord
            if (word == null) {
                // Word Pack Selection View
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Trace & Blend Words!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${adventureState.masteredWordIds.size} of ${availableWords.size} mastered • ${activeProfile.ageTier.shortBadge}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Text("📚", fontSize = 36.sp)
                        }
                    }

                    // Category Filter Row
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = {
                                    soundManager.playButtonTap()
                                    selectedCategory = null
                                },
                                label = { Text("All Words", fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier.testTag("word_cat_all")
                            )
                        }
                        items(availableCategories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    soundManager.playButtonTap()
                                    selectedCategory = cat
                                },
                                label = { Text("${cat.emoji} ${cat.title}", fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier.testTag("word_cat_${cat.name.lowercase()}")
                            )
                        }
                    }

                    // Words Grid
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 152.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(availableWords, key = { it.id }) { item ->
                            val isMastered = adventureState.masteredWordIds.contains(item.id)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(5.dp, RoundedCornerShape(24.dp))
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable {
                                        soundManager.playButtonTap()
                                        startWord(item)
                                    }
                                    .testTag("word_card_${item.id}"),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(
                                    width = if (isMastered) 2.5.dp else 1.5.dp,
                                    color = if (isMastered) SuccessGreen else themeTokens.cardBorder
                                ),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = item.emoji,
                                            fontSize = 44.sp,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                        if (isMastered) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(SuccessGreen),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Text(
                                        text = item.word,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = item.letterPhonemes.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!isWordCompleted) {
                // Active Sequential Word Tracing Stage
                val activeState = tracingState
                val currentLetter = letterContents.getOrNull(activeLetterIdx)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Word Picture & Blending Slots Header
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.5.dp, themeTokens.cardBorder),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = word.emoji, fontSize = 46.sp)

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                letterContents.forEachIndexed { idx, letter ->
                                    val isDone = idx < activeLetterIdx || blendingHighlightIdx >= 0
                                    val isActive = idx == activeLetterIdx || idx == blendingHighlightIdx
                                    val slotScale by animateFloatAsState(
                                        targetValue = if (isActive) 1.14f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "word_slot_scale"
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .scale(slotScale)
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    when {
                                                        idx == blendingHighlightIdx -> StarGold
                                                        isDone -> SuccessGreen
                                                        isActive -> StarGold
                                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                                    }
                                                )
                                                .testTag("word_slot_$idx"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = letter.displayValue,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDone && idx != blendingHighlightIdx) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = word.letterPhonemes.getOrElse(idx) { "" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable {
                                        soundManager.playTonePop()
                                        soundManager.speak("${word.letterPhonemes.joinToString("... ")}... ${word.word}!")
                                    }
                                    .testTag("word_hear_blend_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Hear Word Blending",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    // Smooth Tracing Canvas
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
                                        handleLetterFinished(next)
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
                                        handleLetterFinished(next)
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

                    // Bottom Helper Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { currentLetter?.let { runDemoFor(it.traceDefinition) } },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("word_demo_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Watch Demo")
                            Text("Demo", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                soundManager.playTonePop()
                                loadLetter(word, activeLetterIdx, playDemo = false)
                            },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("word_clear_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Clear")
                            Text("Clear", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                // Word Completed Celebration Card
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
                                .testTag("word_completed_card"),
                            shape = RoundedCornerShape(32.dp),
                            border = BorderStroke(3.dp, StarGold),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(text = word.emoji, fontSize = 68.sp)
                                Text(
                                    text = word.word,
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = word.spokenHint,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(text = "⭐".repeat(earnedStars), fontSize = 32.sp)

                                rewardSummary?.let { RewardAwardPill(summary = it) }

                                Spacer(modifier = Modifier.height(6.dp))

                                val nextWord = remember(word, availableWords) {
                                    val idx = availableWords.indexOfFirst { it.id == word.id }
                                    if (idx != -1 && idx + 1 < availableWords.size) availableWords[idx + 1]
                                    else availableWords.firstOrNull { it.id != word.id }
                                }

                                if (nextWord != null) {
                                    KidsButton(
                                        text = "Next Word: ${nextWord.word} ${nextWord.emoji}",
                                        onClick = {
                                            soundManager.playButtonTap()
                                            startWord(nextWord)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "word_next_button"
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        soundManager.playButtonTap()
                                        if (!initialWordId.isNullOrBlank()) onBack() else activeWord = null
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("word_all_words_button")
                                ) {
                                    Text(
                                        text = if (!initialWordId.isNullOrBlank()) "Back to Trail" else "Choose Another Word",
                                        fontWeight = FontWeight.SemiBold
                                    )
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

private fun wordPointAtFraction(stroke: TraceStroke, fraction: Float): NormalizedPoint {
    val checkpoints = stroke.checkpoints
    if (checkpoints.isEmpty()) return stroke.startPoint
    val idx = (fraction.coerceIn(0f, 1f) * (checkpoints.size - 1)).toInt()
    return checkpoints[idx.coerceIn(0, checkpoints.size - 1)]
}
