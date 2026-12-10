package com.example.feature.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import com.example.core.ads.AdConfig
import com.example.core.ads.AdLoadState
import com.example.core.ads.AdManager
import com.example.core.ads.AdPlacement
import com.example.core.ads.ChildSafeNativeAdCard
import com.example.core.designsystem.components.KidsTopBar
import com.example.data.content.CharacterRepository
import com.example.data.content.PhonicsAndWordsCatalog
import com.example.data.journey.DailyJourneyManager
import com.example.data.model.AgeTier
import com.example.data.model.DayActivityPoint
import com.example.data.repository.AdventureRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.ProgressRepository
import com.example.data.repository.UnifiedRewardDispatcher
import com.example.feature.profile.ProfileEditorDialog
import com.example.ui.theme.StarGold
import kotlin.random.Random

@Composable
fun ParentGateDialog(
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val num1 = remember { Random.nextInt(3, 8) }
    val num2 = remember { Random.nextInt(2, 7) }
    val expectedAnswer = num1 + num2

    var inputAnswer by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Parent Gate",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Grown-Ups Only 🛡️",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Please solve this quick problem to enter Parent Area:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "$num1 + $num2 = ?",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = inputAnswer,
                    onValueChange = {
                        inputAnswer = it.take(3)
                        showError = false
                    },
                    label = { Text("Answer") },
                    isError = showError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("parent_gate_input")
                )
                if (showError) {
                    Text(
                        text = "Incorrect answer. Please try again.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (inputAnswer.trim() == expectedAnswer.toString()) {
                        onSuccess()
                    } else {
                        showError = true
                    }
                },
                modifier = Modifier.testTag("parent_gate_confirm_button")
            ) {
                Text("Enter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentAreaScreen(
    onBack: () -> Unit,
    currentLanguage: String = "en",
    onLanguageChange: (String) -> Unit = {},
    onPracticeCharacter: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val profileRepo = remember { ProfileRepository.getInstance(context) }
    val progressRepo = remember { ProgressRepository.getInstance(context) }
    val adventureRepo = remember { AdventureRepository.getInstance(context) }
    val rewardDispatcher = remember { UnifiedRewardDispatcher.getInstance(context) }

    val profiles by profileRepo.profilesFlow.collectAsState()
    val activeProfile by profileRepo.activeProfileFlow.collectAsState()
    val progressMap by progressRepo.progressFlow.collectAsState()
    val bonusStars by progressRepo.bonusStarsFlow.collectAsState()
    val stickers by progressRepo.stickersFlow.collectAsState()
    val gardenState by progressRepo.gardenFlow.collectAsState()
    val adventureState by adventureRepo.stateFlow.collectAsState()

    var showResetDialog by remember { mutableStateOf(false) }
    var showAddChildDialog by remember { mutableStateOf(false) }

    val totalNumbers = CharacterRepository.numbers.size
    val completedNumbers = CharacterRepository.numbers.count { progressMap[it.id]?.completed == true }
    val numbersPercent = if (totalNumbers > 0) completedNumbers / totalNumbers.toFloat() else 0f

    val totalUpper = CharacterRepository.uppercase.size
    val completedUpper = CharacterRepository.uppercase.count { progressMap[it.id]?.completed == true }
    val upperPercent = if (totalUpper > 0) completedUpper / totalUpper.toFloat() else 0f

    val totalLower = CharacterRepository.lowercase.size
    val completedLower = CharacterRepository.lowercase.count { progressMap[it.id]?.completed == true }
    val lowerPercent = if (totalLower > 0) completedLower / totalLower.toFloat() else 0f

    val totalWordsForTier = PhonicsAndWordsCatalog.wordsForAgeTier(activeProfile.ageTier).size
    val masteredWordsCount = adventureState.masteredWordIds.size
    val wordsPercent = if (totalWordsForTier > 0) (masteredWordsCount / totalWordsForTier.toFloat()).coerceIn(0f, 1f) else 0f

    val weekActivity = remember(adventureState) {
        adventureRepo.buildLast7DaysActivity(adventureState)
    }
    val currentStreak = remember(adventureState) {
        adventureRepo.effectiveCurrentStreak(adventureState)
    }
    val needsPractice = remember(progressMap) {
        DailyJourneyManager.getNeedsPracticeList(progressMap)
    }
    val unlockedStickersCount = stickers.count { it.isUnlocked }
    val totalStars = progressMap.values.sumOf { it.stars } + bonusStars

    Scaffold(
        topBar = {
            KidsTopBar(
                title = "Parent Insights 👨‍👩‍👧",
                onBackClick = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Child Profile Switcher & Age Tier Controls
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Child Profiles",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = { showAddChildDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("parent_add_child_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Child", modifier = Modifier.size(18.dp))
                            Text("Add Child", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(profiles, key = { it.id }) { profile ->
                            FilterChip(
                                selected = profile.id == activeProfile.id,
                                onClick = { rewardDispatcher.switchProfile(profile.id) },
                                label = {
                                    Text(
                                        text = "${profile.avatarEmoji} ${profile.name}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                modifier = Modifier.testTag("parent_profile_chip_${profile.id}")
                            )
                        }
                    }

                    Text(
                        text = "Adaptive Difficulty for ${activeProfile.name}:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AgeTier.entries.forEach { tier ->
                            val selected = activeProfile.ageTier == tier
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        profileRepo.updateProfile(activeProfile.copy(ageTier = tier))
                                    }
                                    .testTag("parent_tier_${tier.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("${tier.emoji} ${tier.shortBadge}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 7-Day Learning Activity Bar Chart
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(22.dp))
                    .testTag("parent_weekly_chart_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "7-Day Activity & Streaks",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "🔥 ${currentStreak}d • Best ${adventureState.longestStreakDays}d",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    WeeklyActivityBarChart(points = weekActivity)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("⭐ Total Stars: $totalStars", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text("✍️ Names Traced: ${adventureState.completedNames.size}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Text(
                text = "${activeProfile.name}'s Skill Mastery",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            ProgressCard("Numbers 0–9", completedNumbers, totalNumbers, numbersPercent, "🔢")
            ProgressCard("Uppercase Letters A–Z", completedUpper, totalUpper, upperPercent, "🔤")
            ProgressCard("Lowercase Letters a–z", completedLower, totalLower, lowerPercent, "🔡")
            ProgressCard("Words Built (Phonics)", masteredWordsCount, totalWordsForTier, wordsPercent, "📖")

            // Phonics Quiz & Achievements Summary
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Phonics Quiz & Garden Growth",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val quiz = adventureState.phonicsQuizStats
                    Text(
                        text = if (quiz.totalAnswered > 0) {
                            "🎯 Phonics Quiz Accuracy: ${quiz.accuracyPercent}% (${quiz.totalCorrect}/${quiz.totalAnswered}) • Best Combo: ${quiz.bestStreak}"
                        } else {
                            "🎯 Phonics Quiz: Not played yet — try Phonics Arcade!"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "⭐ Stickers: $unlockedStickersCount/${stickers.size}")
                        Text(text = "🎁 Trail Chests: ${adventureState.claimedChestIds.size}/4")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "🌱 Plants: ${gardenState.plantsGrown}")
                        Text(text = "🌸 Flowers: ${gardenState.flowersBloomed}")
                    }
                }
            }

            // Needs Practice / Quick Jump Chips
            if (needsPractice.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Needs Practice — Tap to Jump In",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            needsPractice.forEach { char ->
                                Card(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onPracticeCharacter(char.id) }
                                        .testTag("parent_practice_chip_${char.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                ) {
                                    Text(
                                        text = "${char.displayValue} (${char.exampleWord}) ▶",
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Language & Audio Settings Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "🌐 Learning Language / भाषा",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isEn = currentLanguage != "hi"
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onLanguageChange("en") }
                                .testTag("parent_lang_en_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isEn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🇮🇳 English (India)",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isEn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val isHi = currentLanguage == "hi"
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onLanguageChange("hi") }
                                .testTag("parent_lang_hi_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isHi) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🇮🇳 हिन्दी (Hindi)",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isHi) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Child-Safe Families Ad Policy & Live Preview Controls (Grown-Ups Only)
            ParentFamiliesAdComplianceCard()

            // Clearly separated Native Advanced Ad (behind Parent Gate)
            ChildSafeNativeAdCard(
                testTagName = "parent_native_ad_card"
            )

            // Reset Active Profile Progress Section
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = { showResetDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("parent_reset_progress_button")
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = "Reset Progress")
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = "Reset ${activeProfile.name}'s Progress", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddChildDialog) {
        ProfileEditorDialog(
            existing = null,
            onSave = { name, avatar, tier ->
                rewardDispatcher.addAndSwitchProfile(name, avatar, tier)
                showAddChildDialog = false
            },
            onDismiss = { showAddChildDialog = false }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(text = "Reset ${activeProfile.name}'s Progress?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will clear ${activeProfile.name}'s completed lessons, stars, streaks, words, and Pet Pip progress. Other child profiles will stay safe.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        rewardDispatcher.resetActiveProfileAllData()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_reset_progress_button")
                ) {
                    Text("Yes, Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WeeklyActivityBarChart(
    points: List<DayActivityPoint>
) {
    val maxVal = (points.maxOfOrNull { it.count } ?: 1).coerceAtLeast(3)
    val barColor = MaterialTheme.colorScheme.primary
    val todayColor = StarGold
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slotWidth = size.width / points.size
            val barWidth = (slotWidth * 0.46f).coerceAtMost(42f)

            points.forEachIndexed { idx, pt ->
                val cx = slotWidth * idx + slotWidth / 2f
                val left = cx - barWidth / 2f

                // Track pill
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 6f),
                    size = Size(barWidth, size.height - 6f),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )

                if (pt.count > 0) {
                    val frac = (pt.count.toFloat() / maxVal).coerceIn(0.18f, 1f)
                    val h = (size.height - 6f) * frac
                    drawRoundRect(
                        color = if (pt.isToday) todayColor else barColor,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { pt ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${pt.count}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (pt.count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = pt.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (pt.isToday) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(
    title: String,
    completed: Int,
    total: Int,
    percent: Float,
    emoji: String
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${(percent * 100).toInt()}% ($completed / $total)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { percent },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun ParentFamiliesAdComplianceCard() {
    val context = LocalContext.current
    val adManager = remember { AdManager.getInstance(context) }
    val interstitialState by adManager.interstitialState.collectAsState()
    val nativeState by adManager.nativeAdState.collectAsState()

    androidx.compose.runtime.LaunchedEffect(Unit) {
        adManager.preloadInterstitial()
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(20.dp))
            .testTag("parent_ad_safety_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🛡️ Child-Safe Ads",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (AdConfig.isTestMode) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = AdConfig.modeBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (AdConfig.isTestMode) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("parent_ad_mode_badge")
                    )
                }
            }
            Text(
                text = "Configured strictly for Google Play Families: Non-personalized (TFCD + TFUA), G-rated content only, and Advertising ID (AD_ID) removed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "✅ Interstitial Ads: Active at post-lesson breaks only (3-min cooldown) • ${formatAdState(interstitialState)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "✅ Native Advanced Ads: Active in clearly labeled parent & settings footers • ${formatAdState(nativeState)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "🚫 App Open Ads: Disabled (Prohibited by Google Play Families Policy for child-directed apps)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (AdConfig.showDeveloperTestControls) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            adManager.showSafeTransitionAd(
                                placement = AdPlacement.PARENT_PREVIEW_TEST,
                                bypassCooldown = true
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("parent_test_interstitial_button")
                    ) {
                        Text("Test Interstitial", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { adManager.loadNativeAd(forceRefresh = true) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("parent_refresh_native_button")
                    ) {
                        Text("Reload Native Ad", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun formatAdState(state: AdLoadState): String = when (state) {
    AdLoadState.Idle -> "Idle"
    AdLoadState.Loading -> "Loading…"
    AdLoadState.Ready -> "Ready"
    is AdLoadState.Failed -> "Unavailable (${state.message})"
}
