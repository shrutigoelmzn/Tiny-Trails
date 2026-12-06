package com.example.feature.phonics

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.content.PhonicsAndWordsCatalog
import com.example.data.content.PhonicsLetterItem
import com.example.data.model.AgeTier
import com.example.data.model.RewardAwardSummary
import com.example.data.repository.ProfileRepository
import com.example.data.repository.UnifiedRewardDispatcher
import com.example.ui.theme.BalloonBlue
import com.example.ui.theme.BalloonGreen
import com.example.ui.theme.BalloonPurple
import com.example.ui.theme.BalloonRed
import com.example.ui.theme.BalloonYellow
import com.example.ui.theme.LocalCustomThemeTokens
import com.example.ui.theme.StarGold
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PhonicsMode {
    SOUNDBOARD,
    QUIZ
}

private data class PhonicsQuestion(
    val target: PhonicsLetterItem,
    val options: List<PhonicsLetterItem>
)

@Composable
fun PhonicsArcadeScreen(
    initialQuizMode: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val soundManager = remember { SoundManager.getInstance(context) }
    val profileRepo = remember { ProfileRepository.getInstance(context) }
    val rewardDispatcher = remember { UnifiedRewardDispatcher.getInstance(context) }

    val activeProfile by profileRepo.activeProfileFlow.collectAsState()
    val themeTokens = LocalCustomThemeTokens.current
    val showDualCase = activeProfile.ageTier == AgeTier.KINDERGARTEN_5_7
    val choiceCount = activeProfile.difficultyConfig.quizChoiceCount

    var mode by remember { mutableStateOf(if (initialQuizMode) PhonicsMode.QUIZ else PhonicsMode.SOUNDBOARD) }

    // Soundboard state
    var highlightedLetter by remember { mutableStateOf(PhonicsAndWordsCatalog.PHONICS_LETTERS.first()) }
    var lastTappedLetter by remember { mutableStateOf<Char?>(null) }

    // Quiz state
    val totalQuestions = 5
    var quizQuestions by remember { mutableStateOf(generateQuizRound(totalQuestions, choiceCount)) }
    var currentQIndex by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var currentCombo by remember { mutableIntStateOf(0) }
    var bestRoundCombo by remember { mutableIntStateOf(0) }
    var selectedCorrectLetter by remember { mutableStateOf<Char?>(null) }
    var wrongTapLetter by remember { mutableStateOf<Char?>(null) }
    var isAdvancing by remember { mutableStateOf(false) }
    var quizFinished by remember { mutableStateOf(false) }
    var rewardSummary by remember { mutableStateOf<RewardAwardSummary?>(null) }
    var celebrationTrigger by remember { mutableIntStateOf(0) }

    val padAccents = remember {
        listOf(BalloonRed, BalloonBlue, BalloonGreen, BalloonYellow, BalloonPurple)
    }

    fun speakQuestion(q: PhonicsQuestion) {
        soundManager.speak("Find the letter that makes the ${q.target.spokenPhoneme} sound, like ${q.target.exampleWord}!")
    }

    fun startFreshQuiz() {
        quizQuestions = generateQuizRound(totalQuestions, choiceCount)
        currentQIndex = 0
        score = 0
        currentCombo = 0
        bestRoundCombo = 0
        selectedCorrectLetter = null
        wrongTapLetter = null
        isAdvancing = false
        quizFinished = false
        rewardSummary = null
    }

    LaunchedEffect(mode, currentQIndex, quizFinished) {
        if (mode == PhonicsMode.QUIZ && !quizFinished) {
            quizQuestions.getOrNull(currentQIndex)?.let { q ->
                delay(220)
                speakQuestion(q)
            }
        }
    }

    Scaffold(
        topBar = {
            KidsTopBar(
                title = "Phonics Arcade 🎵",
                onBackClick = onBack,
                onAudioClick = {
                    if (mode == PhonicsMode.SOUNDBOARD) {
                        soundManager.speak("Tap any letter pad to hear its musical chime and phonics sound!")
                    } else {
                        quizQuestions.getOrNull(currentQIndex)?.let { speakQuestion(it) }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode Toggle Pill (Soundboard vs Sound Quiz)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModeTabButton(
                        title = "Soundboard 🎹",
                        selected = mode == PhonicsMode.SOUNDBOARD,
                        onClick = {
                            soundManager.playButtonTap()
                            mode = PhonicsMode.SOUNDBOARD
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phonics_tab_soundboard")
                    )
                    ModeTabButton(
                        title = "Sound Quiz 🎯",
                        selected = mode == PhonicsMode.QUIZ,
                        onClick = {
                            soundManager.playButtonTap()
                            if (quizFinished) startFreshQuiz()
                            mode = PhonicsMode.QUIZ
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phonics_tab_quiz")
                    )
                }

                when (mode) {
                    PhonicsMode.SOUNDBOARD -> {
                        // Active Letter Showcase Banner
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(5.dp, RoundedCornerShape(24.dp))
                                .clickable {
                                    soundManager.playChimeSparkle(highlightedLetter.chimeFreqHz)
                                    soundManager.speak("${highlightedLetter.upper} says ${highlightedLetter.spokenPhoneme}, like ${highlightedLetter.exampleWord}!")
                                }
                                .testTag("phonics_showcase_card"),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(2.dp, themeTokens.cardBorder),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(text = highlightedLetter.emoji, fontSize = 48.sp)
                                    Column {
                                        Text(
                                            text = if (showDualCase) "${highlightedLetter.upper}${highlightedLetter.lower}" else highlightedLetter.upper,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Sound ${highlightedLetter.phonemeDisplay} • ${highlightedLetter.exampleWord}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Hear Letter Sound",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Musical A-Z Soundboard Pad Grid
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 82.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(PhonicsAndWordsCatalog.PHONICS_LETTERS, key = { it.letter }) { item ->
                                val idx = item.letter - 'A'
                                val accent = padAccents[idx % padAccents.size]
                                val isActive = lastTappedLetter == item.letter
                                val padScale by animateFloatAsState(
                                    targetValue = if (isActive) 1.09f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "pad_bounce"
                                )

                                Card(
                                    modifier = Modifier
                                        .scale(padScale)
                                        .height(92.dp)
                                        .shadow(if (isActive) 6.dp else 2.dp, RoundedCornerShape(20.dp))
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            highlightedLetter = item
                                            lastTappedLetter = item.letter
                                            soundManager.playChimeSparkle(item.chimeFreqHz)
                                            soundManager.speak("${item.upper} says ${item.spokenPhoneme}, like ${item.exampleWord}!")
                                            scope.launch {
                                                delay(260)
                                                if (lastTappedLetter == item.letter) lastTappedLetter = null
                                            }
                                        }
                                        .testTag("soundboard_pad_${item.upper}"),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(2.dp, accent.copy(alpha = 0.55f)),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = if (showDualCase) "${item.upper}${item.lower}" else item.upper,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accent
                                        )
                                        Text(
                                            text = "${item.emoji} ${item.phonemeDisplay}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    PhonicsMode.QUIZ -> {
                        if (!quizFinished) {
                            val currentQ = quizQuestions.getOrNull(currentQIndex)
                            if (currentQ != null) {
                                // Quiz Progress & Combo Header
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Question ${currentQIndex + 1} of $totalQuestions",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (currentCombo >= 2) "🔥 $currentCombo Combo! • ⭐ $score" else "⭐ Score: $score",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (currentQIndex.toFloat()) / totalQuestions },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }

                                // Audio Prompt Card
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(6.dp, RoundedCornerShape(26.dp))
                                        .clickable { speakQuestion(currentQ) }
                                        .testTag("quiz_prompt_card"),
                                    shape = RoundedCornerShape(26.dp),
                                    border = BorderStroke(2.dp, themeTokens.cardBorder),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(text = currentQ.target.emoji, fontSize = 54.sp)
                                        Text(
                                            text = "Which letter makes ${currentQ.target.phonemeDisplay}?",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Hint: Starts '${currentQ.target.exampleWord}' • Tap to hear again 🔊",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }

                                // Adaptive Choice Grid (3 big tiles for Ages 3-5, 4 tiles for Ages 5-7)
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(if (choiceCount <= 3) 3 else 2),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(currentQ.options, key = { it.letter }) { option ->
                                        val isCorrectPicked = selectedCorrectLetter == option.letter
                                        val isWrongPicked = wrongTapLetter == option.letter
                                        val cardScale by animateFloatAsState(
                                            targetValue = when {
                                                isCorrectPicked -> 1.08f
                                                isWrongPicked -> 0.92f
                                                else -> 1f
                                            },
                                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                            label = "quiz_option_scale"
                                        )

                                        Card(
                                            modifier = Modifier
                                                .scale(cardScale)
                                                .height(128.dp)
                                                .shadow(5.dp, RoundedCornerShape(26.dp))
                                                .clip(RoundedCornerShape(26.dp))
                                                .clickable(enabled = !isAdvancing) {
                                                    if (option.letter == currentQ.target.letter) {
                                                        isAdvancing = true
                                                        selectedCorrectLetter = option.letter
                                                        wrongTapLetter = null
                                                        score += 1
                                                        currentCombo += 1
                                                        bestRoundCombo = maxOf(bestRoundCombo, currentCombo)
                                                        soundManager.playToneSparkle()
                                                        soundManager.speak("Yes! ${option.upper} says ${option.spokenPhoneme}, like ${option.exampleWord}!")

                                                        scope.launch {
                                                            delay(950)
                                                            selectedCorrectLetter = null
                                                            isAdvancing = false
                                                            if (currentQIndex + 1 < totalQuestions) {
                                                                currentQIndex += 1
                                                            } else {
                                                                rewardSummary = rewardDispatcher.awardPhonicsQuizCompletion(
                                                                    answered = totalQuestions,
                                                                    correct = score,
                                                                    bestRoundStreak = bestRoundCombo
                                                                )
                                                                celebrationTrigger += 1
                                                                quizFinished = true
                                                                soundManager.playCompletionChimes()
                                                                soundManager.speak("Woohoo! You finished the Phonics Quiz with $score out of $totalQuestions!")
                                                            }
                                                        }
                                                    } else {
                                                        currentCombo = 0
                                                        wrongTapLetter = option.letter
                                                        soundManager.playToneGentlePulse()
                                                        soundManager.speak("That's ${option.upper}! Try listening again for ${currentQ.target.spokenPhoneme}!")
                                                        scope.launch {
                                                            delay(600)
                                                            if (wrongTapLetter == option.letter) wrongTapLetter = null
                                                        }
                                                    }
                                                }
                                                .testTag("quiz_option_${option.upper}"),
                                            shape = RoundedCornerShape(26.dp),
                                            border = BorderStroke(
                                                width = if (isCorrectPicked || isWrongPicked) 3.dp else 2.dp,
                                                color = when {
                                                    isCorrectPicked -> SuccessGreen
                                                    isWrongPicked -> MaterialTheme.colorScheme.error
                                                    else -> themeTokens.cardBorder
                                                }
                                            ),
                                            colors = CardDefaults.cardColors(
                                                containerColor = when {
                                                    isCorrectPicked -> SuccessGreen.copy(alpha = 0.20f)
                                                    isWrongPicked -> MaterialTheme.colorScheme.errorContainer
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (showDualCase) "${option.upper}${option.lower}" else option.upper,
                                                    style = MaterialTheme.typography.displayMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = when {
                                                        isCorrectPicked -> SuccessGreen
                                                        isWrongPicked -> MaterialTheme.colorScheme.error
                                                        else -> MaterialTheme.colorScheme.primary
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Quiz Finished Celebration Card
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                ) {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 460.dp)
                                            .shadow(10.dp, RoundedCornerShape(32.dp))
                                            .testTag("quiz_completed_card"),
                                        shape = RoundedCornerShape(32.dp),
                                        border = BorderStroke(3.dp, StarGold),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text("🏆🎵", fontSize = 56.sp)
                                            Text(
                                                text = "Phonics Champion!",
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "You matched $score of $totalQuestions sounds! Best streak: $bestRoundCombo 🔥",
                                                style = MaterialTheme.typography.bodyLarge,
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            rewardSummary?.let { RewardAwardPill(summary = it) }

                                            Spacer(modifier = Modifier.height(4.dp))

                                            KidsButton(
                                                text = "Play Again 🎯",
                                                onClick = {
                                                    soundManager.playButtonTap()
                                                    startFreshQuiz()
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                testTag = "quiz_play_again_button"
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    soundManager.playButtonTap()
                                                    mode = PhonicsMode.SOUNDBOARD
                                                },
                                                shape = RoundedCornerShape(24.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                                    .testTag("quiz_go_soundboard_button")
                                            ) {
                                                Text("Explore Soundboard 🎹", fontWeight = FontWeight.SemiBold)
                                            }
                                        }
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

@Composable
private fun ModeTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun generateQuizRound(count: Int, choiceCount: Int): List<PhonicsQuestion> {
    val pool = PhonicsAndWordsCatalog.PHONICS_LETTERS.shuffled()
    val targets = pool.take(count)
    return targets.map { target ->
        val distractors = PhonicsAndWordsCatalog.PHONICS_LETTERS
            .filter { it.letter != target.letter }
            .shuffled()
            .take((choiceCount - 1).coerceAtLeast(2))
        PhonicsQuestion(
            target = target,
            options = (listOf(target) + distractors).shuffled()
        )
    }
}
