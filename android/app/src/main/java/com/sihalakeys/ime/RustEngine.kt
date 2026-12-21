package com.sihalakeys.ime

import org.json.JSONArray
import org.json.JSONObject

data class KeyDef(
    val label: String,
    val output: String,
    val hint: String?,
    val kind: String,
    val weight: Float
)

data class KeyboardLayout(
    val mode: String,
    val layer: String,
    val shift: String,
    val rows: List<List<KeyDef>>
)

data class EngineOutput(
    val deleteBeforeCursor: Int,
    val commitText: String,
    val composingText: String,
    val rawInput: String,
    val suggestions: List<String>,
    val mode: String,
    val layer: String,
    val shift: String,
    val layoutChanged: Boolean,
    val performEnterAction: Boolean
)

data class EmojiCategory(
    val name: String,
    val icon: String,
    val emojis: List<String>
)

/**
 * Thin Kotlin wrapper over the native Rust library (`libsihalakeys_core.so`).
 */
class RustEngine : AutoCloseable {

    private var handle: Long = nativeCreate()

    fun processKey(text: String): EngineOutput = parseOutput(nativeProcessKey(handle, text))
    fun backspace(): EngineOutput = parseOutput(nativeBackspace(handle))
    fun space(): EngineOutput = parseOutput(nativeSpace(handle))
    fun enter(): EngineOutput = parseOutput(nativeEnter(handle))
    fun commitComposing(): EngineOutput = parseOutput(nativeCommitComposing(handle))
    fun clearBuffers(): EngineOutput = parseOutput(nativeClearBuffers(handle))
    fun selectSuggestion(word: String): EngineOutput = parseOutput(nativeSelectSuggestion(handle, word))
    fun insertEmoji(emoji: String): EngineOutput = parseOutput(nativeInsertEmoji(handle, emoji))
    fun setMode(mode: String): EngineOutput = parseOutput(nativeSetMode(handle, mode))
    fun cycleMode(): EngineOutput = parseOutput(nativeCycleMode(handle))
    fun toggleShift(): EngineOutput = parseOutput(nativeToggleShift(handle))
    fun setLayer(layer: String): EngineOutput = parseOutput(nativeSetLayer(handle, layer))
    fun getState(): EngineOutput = parseOutput(nativeGetState(handle))

    fun getLayout(): KeyboardLayout {
        val json = JSONObject(nativeGetLayout(handle))
        val rowsArray = json.getJSONArray("rows")
        val rows = mutableListOf<List<KeyDef>>()
        for (r in 0 until rowsArray.length()) {
            val rowArr = rowsArray.getJSONArray(r)
            val keys = mutableListOf<KeyDef>()
            for (k in 0 until rowArr.length()) {
                val obj = rowArr.getJSONObject(k)
                keys.add(
                    KeyDef(
                        label = obj.getString("label"),
                        output = obj.optString("output", ""),
                        hint = if (obj.has("hint") && !obj.isNull("hint")) obj.getString("hint") else null,
                        kind = obj.getString("kind"),
                        weight = obj.optDouble("weight", 1.0).toFloat()
                    )
                )
            }
            rows.add(keys)
        }
        return KeyboardLayout(
            mode = json.getString("mode"),
            layer = json.getString("layer"),
            shift = json.getString("shift"),
            rows = rows
        )
    }

    fun getEmojis(): List<EmojiCategory> {
        val arr = JSONArray(nativeGetEmojis(handle))
        val list = mutableListOf<EmojiCategory>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val emojisArr = obj.getJSONArray("emojis")
            val emojis = mutableListOf<String>()
            for (j in 0 until emojisArr.length()) {
                emojis.add(emojisArr.getString(j))
            }
            list.add(
                EmojiCategory(
                    name = obj.getString("name"),
                    icon = obj.getString("icon"),
                    emojis = emojis
                )
            )
        }
        return list
    }

    override fun close() {
        if (handle != 0L) {
            nativeDestroy(handle)
            handle = 0L
        }
    }

    private fun parseOutput(rawJson: String): EngineOutput {
        val json = JSONObject(rawJson)
        val suggArr = json.optJSONArray("suggestions")
        val suggestions = mutableListOf<String>()
        if (suggArr != null) {
            for (i in 0 until suggArr.length()) {
                suggestions.add(suggArr.getString(i))
            }
        }
        return EngineOutput(
            deleteBeforeCursor = json.optInt("delete_before_cursor", 0),
            commitText = json.optString("commit_text", ""),
            composingText = json.optString("composing_text", ""),
            rawInput = json.optString("raw_input", ""),
            suggestions = suggestions,
            mode = json.optString("mode", "phonetic"),
            layer = json.optString("layer", "alpha"),
            shift = json.optString("shift", "off"),
            layoutChanged = json.optBoolean("layout_changed", false),
            performEnterAction = json.optBoolean("perform_enter_action", false)
        )
    }

    companion object {
        init {
            System.loadLibrary("sihalakeys_core")
        }

        @JvmStatic
        external fun nativeTransliterate(input: String): String
    }

    private external fun nativeCreate(): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeProcessKey(handle: Long, text: String): String
    private external fun nativeBackspace(handle: Long): String
    private external fun nativeSpace(handle: Long): String
    private external fun nativeEnter(handle: Long): String
    private external fun nativeCommitComposing(handle: Long): String
    private external fun nativeClearBuffers(handle: Long): String
    private external fun nativeSelectSuggestion(handle: Long, word: String): String
    private external fun nativeInsertEmoji(handle: Long, emoji: String): String
    private external fun nativeSetMode(handle: Long, mode: String): String
    private external fun nativeCycleMode(handle: Long): String
    private external fun nativeToggleShift(handle: Long): String
    private external fun nativeSetLayer(handle: Long, layer: String): String
    private external fun nativeGetLayout(handle: Long): String
    private external fun nativeGetEmojis(handle: Long): String
    private external fun nativeGetState(handle: Long): String
}
