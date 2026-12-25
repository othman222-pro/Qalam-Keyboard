package com.qalam.keyboard.extra_keys

/**
 * Represents a single key in the persistent extra keys row.
 */
enum class ExtraKeyType {
    ESC,
    ALT,
    CTRL,
    HOME,
    END,
    TAB,
    ARROW_LEFT,
    ARROW_RIGHT,
    ARROW_DOWN,
    ARROW_UP,
    CARET,
    CUSTOM_TEXT;

    val isModifier: Boolean
        get() = this == ALT || this == CTRL
}

data class ExtraKeyItem(
    val id: String,
    val type: ExtraKeyType,
    val label: String,
    val value: String = ""
) {
    fun serialize(): String {
        val safeLabel = label.replace("|", "\\p").replace("\n", "\\n")
        val safeValue = value.replace("|", "\\p").replace("\n", "\\n")
        return listOf(id, type.name, safeLabel, safeValue).joinToString("|")
    }

    companion object {
        fun deserialize(raw: String): ExtraKeyItem? {
            val parts = raw.split("|")
            if (parts.size < 3) return null
            val type = runCatching { ExtraKeyType.valueOf(parts[1]) }.getOrNull() ?: return null
            val label = parts[2].replace("\\p", "|").replace("\\n", "\n")
            val value = parts.getOrNull(3).orEmpty().replace("\\p", "|").replace("\\n", "\n")
            return ExtraKeyItem(id = parts[0], type = type, label = label, value = value)
        }
    }
}

object ExtraKeysDefaults {
    const val DEFAULT_CARET_VALUE = "^"

    /**
     * Exact default extra keys layout specified:
     * Esc | Alt | Home | ^ | ← | → | ↓ | End | Ctrl | Tab
     */
    fun defaultKeys(caretValue: String = DEFAULT_CARET_VALUE): List<ExtraKeyItem> {
        return listOf(
            ExtraKeyItem("esc", ExtraKeyType.ESC, "Esc"),
            ExtraKeyItem("alt", ExtraKeyType.ALT, "Alt"),
            ExtraKeyItem("home", ExtraKeyType.HOME, "Home"),
            ExtraKeyItem("caret", ExtraKeyType.CARET, caretValue, caretValue),
            ExtraKeyItem("left", ExtraKeyType.ARROW_LEFT, "←"),
            ExtraKeyItem("right", ExtraKeyType.ARROW_RIGHT, "→"),
            ExtraKeyItem("down", ExtraKeyType.ARROW_DOWN, "↓"),
            ExtraKeyItem("end", ExtraKeyType.END, "End"),
            ExtraKeyItem("ctrl", ExtraKeyType.CTRL, "Ctrl"),
            ExtraKeyItem("tab", ExtraKeyType.TAB, "Tab")
        )
    }

    fun serializeList(keys: List<ExtraKeyItem>): String {
        return keys.joinToString("\n") { it.serialize() }
    }

    fun deserializeList(raw: String?, caretValue: String = DEFAULT_CARET_VALUE): List<ExtraKeyItem> {
        if (raw.isNullOrBlank()) return defaultKeys(caretValue)
        val parsed = raw.lines()
            .filter { it.isNotBlank() }
            .mapNotNull { ExtraKeyItem.deserialize(it) }
            .map {
                if (it.type == ExtraKeyType.CARET) {
                    it.copy(label = caretValue, value = caretValue)
                } else it
            }
        return parsed.ifEmpty { defaultKeys(caretValue) }
    }
}
