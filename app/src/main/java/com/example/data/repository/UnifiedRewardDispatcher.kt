package com.example.data.repository

import android.content.Context
import com.example.data.model.AgeTier
import com.example.data.model.ChildProfile
import com.example.data.model.RewardAwardSummary

/**
 * Coordinates atomic profile switching and the unified Stars + Pet Pip Treats + Daily Streak
 * reward loop across all Tiny Trails activities.
 */
class UnifiedRewardDispatcher private constructor(context: Context) {

    private val profileRepo = ProfileRepository.getInstance(context)
    private val progressRepo = ProgressRepository.getInstance(context)
    private val petRepo = PetRepository.getInstance(context)
    private val adventureRepo = AdventureRepository.getInstance(context)

    fun switchProfile(profileId: String): ChildProfile {
        val active = profileRepo.selectProfile(profileId)
        progressRepo.switchActiveProfile(active.id)
        petRepo.switchActiveProfile(active.id)
        adventureRepo.switchActiveProfile(active.id)
        return active
    }

    fun addAndSwitchProfile(name: String, avatarEmoji: String, ageTier: AgeTier): ChildProfile {
        val created = profileRepo.addProfile(name, avatarEmoji, ageTier)
        progressRepo.switchActiveProfile(created.id)
        petRepo.switchActiveProfile(created.id)
        adventureRepo.switchActiveProfile(created.id)
        return created
    }

    fun deleteProfile(profileId: String): Boolean {
        val deleted = profileRepo.deleteProfile(profileId)
        if (deleted) {
            val activeId = profileRepo.activeProfileId
            progressRepo.switchActiveProfile(activeId)
            petRepo.switchActiveProfile(activeId)
            adventureRepo.switchActiveProfile(activeId)
        }
        return deleted
    }

    fun resetActiveProfileAllData() {
        progressRepo.resetAllProgress()
        petRepo.resetActiveProfile()
        adventureRepo.resetActiveProfile()
    }

    fun awardCharacterCompletion(characterId: String, stars: Int): RewardAwardSummary {
        progressRepo.recordCompletion(characterId, stars)
        val treats = if (stars >= 3) 2 else 1
        petRepo.addTreats(treats)
        val adv = adventureRepo.recordDailyActivity()
        return RewardAwardSummary(
            starsAdded = stars,
            treatsAdded = treats,
            currentStreakDays = adv.currentStreakDays
        )
    }

    fun awardNameCompletion(name: String, stars: Int): RewardAwardSummary {
        val safeStars = stars.coerceIn(1, 3)
        val treats = 2
        progressRepo.addBonusStars(safeStars)
        petRepo.addTreats(treats)
        adventureRepo.recordCompletedName(name, safeStars)
        val adv = adventureRepo.recordDailyActivity()
        return RewardAwardSummary(
            starsAdded = safeStars,
            treatsAdded = treats,
            currentStreakDays = adv.currentStreakDays
        )
    }

    fun awardWordCompletion(wordId: String, stars: Int): RewardAwardSummary {
        val safeStars = stars.coerceIn(1, 3)
        val treats = 2
        progressRepo.addBonusStars(safeStars)
        petRepo.addTreats(treats)
        adventureRepo.recordMasteredWord(wordId)
        val adv = adventureRepo.recordDailyActivity()
        return RewardAwardSummary(
            starsAdded = safeStars,
            treatsAdded = treats,
            currentStreakDays = adv.currentStreakDays
        )
    }

    fun awardPhonicsQuizCompletion(
        answered: Int,
        correct: Int,
        bestRoundStreak: Int
    ): RewardAwardSummary {
        val ratio = if (answered <= 0) 0f else correct.toFloat() / answered
        val stars = when {
            ratio >= 0.85f -> 3
            ratio >= 0.50f -> 2
            else -> 1
        }
        val treats = if (stars >= 3) 2 else 1
        progressRepo.addBonusStars(stars)
        petRepo.addTreats(treats)
        adventureRepo.recordPhonicsQuizRound(answered, correct, bestRoundStreak)
        val adv = adventureRepo.recordDailyActivity()
        return RewardAwardSummary(
            starsAdded = stars,
            treatsAdded = treats,
            currentStreakDays = adv.currentStreakDays
        )
    }

    fun awardTreasureChest(
        chestId: String,
        bonusStars: Int = 5,
        bonusTreats: Int = 3
    ): RewardAwardSummary? {
        if (!adventureRepo.claimTreasureChest(chestId)) return null
        progressRepo.addBonusStars(bonusStars)
        petRepo.addTreats(bonusTreats)
        val adv = adventureRepo.recordDailyActivity()
        return RewardAwardSummary(
            starsAdded = bonusStars,
            treatsAdded = bonusTreats,
            currentStreakDays = adv.currentStreakDays
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: UnifiedRewardDispatcher? = null

        fun getInstance(context: Context): UnifiedRewardDispatcher {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: UnifiedRewardDispatcher(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
