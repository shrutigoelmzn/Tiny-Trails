package com.example.data.repository

import android.content.Context
import com.example.data.model.PetAccessory
import com.example.data.model.PetState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PetRepository private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("tiny_trails_pet", Context.MODE_PRIVATE)
    private var activeProfileId: String = ProfileRepository.getInstance(context).activeProfileId

    private val _petStateFlow = MutableStateFlow(loadPetState(activeProfileId))
    val petStateFlow: StateFlow<PetState> = _petStateFlow.asStateFlow()

    private fun prefix(profileId: String): String {
        return if (profileId == ProfileRepository.DEFAULT_PROFILE_ID) "" else "${profileId}_"
    }

    fun switchActiveProfile(profileId: String) {
        activeProfileId = profileId
        _petStateFlow.value = loadPetState(profileId)
    }

    private fun loadPetState(profileId: String): PetState {
        val p = prefix(profileId)
        val level = prefs.getInt("${p}level", 1)
        val starsFedThisLevel = prefs.getInt("${p}stars_fed_this_level", 0)
        val totalStarsFed = prefs.getInt("${p}total_stars_fed", 0)
        val availableTreats = prefs.getInt("${p}available_treats", 2)
        val totalTreatsFed = prefs.getInt("${p}total_treats_fed", 0)
        val happiness = prefs.getInt("${p}happiness", 100)
        val equippedId = prefs.getString("${p}equipped_accessory", PetAccessory.NONE.id) ?: PetAccessory.NONE.id
        val equipped = PetAccessory.fromId(equippedId)

        val unlocked = PetAccessory.entries.filter { it.unlockLevel <= level }.toSet()

        return PetState(
            name = "Pip",
            level = level,
            starsFedThisLevel = starsFedThisLevel,
            totalStarsFed = totalStarsFed,
            availableTreats = availableTreats,
            totalTreatsFed = totalTreatsFed,
            happiness = happiness,
            equippedAccessory = equipped,
            unlockedAccessories = unlocked
        )
    }

    private fun savePetState(profileId: String, state: PetState) {
        val p = prefix(profileId)
        prefs.edit()
            .putInt("${p}level", state.level)
            .putInt("${p}stars_fed_this_level", state.starsFedThisLevel)
            .putInt("${p}total_stars_fed", state.totalStarsFed)
            .putInt("${p}available_treats", state.availableTreats)
            .putInt("${p}total_treats_fed", state.totalTreatsFed)
            .putInt("${p}happiness", state.happiness)
            .putString("${p}equipped_accessory", state.equippedAccessory.id)
            .apply()
    }

    fun addTreats(count: Int) {
        if (count <= 0) return
        val current = _petStateFlow.value
        val updated = current.copy(availableTreats = current.availableTreats + count)
        _petStateFlow.value = updated
        savePetState(activeProfileId, updated)
    }

    /**
     * Feeds 1 Pet Pip Treat (earned from tracing, words, names, phonics quizzes, and trail chests).
     * Returns true if this feeding resulted in a Level Up!
     */
    fun feedTreat(): Boolean {
        val current = _petStateFlow.value
        if (current.availableTreats <= 0) return false

        val newFedThisLevel = current.starsFedThisLevel + 1
        val needed = current.starsNeededForNextLevel
        val leveledUp = newFedThisLevel >= needed
        val newLevel = if (leveledUp) current.level + 1 else current.level
        val finalFedThisLevel = if (leveledUp) 0 else newFedThisLevel
        val newUnlocked = PetAccessory.entries.filter { it.unlockLevel <= newLevel }.toSet()

        val updated = current.copy(
            level = newLevel,
            starsFedThisLevel = finalFedThisLevel,
            availableTreats = (current.availableTreats - 1).coerceAtLeast(0),
            totalTreatsFed = current.totalTreatsFed + 1,
            happiness = (current.happiness + 20).coerceAtMost(100),
            unlockedAccessories = newUnlocked
        )
        _petStateFlow.value = updated
        savePetState(activeProfileId, updated)
        return leveledUp
    }

    /**
     * Feeds 1 star to Pip.
     * Returns true if this feeding resulted in a Level Up!
     */
    fun feedStar(): Boolean {
        val current = _petStateFlow.value
        val newFedThisLevel = current.starsFedThisLevel + 1
        val newTotalFed = current.totalStarsFed + 1
        val needed = current.starsNeededForNextLevel

        val leveledUp = newFedThisLevel >= needed
        val newLevel = if (leveledUp) current.level + 1 else current.level
        val finalFedThisLevel = if (leveledUp) 0 else newFedThisLevel

        val newUnlocked = PetAccessory.entries.filter { it.unlockLevel <= newLevel }.toSet()

        val updated = current.copy(
            level = newLevel,
            starsFedThisLevel = finalFedThisLevel,
            totalStarsFed = newTotalFed,
            happiness = (current.happiness + 15).coerceAtMost(100),
            unlockedAccessories = newUnlocked
        )

        _petStateFlow.value = updated
        savePetState(activeProfileId, updated)
        return leveledUp
    }

    fun ticklePet() {
        val current = _petStateFlow.value
        val updated = current.copy(
            happiness = (current.happiness + 10).coerceAtMost(100)
        )
        _petStateFlow.value = updated
        savePetState(activeProfileId, updated)
    }

    fun equipAccessory(accessory: PetAccessory) {
        val current = _petStateFlow.value
        if (current.unlockedAccessories.contains(accessory)) {
            val updated = current.copy(equippedAccessory = accessory)
            _petStateFlow.value = updated
            savePetState(activeProfileId, updated)
        }
    }

    fun resetActiveProfile() {
        val resetState = PetState(availableTreats = 2)
        _petStateFlow.value = resetState
        savePetState(activeProfileId, resetState)
    }

    companion object {
        @Volatile
        private var INSTANCE: PetRepository? = null

        fun getInstance(context: Context): PetRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PetRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
