package com.example.data.repository

import android.content.Context
import com.example.data.content.CharacterRepository
import com.example.data.model.CharacterProgress
import com.example.data.model.GardenState
import com.example.data.model.RewardResult
import com.example.data.model.StickerCategory
import com.example.data.model.StickerItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ProgressRepository private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("tiny_trails_progress", Context.MODE_PRIVATE)
    private var activeProfileId: String = ProfileRepository.getInstance(context).activeProfileId

    private val defaultStickers = listOf(
        StickerItem("sticker_cow", StickerCategory.ANIMALS, "Cow", "🐄", "Cow", "Friendly farm cow says Moo!", false),
        StickerItem("sticker_cat", StickerCategory.ANIMALS, "Cat", "🐱", "Cat", "Playful kitten says Meow!", false),
        StickerItem("sticker_dog", StickerCategory.ANIMALS, "Dog", "🐶", "Dog", "Happy puppy wags its tail!", false),
        StickerItem("sticker_butterfly", StickerCategory.ANIMALS, "Butterfly", "🦋", "Butterfly", "Fluttering colorful wings!", false),
        StickerItem("sticker_dino", StickerCategory.DINOSAURS, "Dinosaur", "🦕", "Dinosaur", "Gentle long-neck dinosaur!", false),
        StickerItem("sticker_trex", StickerCategory.DINOSAURS, "T-Rex", "🦖", "T-Rex", "Mighty friendly roar!", false),
        StickerItem("sticker_car", StickerCategory.VEHICLES, "Car", "🚗", "Car", "Beep beep vroom!", false),
        StickerItem("sticker_train", StickerCategory.VEHICLES, "Train", "🚂", "Train", "Choo choo down the tracks!", false),
        StickerItem("sticker_plane", StickerCategory.VEHICLES, "Airplane", "✈️", "Airplane", "Soaring high in the sky!", false),
        StickerItem("sticker_apple", StickerCategory.FRUITS, "Apple", "🍎", "Apple", "Crisp, sweet, and yummy!", false),
        StickerItem("sticker_banana", StickerCategory.FRUITS, "Banana", "🍌", "Banana", "Sweet yellow treat!", false),
        StickerItem("sticker_strawberry", StickerCategory.FRUITS, "Strawberry", "🍓", "Strawberry", "Juicy red berry!", false),
        StickerItem("sticker_rocket", StickerCategory.SPACE, "Rocket", "🚀", "Rocket", "3, 2, 1 Blast off!", false),
        StickerItem("sticker_star", StickerCategory.SPACE, "Star", "⭐", "Star", "Twinkling shining light!", false),
        StickerItem("sticker_dolphin", StickerCategory.SEA_ANIMALS, "Dolphin", "🐬", "Dolphin", "Jumping over ocean waves!", false),
        StickerItem("sticker_turtle", StickerCategory.SEA_ANIMALS, "Turtle", "🐢", "Turtle", "Swimming gently in the sea!", false)
    )

    private val _progressFlow = MutableStateFlow<Map<String, CharacterProgress>>(loadProgress(activeProfileId))
    val progressFlow: StateFlow<Map<String, CharacterProgress>> = _progressFlow.asStateFlow()

    private val _stickersFlow = MutableStateFlow<List<StickerItem>>(loadStickers(activeProfileId))
    val stickersFlow: StateFlow<List<StickerItem>> = _stickersFlow.asStateFlow()

    private val _gardenFlow = MutableStateFlow<GardenState>(loadGardenState(activeProfileId))
    val gardenFlow: StateFlow<GardenState> = _gardenFlow.asStateFlow()

    private val _bonusStarsFlow = MutableStateFlow(loadBonusStars(activeProfileId))
    val bonusStarsFlow: StateFlow<Int> = _bonusStarsFlow.asStateFlow()

    private fun prefix(profileId: String): String {
        return if (profileId == ProfileRepository.DEFAULT_PROFILE_ID) "" else "${profileId}_"
    }

    fun switchActiveProfile(profileId: String) {
        activeProfileId = profileId
        _progressFlow.value = loadProgress(profileId)
        _stickersFlow.value = loadStickers(profileId)
        _gardenFlow.value = loadGardenState(profileId)
        _bonusStarsFlow.value = loadBonusStars(profileId)
    }

    fun getProgressForProfile(profileId: String): Map<String, CharacterProgress> {
        return if (profileId == activeProfileId) _progressFlow.value else loadProgress(profileId)
    }

    fun getBonusStarsForProfile(profileId: String): Int {
        return if (profileId == activeProfileId) _bonusStarsFlow.value else loadBonusStars(profileId)
    }

    fun getProgress(characterId: String): CharacterProgress {
        return _progressFlow.value[characterId] ?: CharacterProgress(characterId = characterId)
    }

    fun addBonusStars(stars: Int) {
        if (stars <= 0) return
        val updated = _bonusStarsFlow.value + stars
        _bonusStarsFlow.value = updated
        prefs.edit().putInt("${prefix(activeProfileId)}bonus_stars", updated).apply()
    }

    fun recordCompletion(characterId: String, stars: Int): RewardResult {
        val current = getProgress(characterId)
        val updated = current.copy(
            completed = true,
            stars = maxOf(current.stars, stars),
            attempts = current.attempts + 1,
            lastPracticedAt = System.currentTimeMillis()
        )

        val newProgressMap = _progressFlow.value.toMutableMap()
        newProgressMap[characterId] = updated
        _progressFlow.value = newProgressMap
        saveProgress(activeProfileId, characterId, updated)

        val totalCompleted = newProgressMap.values.count { it.completed }

        var newlyUnlockedSticker: StickerItem? = null
        var newlyUnlockedGardenItem: String? = null

        val currentStickers = _stickersFlow.value.toMutableList()

        val shouldReward = totalCompleted == 1 || (totalCompleted % 3 == 0)
        val stickerIndexToUnlock = if (totalCompleted == 1) 0 else (totalCompleted / 3).coerceAtMost(currentStickers.size - 1)

        if (shouldReward && stickerIndexToUnlock < currentStickers.size && !currentStickers[stickerIndexToUnlock].isUnlocked) {
            currentStickers[stickerIndexToUnlock] = currentStickers[stickerIndexToUnlock].copy(isUnlocked = true)
            newlyUnlockedSticker = currentStickers[stickerIndexToUnlock]

            val gardenSeeds = 1 + (totalCompleted / 3)
            val gardenPlants = (totalCompleted / 3).coerceAtLeast(1)
            val gardenFlowers = (totalCompleted / 4)
            val gardenButterflies = (totalCompleted / 6)

            newlyUnlockedGardenItem = when {
                totalCompleted <= 1 -> "🌱 Sprouted Tiny Seed"
                totalCompleted <= 4 -> "🌸 Blooming Flower"
                totalCompleted <= 8 -> "🦋 Fluttering Butterfly"
                else -> "✨ Garden Sunshine Gem"
            }
            advanceGarden(seeds = gardenSeeds, plants = gardenPlants, flowers = gardenFlowers, butterflies = gardenButterflies)
        }

        _stickersFlow.value = currentStickers
        saveStickers(activeProfileId, currentStickers)

        return RewardResult(
            starsEarned = stars,
            newlyUnlockedSticker = newlyUnlockedSticker,
            newlyUnlockedGardenItem = newlyUnlockedGardenItem,
            totalLevelsCompleted = totalCompleted
        )
    }

    fun resetAllProgress() {
        val p = prefix(activeProfileId)
        val editor = prefs.edit()
        CharacterRepository.allCharacters.forEach { char ->
            editor.remove("${p}prog_${char.id}_done")
            editor.remove("${p}prog_${char.id}_stars")
            editor.remove("${p}prog_${char.id}_attempts")
            editor.remove("${p}prog_${char.id}_time")
        }
        defaultStickers.forEach { sticker ->
            editor.remove("${p}sticker_${sticker.id}_unlocked")
        }
        editor.remove("${p}garden_seeds")
        editor.remove("${p}garden_plants")
        editor.remove("${p}garden_flowers")
        editor.remove("${p}garden_butterflies")
        editor.remove("${p}bonus_stars")
        editor.apply()

        _progressFlow.value = emptyMap()
        _stickersFlow.value = defaultStickers
        _gardenFlow.value = GardenState()
        _bonusStarsFlow.value = 0
    }

    private fun advanceGarden(seeds: Int, plants: Int, flowers: Int, butterflies: Int) {
        val p = prefix(activeProfileId)
        val newState = GardenState(
            seedsCount = seeds,
            plantsGrown = plants,
            flowersBloomed = flowers,
            butterflies = butterflies
        )
        _gardenFlow.value = newState
        prefs.edit()
            .putInt("${p}garden_seeds", seeds)
            .putInt("${p}garden_plants", plants)
            .putInt("${p}garden_flowers", flowers)
            .putInt("${p}garden_butterflies", butterflies)
            .apply()
    }

    private fun loadGardenState(profileId: String): GardenState {
        val p = prefix(profileId)
        return GardenState(
            seedsCount = prefs.getInt("${p}garden_seeds", 1),
            plantsGrown = prefs.getInt("${p}garden_plants", 0),
            flowersBloomed = prefs.getInt("${p}garden_flowers", 0),
            butterflies = prefs.getInt("${p}garden_butterflies", 0)
        )
    }

    private fun loadBonusStars(profileId: String): Int {
        return prefs.getInt("${prefix(profileId)}bonus_stars", 0)
    }

    private fun loadProgress(profileId: String): Map<String, CharacterProgress> {
        val p = prefix(profileId)
        val map = mutableMapOf<String, CharacterProgress>()
        CharacterRepository.allCharacters.forEach { char ->
            val id = char.id
            if (prefs.getBoolean("${p}prog_${id}_done", false)) {
                map[id] = CharacterProgress(
                    characterId = id,
                    completed = true,
                    stars = prefs.getInt("${p}prog_${id}_stars", 3),
                    attempts = prefs.getInt("${p}prog_${id}_attempts", 1),
                    lastPracticedAt = prefs.getLong("${p}prog_${id}_time", 0L)
                )
            }
        }
        return map
    }

    private fun saveProgress(profileId: String, id: String, progress: CharacterProgress) {
        val p = prefix(profileId)
        prefs.edit()
            .putBoolean("${p}prog_${id}_done", progress.completed)
            .putInt("${p}prog_${id}_stars", progress.stars)
            .putInt("${p}prog_${id}_attempts", progress.attempts)
            .putLong("${p}prog_${id}_time", progress.lastPracticedAt)
            .apply()
    }

    private fun loadStickers(profileId: String): List<StickerItem> {
        val p = prefix(profileId)
        return defaultStickers.map { sticker ->
            val unlocked = prefs.getBoolean("${p}sticker_${sticker.id}_unlocked", false)
            sticker.copy(isUnlocked = unlocked)
        }
    }

    private fun saveStickers(profileId: String, stickers: List<StickerItem>) {
        val p = prefix(profileId)
        val editor = prefs.edit()
        stickers.forEach { sticker ->
            editor.putBoolean("${p}sticker_${sticker.id}_unlocked", sticker.isUnlocked)
        }
        editor.apply()
    }

    companion object {
        @Volatile
        private var INSTANCE: ProgressRepository? = null

        fun getInstance(context: Context): ProgressRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ProgressRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
