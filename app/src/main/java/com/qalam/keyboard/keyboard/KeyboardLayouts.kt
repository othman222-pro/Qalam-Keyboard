package com.qalam.keyboard.keyboard

/**
 * Complete Arabic, English, Symbols, Symbols 2, and Calculator Numpad layouts
 * matching the Qalam Keyboard redesign reference proportions and key placement.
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
            KeyboardMode.SYMBOLS, KeyboardMode.NUMBERS -> symbolsPrimaryRows(language)
            KeyboardMode.SYMBOLS2 -> symbolsSecondaryRows(language)
            KeyboardMode.NUMPAD -> numpadRows(language)
        }
    }

    /**
     * Arabic main layout matching the reference image (LTR visual row ordering
     * with superscript Arabic-Indic digits ١..٠ on row 1).
     */
    private fun arabicRows(): List<List<KeySpec>> {
        val row1 = listOf(
            charKey("ض", hint = "١", alts = listOf("َ", "ً", "١")),
            charKey("ص", hint = "٢", alts = listOf("ُ", "ٌ", "٢")),
            charKey("ث", hint = "٣", alts = listOf("ِ", "ٍ", "٣")),
            charKey("ق", hint = "٤", alts = listOf("ْ", "ّ", "٤")),
            charKey("ف", hint = "٥", alts = listOf("٥")),
            charKey("غ", hint = "٦", alts = listOf("٦")),
            charKey("ع", hint = "٧", alts = listOf("٧")),
            charKey("ه", hint = "٨", alts = listOf("ة", "٨")),
            charKey("خ", hint = "٩", alts = listOf("٩")),
            charKey("ح", hint = "٠", alts = listOf("٠")),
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
            charKey("ط")
        )
        val row3 = listOf(
            charKey("ذ"),
            charKey("ء"),
            charKey("ؤ"),
            charKey("ر"),
            charKey("ى", alts = listOf("ي")),
            charKey("ة", alts = listOf("ه")),
            charKey("و", alts = listOf("ؤ")),
            charKey("ز"),
            charKey("ظ"),
            charKey("د"),
            KeySpec(label = "", output = "", action = KeyAction.BACKSPACE, weight = 1.25f, isSpecial = true)
        )
        val row4 = listOf(
            KeySpec(label = "؟٣٢١", output = "", action = KeyAction.MODE_SYMBOLS, weight = 1.55f, isSpecial = true, isPill = true),
            charKey("،", weight = 1.0f, alts = listOf("؛", "؟", "!", "…")).copy(isSpecial = true, hint = "؛"),
            KeySpec(label = "", output = "", action = KeyAction.SWITCH_LANG, weight = 1.05f, isSpecial = false),
            KeySpec(label = "العربية", output = " ", action = KeyAction.SPACE, weight = 4.35f, isSpecial = false),
            charKey(".", weight = 1.0f, alts = listOf("؟", "!", "،", "؛", ":", "-")).copy(isSpecial = true, hint = "؟"),
            KeySpec(label = "", output = "", action = KeyAction.ENTER, weight = 1.55f, isSpecial = true, isAccent = true, isPill = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    private fun englishRows(shiftState: ShiftState): List<List<KeySpec>> {
        fun letter(ch: String, hint: String? = null, alts: List<String> = emptyList()): KeySpec {
            val out = if (shiftState.isUpper()) ch.uppercase() else ch.lowercase()
            return KeySpec(label = out, output = out, hint = hint, alternates = alts)
        }

        val row1 = listOf(
            letter("q", "1", listOf("1")),
            letter("w", "2", listOf("2")),
            letter("e", "3", listOf("3", "é", "è")),
            letter("r", "4", listOf("4")),
            letter("t", "5", listOf("5")),
            letter("y", "6", listOf("6")),
            letter("u", "7", listOf("7", "ü", "ú")),
            letter("i", "8", listOf("8", "í")),
            letter("o", "9", listOf("9", "ó", "ö")),
            letter("p", "0", listOf("0"))
        )
        val row2 = listOf(
            letter("a", alts = listOf("@", "á", "à", "ä")),
            letter("s", alts = listOf("#", "$")),
            letter("d", alts = listOf("&")),
            letter("f", alts = listOf("_")),
            letter("g", alts = listOf("-")),
            letter("h", alts = listOf("+")),
            letter("j", alts = listOf("(")),
            letter("k", alts = listOf(")")),
            letter("l", alts = listOf("/"))
        )
        val shiftLabel = when (shiftState) {
            ShiftState.OFF -> "⇧"
            ShiftState.ONCE -> "⬆"
            ShiftState.CAPS_LOCK -> "⇪"
        }
        val row3 = listOf(
            KeySpec(label = shiftLabel, output = "", action = KeyAction.SHIFT, weight = 1.4f, isSpecial = true),
            letter("z", alts = listOf("*")),
            letter("x", alts = listOf("\"")),
            letter("c", alts = listOf("'")),
            letter("v", alts = listOf(":")),
            letter("b", alts = listOf(";")),
            letter("n", alts = listOf("!")),
            letter("m", alts = listOf("?")),
            KeySpec(label = "", output = "", action = KeyAction.BACKSPACE, weight = 1.4f, isSpecial = true)
        )
        val row4 = listOf(
            KeySpec(label = "?123", output = "", action = KeyAction.MODE_SYMBOLS, weight = 1.55f, isSpecial = true, isPill = true),
            charKey(",", weight = 1.0f, alts = listOf(";", ":", "!", "?")).copy(isSpecial = true, hint = ";"),
            KeySpec(label = "", output = "", action = KeyAction.SWITCH_LANG, weight = 1.05f, isSpecial = false),
            KeySpec(label = "English", output = " ", action = KeyAction.SPACE, weight = 4.35f, isSpecial = false),
            charKey(".", weight = 1.0f, alts = listOf("?", "!", ",", ":", "-", "_", "/")).copy(isSpecial = true, hint = "?"),
            KeySpec(label = "", output = "", action = KeyAction.ENTER, weight = 1.55f, isSpecial = true, isAccent = true, isPill = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    /**
     * Primary symbols layout matching الرموز.jpg:
     * Row 1: ١ ٢ ٣ ٤ ٥ ٦ ٧ ٨ ٩ ٠ (or 1..0 in EN)
     * Row 2: @ # ﷼ _ & - + ( ) /
     * Row 3: =\< ، " ' : ؛ ! ؟ ⌫
     * Row 4: أبج , 12/34 العربية . ↵
     */
    private fun symbolsPrimaryRows(language: KeyboardLanguage): List<List<KeySpec>> {
        val isAr = language == KeyboardLanguage.ARABIC
        val row1 = if (isAr) {
            listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠").mapIndexed { idx, d ->
                charKey(d, alts = listOf(((idx + 1) % 10).toString()))
            }
        } else {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").mapIndexed { idx, d ->
                charKey(d, alts = listOf(('٠' + ((idx + 1) % 10)).toString()))
            }
        }
        val row2 = listOf("@", "#", if (isAr) "﷼" else "$", "_", "&", "-", "+", "(", ")", "/").map { charKey(it) }
        val row3 = listOf(
            KeySpec(label = "=\\<", output = "", action = KeyAction.MODE_SYMBOLS2, weight = 1.45f, isSpecial = true),
            charKey(if (isAr) "،" else ","),
            charKey("\""),
            charKey("'"),
            charKey(":"),
            charKey(if (isAr) "؛" else ";"),
            charKey("!"),
            charKey(if (isAr) "؟" else "?"),
            KeySpec(label = "", output = "", action = KeyAction.BACKSPACE, weight = 1.45f, isSpecial = true)
        )
        val alphaLabel = if (isAr) "أبج" else "ABC"
        val spaceLabel = if (isAr) "العربية" else "English"
        val row4 = listOf(
            KeySpec(label = alphaLabel, output = "", action = KeyAction.MODE_ALPHA, weight = 1.55f, isSpecial = true, isPill = true),
            charKey(if (isAr) "،" else ",", weight = 1.0f).copy(isSpecial = true),
            KeySpec(label = "12\n34", output = "", action = KeyAction.MODE_NUMPAD, weight = 1.0f, isSpecial = false),
            KeySpec(label = spaceLabel, output = " ", action = KeyAction.SPACE, weight = 4.35f),
            charKey(".", weight = 1.0f).copy(isSpecial = true),
            KeySpec(label = "", output = "", action = KeyAction.ENTER, weight = 1.55f, isSpecial = true, isAccent = true, isPill = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    /**
     * Secondary symbols layout matching الرموز2.jpg:
     * Row 1: ~ ` | • √ π ÷ × § △
     * Row 2: £ ¥ $ ¢ ^ ° = { } \
     * Row 3: ؟٣٢١ % © ® ™ ✓ [ ] ⌫
     * Row 4: أبج « 12/34 العربية » ↵
     */
    private fun symbolsSecondaryRows(language: KeyboardLanguage): List<List<KeySpec>> {
        val isAr = language == KeyboardLanguage.ARABIC
        val row1 = listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "△").map { charKey(it) }
        val row2 = listOf("£", "¥", "$", "¢", "^", "°", "=", "{", "}", "\\").map { charKey(it) }
        val sym1Label = if (isAr) "؟٣٢١" else "?123"
        val row3 = listOf(
            KeySpec(label = sym1Label, output = "", action = KeyAction.MODE_SYMBOLS, weight = 1.45f, isSpecial = true),
            charKey("%"),
            charKey("©"),
            charKey("®"),
            charKey("™"),
            charKey("✓"),
            charKey("["),
            charKey("]"),
            KeySpec(label = "", output = "", action = KeyAction.BACKSPACE, weight = 1.45f, isSpecial = true)
        )
        val alphaLabel = if (isAr) "أبج" else "ABC"
        val spaceLabel = if (isAr) "العربية" else "English"
        val row4 = listOf(
            KeySpec(label = alphaLabel, output = "", action = KeyAction.MODE_ALPHA, weight = 1.55f, isSpecial = true, isPill = true),
            charKey("«", weight = 1.0f).copy(isSpecial = true),
            KeySpec(label = "12\n34", output = "", action = KeyAction.MODE_NUMPAD, weight = 1.0f, isSpecial = false),
            KeySpec(label = spaceLabel, output = " ", action = KeyAction.SPACE, weight = 4.35f),
            charKey("»", weight = 1.0f).copy(isSpecial = true),
            KeySpec(label = "", output = "", action = KeyAction.ENTER, weight = 1.55f, isSpecial = true, isAccent = true, isPill = true)
        )
        return listOf(row1, row2, row3, row4)
    }

    /**
     * Calculator-style numeric keypad matching الارقام.jpg:
     * Left column: + - * / (soft blue grouped strip)
     * Center 3x4: 1 2 3 / 4 5 6 / 7 8 9 / , 0 .
     * Right column: % ␣ ⌫ ↵
     * Bottom-left: أبج / ABC pill
     */
    private fun numpadRows(language: KeyboardLanguage): List<List<KeySpec>> {
        val alphaLabel = if (language == KeyboardLanguage.ARABIC) "أبج" else "ABC"
        return listOf(
            listOf(
                charKey("+").copy(isSpecial = true, weight = 1.0f),
                charKey("1", weight = 1.6f),
                charKey("2", weight = 1.6f),
                charKey("3", weight = 1.6f),
                charKey("%").copy(isSpecial = true, weight = 1.05f)
            ),
            listOf(
                charKey("-").copy(isSpecial = true, weight = 1.0f),
                charKey("4", weight = 1.6f),
                charKey("5", weight = 1.6f),
                charKey("6", weight = 1.6f),
                KeySpec(label = "␣", output = " ", action = KeyAction.SPACE, weight = 1.05f, isSpecial = true)
            ),
            listOf(
                charKey("*").copy(isSpecial = true, weight = 1.0f),
                charKey("7", weight = 1.6f),
                charKey("8", weight = 1.6f),
                charKey("9", weight = 1.6f),
                KeySpec(label = "", output = "", action = KeyAction.BACKSPACE, weight = 1.05f, isSpecial = true)
            ),
            listOf(
                KeySpec(label = alphaLabel, output = "", action = KeyAction.MODE_ALPHA, weight = 1.15f, isSpecial = true, isPill = true),
                charKey(",").copy(isSpecial = true, weight = 1.4f),
                charKey("0", weight = 1.8f),
                charKey(".").copy(isSpecial = true, weight = 1.4f),
                KeySpec(label = "", output = "", action = KeyAction.ENTER, weight = 1.15f, isSpecial = true, isAccent = true, isPill = true)
            )
        )
    }

    private fun charKey(
        ch: String,
        weight: Float = 1.0f,
        hint: String? = null,
        alts: List<String> = emptyList()
    ): KeySpec = KeySpec(
        label = ch,
        output = ch,
        action = KeyAction.CHARACTER,
        weight = weight,
        hint = hint,
        alternates = alts
    )
}
