package com.qalam.keyboard.keyboard

/**
 * Complete Arabic, English, Numbers, and Symbols keyboard layouts
 * with Arabic & English punctuation and long-press alternates.
 */
object KeyboardLayouts {

    fun getRows(
        language: KeyboardLanguage,
        mode: KeyboardMode,
        shiftState: ShiftState
    ): List<List<KeySpec>> {
        return when (mode) {
            KeyboardMode.ALPHA -> if (language == KeyboardLanguage.ARABIC) {
                arabicRows()
            } else {
                englishRows(shiftState)
            }
            KeyboardMode.NUMBERS -> numbersRows(language)
            KeyboardMode.SYMBOLS -> symbolsRows(language)
        }
    }

    private fun arabicRows(): List<List<KeySpec>> {
        val row1 = listOf(
            charKey("ض", alts = listOf("َ", "ً")),
            charKey("ص", alts = listOf("ُ", "ٌ")),
            charKey("ث", alts = listOf("ِ", "ٍ")),
            charKey("ق", alts = listOf("ْ", "ّ")),
            charKey("ف"),
            charKey("غ"),
            charKey("ع"),
            charKey("ه", alts = listOf("ة")),
            charKey("خ"),
            charKey("ح"),
            charKey("ج", alts = listOf("چ"))
        )
        val row2 = listOf(
            charKey("ش"),
            charKey("س"),
            charKey("ي", alts = listOf("ى", "ئ", "إ", "أ")),
            charKey("ب", alts = listOf("پ")),
            charKey("ل", alts = listOf("لا", "لأ", "لإ", "لآ")),
            charKey("ا", alts = listOf("أ", "إ", "آ", "ٱ", "ء")),
            charKey("ت", alts = listOf("ة")),
            charKey("ن"),
            charKey("م"),
            charKey("ك", alts = listOf("گ")),
            charKey("ط", alts = listOf("ظ"))
        )
        val row3 = listOf(
            charKey("ذ", weight = 1.0f),
            charKey("ئ", alts = listOf("ء", "ؤ")),
            charKey("ء"),
            charKey("ؤ"),
            charKey("ر"),
            charKey("لا", alts = listOf("لأ", "لإ", "لآ")),
            charKey("ى", alts = listOf("ي")),
            charKey("ة", alts = listOf("ه")),
            charKey("و", alts = listOf("ؤ")),
            charKey("ز", alts = listOf("ذ")),
            KeySpec(label = "⌫", output = "", action = KeyAction.BACKSPACE, weight = 1.35f, isSpecial = true)
        )
        val row4 = listOf(
            KeySpec(label = "١٢٣", output = "", action = KeyAction.MODE_NUMBERS, weight = 1.3f, isSpecial = true),
            charKey("،", alts = listOf("؛", "؟", "!", "…")),
            KeySpec(label = "EN", output = "", action = KeyAction.SWITCH_LANG, weight = 1.0f, isSpecial = true),
            KeySpec(label = "العربية", output = " ", action = KeyAction.SPACE, weight = 4.2f, isSpecial = false),
            charKey(".", alts = listOf("؟", "!", "،", "؛", ":", "-")),
            KeySpec(label = "↵", output = "", action = KeyAction.ENTER, weight = 1.55f, isSpecial = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    private fun englishRows(shiftState: ShiftState): List<List<KeySpec>> {
        fun letter(ch: String, alts: List<String> = emptyList()): KeySpec {
            val out = if (shiftState.isUpper()) ch.uppercase() else ch.lowercase()
            return KeySpec(label = out, output = out, alternates = alts)
        }

        val row1 = listOf(
            letter("q", listOf("1")),
            letter("w", listOf("2")),
            letter("e", listOf("3", "é", "è")),
            letter("r", listOf("4")),
            letter("t", listOf("5")),
            letter("y", listOf("6")),
            letter("u", listOf("7", "ü", "ú")),
            letter("i", listOf("8", "í")),
            letter("o", listOf("9", "ó", "ö")),
            letter("p", listOf("0"))
        )
        val row2 = listOf(
            letter("a", listOf("@", "á", "à", "ä")),
            letter("s", listOf("#", "$")),
            letter("d", listOf("&")),
            letter("f", listOf("_")),
            letter("g", listOf("-")),
            letter("h", listOf("+")),
            letter("j", listOf("(")),
            letter("k", listOf(")")),
            letter("l", listOf("/"))
        )
        val shiftLabel = when (shiftState) {
            ShiftState.OFF -> "⇧"
            ShiftState.ONCE -> "⬆"
            ShiftState.CAPS_LOCK -> "⇪"
        }
        val row3 = listOf(
            KeySpec(label = shiftLabel, output = "", action = KeyAction.SHIFT, weight = 1.35f, isSpecial = true),
            letter("z", listOf("*")),
            letter("x", listOf("\"")),
            letter("c", listOf("'")),
            letter("v", listOf(":")),
            letter("b", listOf(";")),
            letter("n", listOf("!")),
            letter("m", listOf("?")),
            KeySpec(label = "⌫", output = "", action = KeyAction.BACKSPACE, weight = 1.35f, isSpecial = true)
        )
        val row4 = listOf(
            KeySpec(label = "?123", output = "", action = KeyAction.MODE_NUMBERS, weight = 1.3f, isSpecial = true),
            charKey(",", alts = listOf(";", ":", "!", "?")),
            KeySpec(label = "AR", output = "", action = KeyAction.SWITCH_LANG, weight = 1.0f, isSpecial = true),
            KeySpec(label = "English", output = " ", action = KeyAction.SPACE, weight = 4.2f, isSpecial = false),
            charKey(".", alts = listOf("?", "!", ",", ":", "-", "_", "/")),
            KeySpec(label = "↵", output = "", action = KeyAction.ENTER, weight = 1.55f, isSpecial = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    private fun numbersRows(language: KeyboardLanguage): List<List<KeySpec>> {
        val row1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").mapIndexed { idx, d ->
            val arabicDigit = ('٠' + (idx + 1) % 10).toString()
            if (language == KeyboardLanguage.ARABIC) {
                charKey(d, alts = listOf(arabicDigit))
            } else {
                charKey(d, alts = listOf(arabicDigit))
            }
        }
        val row2 = listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map { charKey(it) }
        val row3 = listOf(
            KeySpec(label = "=\\<", output = "", action = KeyAction.MODE_SYMBOLS, weight = 1.4f, isSpecial = true),
            charKey("*"),
            charKey("\""),
            charKey("'"),
            charKey(":"),
            charKey(";"),
            charKey("!"),
            charKey(if (language == KeyboardLanguage.ARABIC) "؟" else "?"),
            KeySpec(label = "⌫", output = "", action = KeyAction.BACKSPACE, weight = 1.4f, isSpecial = true)
        )
        val alphaLabel = if (language == KeyboardLanguage.ARABIC) "أبج" else "ABC"
        val row4 = listOf(
            KeySpec(label = alphaLabel, output = "", action = KeyAction.MODE_ALPHA, weight = 1.4f, isSpecial = true),
            charKey(if (language == KeyboardLanguage.ARABIC) "،" else ","),
            KeySpec(label = " ", output = " ", action = KeyAction.SPACE, weight = 4.6f),
            charKey("."),
            KeySpec(label = "↵", output = "", action = KeyAction.ENTER, weight = 1.5f, isSpecial = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    private fun symbolsRows(language: KeyboardLanguage): List<List<KeySpec>> {
        val row1 = listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△").map { charKey(it) }
        val row2 = listOf("£", "€", "¥", "¢", "^", "°", "=", "{", "}", "\\").map { charKey(it) }
        val row3 = listOf(
            KeySpec(label = "?123", output = "", action = KeyAction.MODE_NUMBERS, weight = 1.4f, isSpecial = true),
            charKey("%"),
            charKey("©"),
            charKey("®"),
            charKey("™"),
            charKey("✓"),
            charKey("["),
            charKey("]"),
            KeySpec(label = "⌫", output = "", action = KeyAction.BACKSPACE, weight = 1.4f, isSpecial = true)
        )
        val alphaLabel = if (language == KeyboardLanguage.ARABIC) "أبج" else "ABC"
        val row4 = listOf(
            KeySpec(label = alphaLabel, output = "", action = KeyAction.MODE_ALPHA, weight = 1.4f, isSpecial = true),
            charKey("<"),
            KeySpec(label = " ", output = " ", action = KeyAction.SPACE, weight = 4.6f),
            charKey(">"),
            KeySpec(label = "↵", output = "", action = KeyAction.ENTER, weight = 1.5f, isSpecial = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    private fun charKey(
        ch: String,
        weight: Float = 1.0f,
        alts: List<String> = emptyList()
    ): KeySpec = KeySpec(label = ch, output = ch, action = KeyAction.CHARACTER, weight = weight, alternates = alts)
}
