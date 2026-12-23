package com.aurora.mousepro

import android.view.KeyEvent

enum class MappingAction {
    TOUCH,
    HOLD,
    JOYSTICK,
    CAMERA,
    CUSTOM
}

data class KeyMapping(
    val keyCode: Int,
    val label: String,
    val action: MappingAction,
    val x: Float = 0f,
    val y: Float = 0f,
    val enabled: Boolean = true
) {
    fun isValid(): Boolean {
        return keyCode > 0 &&
            label.isNotBlank() &&
            x in 0f..1f &&
            y in 0f..1f
    }
}

data class GameProfile(
    val gameName: String,
    val packageName: String,
    val mappings: List<KeyMapping> = emptyList()
)

sealed class MappingEvent {
    data class Press(val mapping: KeyMapping) : MappingEvent()
    data class Release(val mapping: KeyMapping) : MappingEvent()
    data object Ignored : MappingEvent()
}

class MappingEngine {

    private val profiles = mutableMapOf<String, GameProfile>()

    private val pressedKeys = mutableSetOf<Int>()

    private var activeProfile: GameProfile? = null

    fun saveProfile(profile: GameProfile): Boolean {
        if (profile.gameName.isBlank()) return false
        if (profile.packageName.isBlank()) return false

        if (profile.mappings.any { !it.isValid() }) {
            return false
        }

        val duplicateKeys = profile.mappings
            .groupBy { it.keyCode }
            .any { it.value.size > 1 }

        if (duplicateKeys) return false

        profiles[profile.packageName] = profile
        return true
    }

    fun loadProfile(packageName: String): Boolean {
        val profile = profiles[packageName] ?: return false

        activeProfile = profile
        pressedKeys.clear()

        return true
    }

    fun getActiveProfile(): GameProfile? {
        return activeProfile
    }

    fun getProfiles(): List<GameProfile> {
        return profiles.values.toList()
    }

    fun addMapping(mapping: KeyMapping): Boolean {
        if (!mapping.isValid()) return false

        val profile = activeProfile ?: return false

        if (profile.mappings.any {
                it.keyCode == mapping.keyCode
            }) {
            return false
        }

        activeProfile = profile.copy(
            mappings = profile.mappings + mapping
        )

        profiles[profile.packageName] = activeProfile!!
        return true
    }

    fun removeMapping(keyCode: Int): Boolean {
        val profile = activeProfile ?: return false

        val updated = profile.mappings.filterNot {
            it.keyCode == keyCode
        }

        if (updated.size == profile.mappings.size) {
            return false
        }

        activeProfile = profile.copy(mappings = updated)
        profiles[profile.packageName] = activeProfile!!

        pressedKeys.remove(keyCode)

        return true
    }

    fun onKeyDown(
        keyCode: Int,
        repeatCount: Int = 0
    ): MappingEvent {
        if (repeatCount > 0) return MappingEvent.Ignored

        val profile = activeProfile
            ?: return MappingEvent.Ignored

        val mapping = profile.mappings.firstOrNull {
            it.keyCode == keyCode && it.enabled
        } ?: return MappingEvent.Ignored

        if (!pressedKeys.add(keyCode)) {
            return MappingEvent.Ignored
        }

        return MappingEvent.Press(mapping)
    }

    fun onKeyUp(keyCode: Int): MappingEvent {
        val profile = activeProfile
            ?: return MappingEvent.Ignored

        val wasPressed = pressedKeys.remove(keyCode)

        if (!wasPressed) return MappingEvent.Ignored

        val mapping = profile.mappings.firstOrNull {
            it.keyCode == keyCode
        } ?: return MappingEvent.Ignored

        return MappingEvent.Release(mapping)
    }

    fun releaseAll(): List<MappingEvent.Release> {
        val profile = activeProfile
            ?: return emptyList()

        val released = pressedKeys.mapNotNull { keyCode ->
            profile.mappings.firstOrNull {
                it.keyCode == keyCode
            }?.let {
                MappingEvent.Release(it)
            }
        }

        pressedKeys.clear()

        return released
    }

    fun clear() {
        pressedKeys.clear()
        activeProfile = null
    }

    companion object {

        fun createBasicMappings(): List<KeyMapping> {
            return listOf(
                KeyMapping(
                    KeyEvent.KEYCODE_W,
                    "W",
                    MappingAction.JOYSTICK
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_A,
                    "A",
                    MappingAction.JOYSTICK
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_S,
                    "S",
                    MappingAction.JOYSTICK
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_D,
                    "D",
                    MappingAction.JOYSTICK
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_SPACE,
                    "SPACE",
                    MappingAction.TOUCH
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_SHIFT_LEFT,
                    "SHIFT",
                    MappingAction.HOLD
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_R,
                    "R",
                    MappingAction.TOUCH
                ),
                KeyMapping(
                    KeyEvent.KEYCODE_C,
                    "C",
                    MappingAction.TOUCH
                )
            )
        }
    }
}
