package com.example.data.repository

import android.content.Context
import com.example.data.model.AdventureProfileState
import com.example.data.model.CompletedNameRecord
import com.example.data.model.DayActivityPoint
import com.example.data.model.PhonicsQuizStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AdventureRepository private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("tiny_trails_adventure", Context.MODE_PRIVATE)
    private var activeProfileId: String = ProfileRepository.getInstance(context).activeProfileId

    private val _stateFlow = MutableStateFlow(loadStateForProfile(activeProfileId))
    val stateFlow: StateFlow<AdventureProfileState> = _stateFlow.asStateFlow()

    fun switchActiveProfile(profileId: String) {
        activeProfileId = profileId
        _stateFlow.value = loadStateForProfile(profileId)
    }

    fun getStateForProfile(profileId: String): AdventureProfileState {
        return if (profileId == activeProfileId) _stateFlow.value else loadStateForProfile(profileId)
    }

    fun recordDailyActivity(): AdventureProfileState {
        val todayIso = formatIsoDate(Calendar.getInstance().time)
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayIso = formatIsoDate(yesterdayCal.time)

        val current = _stateFlow.value
        val newStreak = when (current.lastActivityDateIso) {
            todayIso -> current.currentStreakDays.coerceAtLeast(1)
            yesterdayIso -> current.currentStreakDays + 1
            else -> 1
        }
        val newLongest = maxOf(current.longestStreakDays, newStreak)

        val updatedCounts = current.dailyActivityCounts.toMutableMap()
        updatedCounts[todayIso] = (updatedCounts[todayIso] ?: 0) + 1
        val prunedCounts = pruneOldDates(updatedCounts)

        val updated = current.copy(
            currentStreakDays = newStreak,
            longestStreakDays = newLongest,
            lastActivityDateIso = todayIso,
            dailyActivityCounts = prunedCounts
        )
        persistAndEmit(updated)
        return updated
    }

    fun recordCompletedName(name: String, stars: Int) {
        val current = _stateFlow.value
        val normalized = name.trim()
        if (normalized.isEmpty()) return
        val filtered = current.completedNames.filterNot { it.name.equals(normalized, ignoreCase = true) }
        val newRecord = CompletedNameRecord(
            name = normalized,
            stars = stars.coerceIn(1, 3),
            completedAtEpochMs = System.currentTimeMillis()
        )
        val updated = current.copy(
            completedNames = (listOf(newRecord) + filtered).take(12)
        )
        persistAndEmit(updated)
    }

    fun recordMasteredWord(wordId: String) {
        val current = _stateFlow.value
        if (current.masteredWordIds.contains(wordId)) return
        persistAndEmit(current.copy(masteredWordIds = current.masteredWordIds + wordId))
    }

    fun recordPhonicsQuizRound(answered: Int, correct: Int, bestRoundStreak: Int) {
        val current = _stateFlow.value
        val old = current.phonicsQuizStats
        val updatedStats = PhonicsQuizStats(
            totalAnswered = old.totalAnswered + answered,
            totalCorrect = old.totalCorrect + correct,
            bestStreak = maxOf(old.bestStreak, bestRoundStreak)
        )
        persistAndEmit(current.copy(phonicsQuizStats = updatedStats))
    }

    fun claimTreasureChest(chestId: String): Boolean {
        val current = _stateFlow.value
        if (current.claimedChestIds.contains(chestId)) return false
        persistAndEmit(current.copy(claimedChestIds = current.claimedChestIds + chestId))
        return true
    }

    fun resetActiveProfile() {
        val empty = AdventureProfileState()
        persistAndEmit(empty)
    }

    fun buildLast7DaysActivity(state: AdventureProfileState = _stateFlow.value): List<DayActivityPoint> {
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val todayIso = formatIsoDate(Calendar.getInstance().time)
        val result = mutableListOf<DayActivityPoint>()
        for (daysAgo in 6 downTo 0) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val iso = formatIsoDate(cal.time)
            result.add(
                DayActivityPoint(
                    dateIso = iso,
                    shortLabel = dayFmt.format(cal.time).take(3),
                    count = state.dailyActivityCounts[iso] ?: 0,
                    isToday = iso == todayIso
                )
            )
        }
        return result
    }

    fun effectiveCurrentStreak(state: AdventureProfileState = _stateFlow.value): Int {
        if (state.lastActivityDateIso.isBlank()) return 0
        val todayIso = formatIsoDate(Calendar.getInstance().time)
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayIso = formatIsoDate(yesterdayCal.time)
        return if (state.lastActivityDateIso == todayIso || state.lastActivityDateIso == yesterdayIso) {
            state.currentStreakDays
        } else {
            0
        }
    }

    private fun persistAndEmit(state: AdventureProfileState) {
        saveStateForProfile(activeProfileId, state)
        _stateFlow.value = state
    }

    private fun key(profileId: String): String = "adv_state_$profileId"

    private fun loadStateForProfile(profileId: String): AdventureProfileState {
        val raw = prefs.getString(key(profileId), null) ?: return AdventureProfileState()
        return try {
            val obj = JSONObject(raw)
            val countsMap = mutableMapOf<String, Int>()
            val countsObj = obj.optJSONObject("dailyActivityCounts")
            if (countsObj != null) {
                val keys = countsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    countsMap[k] = countsObj.optInt(k, 0)
                }
            }

            val chests = mutableSetOf<String>()
            val chestsArr = obj.optJSONArray("claimedChestIds")
            if (chestsArr != null) {
                for (i in 0 until chestsArr.length()) chests.add(chestsArr.getString(i))
            }

            val words = mutableSetOf<String>()
            val wordsArr = obj.optJSONArray("masteredWordIds")
            if (wordsArr != null) {
                for (i in 0 until wordsArr.length()) words.add(wordsArr.getString(i))
            }

            val names = mutableListOf<CompletedNameRecord>()
            val namesArr = obj.optJSONArray("completedNames")
            if (namesArr != null) {
                for (i in 0 until namesArr.length()) {
                    val item = namesArr.getJSONObject(i)
                    names.add(
                        CompletedNameRecord(
                            name = item.optString("name", ""),
                            stars = item.optInt("stars", 3),
                            completedAtEpochMs = item.optLong("time", 0L)
                        )
                    )
                }
            }

            val quizObj = obj.optJSONObject("phonicsQuizStats")
            val quizStats = PhonicsQuizStats(
                totalAnswered = quizObj?.optInt("totalAnswered", 0) ?: 0,
                totalCorrect = quizObj?.optInt("totalCorrect", 0) ?: 0,
                bestStreak = quizObj?.optInt("bestStreak", 0) ?: 0
            )

            AdventureProfileState(
                currentStreakDays = obj.optInt("currentStreakDays", 0),
                longestStreakDays = obj.optInt("longestStreakDays", 0),
                lastActivityDateIso = obj.optString("lastActivityDateIso", ""),
                dailyActivityCounts = countsMap,
                claimedChestIds = chests,
                masteredWordIds = words,
                completedNames = names.filter { it.name.isNotBlank() },
                phonicsQuizStats = quizStats
            )
        } catch (_: Exception) {
            AdventureProfileState()
        }
    }

    private fun saveStateForProfile(profileId: String, state: AdventureProfileState) {
        val obj = JSONObject().apply {
            put("currentStreakDays", state.currentStreakDays)
            put("longestStreakDays", state.longestStreakDays)
            put("lastActivityDateIso", state.lastActivityDateIso)

            val countsObj = JSONObject()
            state.dailyActivityCounts.forEach { (k, v) -> countsObj.put(k, v) }
            put("dailyActivityCounts", countsObj)

            put("claimedChestIds", JSONArray(state.claimedChestIds.toList()))
            put("masteredWordIds", JSONArray(state.masteredWordIds.toList()))

            val namesArr = JSONArray()
            state.completedNames.forEach { rec ->
                namesArr.put(JSONObject().apply {
                    put("name", rec.name)
                    put("stars", rec.stars)
                    put("time", rec.completedAtEpochMs)
                })
            }
            put("completedNames", namesArr)

            put("phonicsQuizStats", JSONObject().apply {
                put("totalAnswered", state.phonicsQuizStats.totalAnswered)
                put("totalCorrect", state.phonicsQuizStats.totalCorrect)
                put("bestStreak", state.phonicsQuizStats.bestStreak)
            })
        }
        prefs.edit().putString(key(profileId), obj.toString()).apply()
    }

    private fun pruneOldDates(map: Map<String, Int>): Map<String, Int> {
        val keepSet = mutableSetOf<String>()
        for (daysAgo in 0..13) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            keepSet.add(formatIsoDate(cal.time))
        }
        return map.filterKeys { it in keepSet }
    }

    private fun formatIsoDate(date: Date): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
    }

    companion object {
        @Volatile
        private var INSTANCE: AdventureRepository? = null

        fun getInstance(context: Context): AdventureRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AdventureRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
