package com.example.feature.trail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.content.TrailMapCatalog
import com.example.data.content.TrailNode
import com.example.data.content.TrailNodeType
import com.example.data.model.RewardAwardSummary
import com.example.data.repository.AdventureRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.ProgressRepository
import com.example.data.repository.UnifiedRewardDispatcher
import com.example.ui.theme.LocalCustomThemeTokens
import com.example.ui.theme.StarGold
import com.example.ui.theme.SuccessGreen

@Composable
fun AdventureTrailScreen(
    onBack: () -> Unit,
    onOpenCharacter: (String) -> Unit,
    onOpenWord: (String) -> Unit,
    onOpenNameStudio: () -> Unit,
    onOpenPhonicsQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val soundManager = remember { SoundManager.getInstance(context) }
    val profileRepo = remember { ProfileRepository.getInstance(context) }
    val progressRepo = remember { ProgressRepository.getInstance(context) }
    val adventureRepo = remember { AdventureRepository.getInstance(context) }
    val rewardDispatcher = remember { UnifiedRewardDispatcher.getInstance(context) }

    val activeProfile by profileRepo.activeProfileFlow.collectAsState()
    val progressMap by progressRepo.progressFlow.collectAsState()
    val adventureState by adventureRepo.stateFlow.collectAsState()
    val themeTokens = LocalCustomThemeTokens.current

    val effectiveStreak = remember(adventureState) {
        adventureRepo.effectiveCurrentStreak(adventureState)
    }
    val weekDays = remember(adventureState) {
        adventureRepo.buildLast7DaysActivity(adventureState)
    }
    val practicedToday = remember(weekDays) {
        weekDays.lastOrNull()?.count?.let { it > 0 } == true
    }

    var chestCelebrationCount by remember { mutableIntStateOf(0) }
    var openedChestReward by remember { mutableStateOf<Pair<TrailNode, RewardAwardSummary>?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "trail_pulse")
    val activePulse by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "active_node_scale"
    )

    fun isNodeCompleted(node: TrailNode): Boolean {
        return when (node.type) {
            TrailNodeType.CHARACTER -> progressMap[node.targetId]?.completed == true
            TrailNodeType.WORD -> adventureState.masteredWordIds.contains(node.targetId)
            TrailNodeType.NAME_STUDIO -> adventureState.completedNames.isNotEmpty()
            TrailNodeType.PHONICS_QUIZ -> adventureState.phonicsQuizStats.totalAnswered >= 5
            TrailNodeType.TREASURE_CHEST -> adventureState.claimedChestIds.contains(node.id)
        }
    }

    // Flatten node unlock progression: node 0 is always unlocked; each subsequent node unlocks
    // once the prior node is completed (or if it's a treasure chest whose chapter tasks are done).
    val allNodesFlat = remember { TrailMapCatalog.CHAPTERS.flatMap { it.nodes } }
    val firstIncompleteId = remember(progressMap, adventureState) {
        allNodesFlat.firstOrNull { !isNodeCompleted(it) }?.id
    }

    Scaffold(
        topBar = {
            KidsTopBar(
                title = "Adventure Trail 🗺️",
                onBackClick = onBack,
                onAudioClick = {
                    soundManager.speak("Follow the glowing stepping stones to unlock golden treasure chests filled with stars and treats for Pip!")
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Daily Streak Banner & 7-Day Tracker
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(6.dp, RoundedCornerShape(26.dp))
                            .testTag("trail_streak_banner"),
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(2.dp, themeTokens.cardBorder),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = "🔥", fontSize = 26.sp)
                                    }
                                    Column {
                                        Text(
                                            text = if (effectiveStreak > 0) "$effectiveStreak-Day Learning Streak!" else "Start Your Streak Today!",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = if (practicedToday) {
                                                "Today's goal complete! Best: ${adventureState.longestStreakDays}d 🌟"
                                            } else {
                                                "Finish 1 activity today to light up your flame!"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }

                            // 7-Day Sun/Flame Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                weekDays.forEach { day ->
                                    val lit = day.count > 0
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        lit -> StarGold
                                                        day.isToday -> MaterialTheme.colorScheme.surface
                                                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (lit) "🔥" else if (day.isToday) "✨" else "·",
                                                fontSize = 15.sp
                                            )
                                        }
                                        Text(
                                            text = day.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Chapters & Stepping Stones
                TrailMapCatalog.CHAPTERS.forEach { chapter ->
                    item(key = chapter.id) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(text = chapter.emoji, fontSize = 32.sp)
                                Column {
                                    Text(
                                        text = chapter.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = chapter.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    itemsIndexed(chapter.nodes, key = { _, n -> n.id }) { idx, node ->
                        val completed = isNodeCompleted(node)
                        val isCurrent = node.id == firstIncompleteId
                        val flatIdx = allNodesFlat.indexOfFirst { it.id == node.id }
                        val prevCompleted = flatIdx <= 0 || isNodeCompleted(allNodesFlat[flatIdx - 1])
                        val isUnlocked = completed || isCurrent || prevCompleted

                        val alignment = when {
                            node.type == TrailNodeType.TREASURE_CHEST -> Alignment.CenterHorizontally
                            idx % 3 == 0 -> Alignment.Start
                            idx % 3 == 1 -> Alignment.CenterHorizontally
                            else -> Alignment.End
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = alignment
                        ) {
                            SteppingStoneCard(
                                node = node,
                                isCompleted = completed,
                                isCurrent = isCurrent,
                                isUnlocked = isUnlocked,
                                avatarEmoji = activeProfile.avatarEmoji,
                                pulseScale = if (isCurrent) activePulse else 1f,
                                onClick = {
                                    if (!isUnlocked) {
                                        soundManager.playToneGentlePulse()
                                        soundManager.speak("Finish the glowing step first to unlock ${node.title}!")
                                        return@SteppingStoneCard
                                    }
                                    soundManager.playButtonTap()
                                    when (node.type) {
                                        TrailNodeType.CHARACTER -> onOpenCharacter(node.targetId)
                                        TrailNodeType.WORD -> onOpenWord(node.targetId)
                                        TrailNodeType.NAME_STUDIO -> onOpenNameStudio()
                                        TrailNodeType.PHONICS_QUIZ -> onOpenPhonicsQuiz()
                                        TrailNodeType.TREASURE_CHEST -> {
                                            if (!completed) {
                                                val reward = rewardDispatcher.awardTreasureChest(
                                                    chestId = node.id,
                                                    bonusStars = node.bonusStars,
                                                    bonusTreats = node.bonusTreats
                                                )
                                                if (reward != null) {
                                                    chestCelebrationCount += 1
                                                    openedChestReward = node to reward
                                                    soundManager.playCompletionChimes()
                                                    soundManager.speak("Hooray! You opened the ${node.title} and won ${reward.starsAdded} stars and ${reward.treatsAdded} treats for Pip!")
                                                }
                                            } else {
                                                soundManager.speak("You already opened the ${node.title}! Great exploring!")
                                            }
                                        }
                                    }
                                }
                            )

                            // Connector stepping dots beneath non-chest stones
                            if (idx < chapter.nodes.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        repeat(2) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (completed) SuccessGreen.copy(alpha = 0.7f)
                                                        else MaterialTheme.colorScheme.outlineVariant
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }

            if (chestCelebrationCount > 0) {
                ParticleExplosionEffect(
                    modifier = Modifier.fillMaxSize(),
                    isTriggered = true,
                    triggerKey = chestCelebrationCount
                )
            }
        }
    }

    openedChestReward?.let { (chestNode, summary) ->
        AlertDialog(
            onDismissRequest = { openedChestReward = null },
            title = {
                Text(
                    text = "${chestNode.title} Opened! 🎉",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = "🎁✨", fontSize = 54.sp)
                    Text(
                        text = "Awesome exploring, ${activeProfile.name}!",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    RewardAwardPill(summary = summary)
                }
            },
            confirmButton = {
                KidsButton(
                    text = "Yay! Keep Going",
                    onClick = { openedChestReward = null },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "trail_chest_dialog_ok"
                )
            }
        )
    }
}

@Composable
private fun SteppingStoneCard(
    node: TrailNode,
    isCompleted: Boolean,
    isCurrent: Boolean,
    isUnlocked: Boolean,
    avatarEmoji: String,
    pulseScale: Float,
    onClick: () -> Unit
) {
    val isChest = node.type == TrailNodeType.TREASURE_CHEST
    val containerColor = when {
        isChest && isUnlocked && !isCompleted -> StarGold.copy(alpha = 0.30f)
        isCompleted -> MaterialTheme.colorScheme.surface
        isCurrent -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
    val borderColor = when {
        isCurrent -> StarGold
        isCompleted -> SuccessGreen
        isChest && isUnlocked -> StarGold
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .scale(pulseScale)
            .width(if (isChest) 270.dp else 236.dp)
            .shadow(if (isCurrent) 8.dp else 3.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("trail_node_${node.id}"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(if (isCurrent || isChest) 2.5.dp else 1.5.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isCompleted -> SuccessGreen.copy(alpha = 0.16f)
                            isCurrent -> MaterialTheme.colorScheme.surface
                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (!isUnlocked) "🔒" else node.emoji,
                    fontSize = 26.sp
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        isChest && isCompleted -> "Chest Claimed! ✓"
                        isChest && isUnlocked -> "Tap to Open! ✨"
                        isCompleted -> "Completed ⭐"
                        isCurrent -> "Up Next • Tap to Play!"
                        else -> node.subtitle
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isCurrent) {
                Text(text = avatarEmoji, fontSize = 24.sp)
            } else if (isCompleted) {
                Text(text = "✅", fontSize = 20.sp)
            }
        }
    }
}
