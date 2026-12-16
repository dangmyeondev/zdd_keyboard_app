package com.zdd.keyconfig.data

import android.content.Context
import com.zdd.keyconfig.protocol.BuiltInPresets
import com.zdd.keyconfig.protocol.KeyboardConfig
import com.zdd.keyconfig.protocol.SavedPreset
import kotlinx.serialization.json.Json
import java.io.File

class ConfigRepository(context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val configFile = File(context.filesDir, "keyboard_config.json")
    private val presetsFile = File(context.filesDir, "user_presets.json")

    fun loadConfig(): KeyboardConfig {
        if (!configFile.exists()) return KeyboardConfig()
        return runCatching {
            val loaded = json.decodeFromString<KeyboardConfig>(configFile.readText())
            if (loaded.slots.size == KeyboardConfig.TOTAL_SLOTS) {
                loaded
            } else {
                val fixed = loaded.slots.toMutableList()
                while (fixed.size < KeyboardConfig.TOTAL_SLOTS) {
                    fixed.addAll(KeyboardConfig.defaultSlots().drop(fixed.size))
                }
                loaded.copy(slots = fixed.take(KeyboardConfig.TOTAL_SLOTS))
            }
        }.getOrDefault(KeyboardConfig())
    }

    fun saveConfig(config: KeyboardConfig) {
        runCatching {
            configFile.writeText(json.encodeToString(KeyboardConfig.serializer(), config))
        }
    }

    fun loadAllPresets(): List<SavedPreset> {
        val custom = if (!presetsFile.exists()) {
            emptyList()
        } else {
            runCatching {
                json.decodeFromString<List<SavedPreset>>(presetsFile.readText())
            }.getOrDefault(emptyList())
        }
        return BuiltInPresets.list + custom
    }

    fun saveCustomPresets(customPresets: List<SavedPreset>) {
        runCatching {
            presetsFile.writeText(
                json.encodeToString(
                    kotlinx.serialization.builtins.ListSerializer(SavedPreset.serializer()),
                    customPresets.filterNot { it.isBuiltIn }
                )
            )
        }
    }
}
