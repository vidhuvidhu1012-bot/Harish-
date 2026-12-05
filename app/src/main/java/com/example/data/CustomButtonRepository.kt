package com.example.data

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AccentTone
import com.example.core.model.CustomButtonConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.remotePrefsDataStore by preferencesDataStore(name = "wifi_connect_prefs")

class CustomButtonRepository(private val context: Context) {

    companion object {
        private val KEY_CUSTOM_BUTTONS = stringPreferencesKey("custom_buttons_json")
        private val KEY_DEVICE_NAME = stringPreferencesKey("device_name")

        fun defaultCustomButtons(): List<CustomButtonConfig> = listOf(
            CustomButtonConfig(
                id = "btn_mute",
                label = "Mute",
                commandCode = "MUTE_TOGGLE",
                iconKey = "volume_off",
                accentTone = AccentTone.AMBER
            ),
            CustomButtonConfig(
                id = "btn_next",
                label = "Next",
                commandCode = "NEXT_TRACK",
                iconKey = "skip_next",
                accentTone = AccentTone.CYAN
            ),
            CustomButtonConfig(
                id = "btn_prev",
                label = "Previous",
                commandCode = "PREV_TRACK",
                iconKey = "skip_previous",
                accentTone = AccentTone.VIOLET
            ),
            CustomButtonConfig(
                id = "btn_info",
                label = "Display Info",
                commandCode = "SHOW_INFO",
                iconKey = "info",
                accentTone = AccentTone.EMERALD
            )
        )
    }

    val customButtonsFlow: Flow<List<CustomButtonConfig>> =
        context.remotePrefsDataStore.data.map { prefs ->
            val raw = prefs[KEY_CUSTOM_BUTTONS]
            if (raw.isNullOrBlank()) {
                defaultCustomButtons()
            } else {
                parseButtons(raw)
            }
        }

    val deviceNameFlow: Flow<String> =
        context.remotePrefsDataStore.data.map { prefs ->
            prefs[KEY_DEVICE_NAME]?.takeIf { it.isNotBlank() }
                ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(24)
        }

    suspend fun addCustomButton(
        label: String,
        commandCode: String,
        iconKey: String,
        accentTone: AccentTone
    ) {
        context.remotePrefsDataStore.edit { prefs ->
            val current = prefs[KEY_CUSTOM_BUTTONS]?.let { parseButtons(it) } ?: defaultCustomButtons()
            val updated = current + CustomButtonConfig(
                id = "btn_${UUID.randomUUID().toString().take(6)}",
                label = label.trim(),
                commandCode = commandCode.trim().uppercase().replace(" ", "_"),
                iconKey = iconKey,
                accentTone = accentTone
            )
            prefs[KEY_CUSTOM_BUTTONS] = serializeButtons(updated)
        }
    }

    suspend fun removeCustomButton(id: String) {
        context.remotePrefsDataStore.edit { prefs ->
            val current = prefs[KEY_CUSTOM_BUTTONS]?.let { parseButtons(it) } ?: defaultCustomButtons()
            prefs[KEY_CUSTOM_BUTTONS] = serializeButtons(current.filterNot { it.id == id })
        }
    }

    suspend fun setDeviceName(name: String) {
        context.remotePrefsDataStore.edit { prefs ->
            prefs[KEY_DEVICE_NAME] = name.trim().take(28)
        }
    }

    private fun serializeButtons(buttons: List<CustomButtonConfig>): String {
        val arr = JSONArray()
        buttons.forEach { btn ->
            arr.put(JSONObject().apply {
                put("id", btn.id)
                put("label", btn.label)
                put("commandCode", btn.commandCode)
                put("iconKey", btn.iconKey)
                put("accentTone", btn.accentTone.name)
            })
        }
        return arr.toString()
    }

    private fun parseButtons(raw: String): List<CustomButtonConfig> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tone = runCatching {
                        AccentTone.valueOf(obj.optString("accentTone", AccentTone.CYAN.name))
                    }.getOrDefault(AccentTone.CYAN)
                    add(
                        CustomButtonConfig(
                            id = obj.optString("id", "btn_$i"),
                            label = obj.optString("label", "Custom"),
                            commandCode = obj.optString("commandCode", "CUSTOM"),
                            iconKey = obj.optString("iconKey", "bolt"),
                            accentTone = tone
                        )
                    )
                }
            }
        }.getOrElse { defaultCustomButtons() }
    }
}
