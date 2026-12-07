package com.example.data.repository

import android.content.Context
import com.example.data.model.AgeTier
import com.example.data.model.ChildProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class ProfileRepository private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("tiny_trails_profiles", Context.MODE_PRIVATE)

    private val _profilesFlow = MutableStateFlow(loadProfiles())
    val profilesFlow: StateFlow<List<ChildProfile>> = _profilesFlow.asStateFlow()

    private val _activeProfileFlow = MutableStateFlow(resolveActiveProfile(_profilesFlow.value))
    val activeProfileFlow: StateFlow<ChildProfile> = _activeProfileFlow.asStateFlow()

    val activeProfileId: String
        get() = _activeProfileFlow.value.id

    private fun loadProfiles(): List<ChildProfile> {
        val raw = prefs.getString(KEY_PROFILES_JSON, null)
        if (raw.isNullOrBlank()) {
            val defaultProfile = ChildProfile(
                id = DEFAULT_PROFILE_ID,
                name = "Explorer",
                avatarEmoji = "🦊",
                ageTier = AgeTier.PRESCHOOL_3_5
            )
            saveProfiles(listOf(defaultProfile))
            prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, defaultProfile.id).apply()
            return listOf(defaultProfile)
        }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ChildProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ChildProfile(
                        id = obj.optString("id", DEFAULT_PROFILE_ID),
                        name = obj.optString("name", "Explorer").ifBlank { "Explorer" },
                        avatarEmoji = obj.optString("avatarEmoji", "🦊").ifBlank { "🦊" },
                        ageTier = AgeTier.fromName(obj.optString("ageTier")),
                        createdAtEpochMs = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            if (list.isEmpty()) {
                listOf(ChildProfile(DEFAULT_PROFILE_ID, "Explorer", "🦊", AgeTier.PRESCHOOL_3_5))
            } else {
                list
            }
        } catch (_: Exception) {
            listOf(ChildProfile(DEFAULT_PROFILE_ID, "Explorer", "🦊", AgeTier.PRESCHOOL_3_5))
        }
    }

    private fun resolveActiveProfile(profiles: List<ChildProfile>): ChildProfile {
        val savedId = prefs.getString(KEY_ACTIVE_PROFILE_ID, DEFAULT_PROFILE_ID)
        return profiles.firstOrNull { it.id == savedId } ?: profiles.first()
    }

    private fun saveProfiles(profiles: List<ChildProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            val obj = JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("avatarEmoji", p.avatarEmoji)
                put("ageTier", p.ageTier.name)
                put("createdAt", p.createdAtEpochMs)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_PROFILES_JSON, arr.toString()).apply()
    }

    fun selectProfile(profileId: String): ChildProfile {
        val target = _profilesFlow.value.firstOrNull { it.id == profileId } ?: _profilesFlow.value.first()
        prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, target.id).apply()
        _activeProfileFlow.value = target
        return target
    }

    fun addProfile(name: String, avatarEmoji: String, ageTier: AgeTier): ChildProfile {
        val cleanedName = name.trim().take(24).ifBlank { "Explorer" }
        val profile = ChildProfile(
            id = "prof_${UUID.randomUUID().toString().take(8)}",
            name = cleanedName,
            avatarEmoji = avatarEmoji.ifBlank { "🦊" },
            ageTier = ageTier
        )
        val updated = _profilesFlow.value + profile
        saveProfiles(updated)
        _profilesFlow.value = updated
        return selectProfile(profile.id)
    }

    fun updateProfile(profile: ChildProfile) {
        val cleaned = profile.copy(name = profile.name.trim().take(24).ifBlank { "Explorer" })
        val updated = _profilesFlow.value.map { if (it.id == cleaned.id) cleaned else it }
        saveProfiles(updated)
        _profilesFlow.value = updated
        if (_activeProfileFlow.value.id == cleaned.id) {
            _activeProfileFlow.value = cleaned
        }
    }

    fun deleteProfile(profileId: String): Boolean {
        val current = _profilesFlow.value
        if (current.size <= 1) return false
        val updated = current.filterNot { it.id == profileId }
        if (updated.isEmpty()) return false
        saveProfiles(updated)
        _profilesFlow.value = updated
        if (_activeProfileFlow.value.id == profileId) {
            selectProfile(updated.first().id)
        }
        return true
    }

    companion object {
        const val DEFAULT_PROFILE_ID = "default"
        private const val KEY_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"

        @Volatile
        private var INSTANCE: ProfileRepository? = null

        fun getInstance(context: Context): ProfileRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ProfileRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
