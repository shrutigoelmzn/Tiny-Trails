package com.example.data.model

enum class AgeTier(
    val shortBadge: String,
    val title: String,
    val subtitle: String,
    val emoji: String
) {
    PRESCHOOL_3_5(
        shortBadge = "Ages 3–5",
        title = "Little Explorer (3–5)",
        subtitle = "Wider stroke guides, UPPERCASE names & 3-choice quizzes",
        emoji = "🌱"
    ),
    KINDERGARTEN_5_7(
        shortBadge = "Ages 5–7",
        title = "Rising Reader (5–7)",
        subtitle = "Precision tracing, Title Case names, blends & 4-choice quizzes",
        emoji = "🚀"
    );

    companion object {
        fun fromName(name: String?): AgeTier {
            return entries.firstOrNull { it.name == name } ?: PRESCHOOL_3_5
        }
    }
}

data class DifficultyConfig(
    val ageTier: AgeTier,
    val toleranceMultiplier: Float,
    val startRadiusMultiplier: Float,
    val coverageFactor: Float,
    val defaultTitleCaseName: Boolean,
    val quizChoiceCount: Int,
    val includeBlends: Boolean
) {
    companion object {
        fun forTier(tier: AgeTier): DifficultyConfig = when (tier) {
            AgeTier.PRESCHOOL_3_5 -> DifficultyConfig(
                ageTier = tier,
                toleranceMultiplier = 0.85f,
                startRadiusMultiplier = 0.90f,
                coverageFactor = 0.92f,
                defaultTitleCaseName = false,
                quizChoiceCount = 3,
                includeBlends = false
            )
            AgeTier.KINDERGARTEN_5_7 -> DifficultyConfig(
                ageTier = tier,
                toleranceMultiplier = 0.68f,
                startRadiusMultiplier = 0.75f,
                coverageFactor = 0.98f,
                defaultTitleCaseName = true,
                quizChoiceCount = 4,
                includeBlends = true
            )
        }
    }
}

data class ChildProfile(
    val id: String,
    val name: String,
    val avatarEmoji: String,
    val ageTier: AgeTier = AgeTier.PRESCHOOL_3_5,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val difficultyConfig: DifficultyConfig
        get() = DifficultyConfig.forTier(ageTier)
}

object ProfileAvatars {
    val ALL: List<String> = listOf("🦊", "🐼", "🦁", "🐰", "🦖", "🦄", "🐸", "🐨")
}

data class CompletedNameRecord(
    val name: String,
    val stars: Int,
    val completedAtEpochMs: Long
)

data class PhonicsQuizStats(
    val totalAnswered: Int = 0,
    val totalCorrect: Int = 0,
    val bestStreak: Int = 0
) {
    val accuracyPercent: Int
        get() = if (totalAnswered <= 0) 0 else ((totalCorrect * 100f) / totalAnswered).toInt().coerceIn(0, 100)
}

data class DayActivityPoint(
    val dateIso: String,
    val shortLabel: String,
    val count: Int,
    val isToday: Boolean
)

data class AdventureProfileState(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val lastActivityDateIso: String = "",
    val dailyActivityCounts: Map<String, Int> = emptyMap(),
    val claimedChestIds: Set<String> = emptySet(),
    val masteredWordIds: Set<String> = emptySet(),
    val completedNames: List<CompletedNameRecord> = emptyList(),
    val phonicsQuizStats: PhonicsQuizStats = PhonicsQuizStats()
)

data class RewardAwardSummary(
    val starsAdded: Int,
    val treatsAdded: Int,
    val currentStreakDays: Int
)
