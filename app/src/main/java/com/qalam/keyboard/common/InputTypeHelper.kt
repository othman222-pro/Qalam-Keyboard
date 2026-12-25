package com.qalam.keyboard.common

import android.text.InputType
import android.view.inputmethod.EditorInfo

/**
 * Inspects EditorInfo to determine privacy constraints, input specialization,
 * multiline support, and editor action semantics.
 */
data class InputFieldProfile(
    val isPassword: Boolean,
    val isNoPersonalizedLearning: Boolean,
    val isNumeric: Boolean,
    val isPhone: Boolean,
    val isEmail: Boolean,
    val isUri: Boolean,
    val isMultiline: Boolean,
    val isCodeOrTerminal: Boolean,
    val imeAction: Int,
    val allowsLearning: Boolean,
    val allowsClipboardCapture: Boolean,
    val allowsAutocorrect: Boolean
)

object InputTypeHelper {
    fun analyze(editorInfo: EditorInfo?): InputFieldProfile {
        if (editorInfo == null) {
            return InputFieldProfile(
                isPassword = false,
                isNoPersonalizedLearning = false,
                isNumeric = false,
                isPhone = false,
                isEmail = false,
                isUri = false,
                isMultiline = false,
                isCodeOrTerminal = false,
                imeAction = EditorInfo.IME_ACTION_NONE,
                allowsLearning = true,
                allowsClipboardCapture = true,
                allowsAutocorrect = true
            )
        }

        val inputType = editorInfo.inputType
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val flags = inputType and InputType.TYPE_MASK_FLAGS

        val isPassword = when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }

        val isNoPersonalizedLearning =
            (editorInfo.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0

        val isNumeric = inputClass == InputType.TYPE_CLASS_NUMBER ||
            inputClass == InputType.TYPE_CLASS_DATETIME
        val isPhone = inputClass == InputType.TYPE_CLASS_PHONE
        val isEmail = inputClass == InputType.TYPE_CLASS_TEXT &&
            (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)
        val isUri = inputClass == InputType.TYPE_CLASS_TEXT &&
            variation == InputType.TYPE_TEXT_VARIATION_URI
        val isMultiline = (flags and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0

        val pkg = editorInfo.packageName?.lowercase().orEmpty()
        val isCodeOrTerminal = pkg.contains("termux") ||
            pkg.contains("terminal") ||
            pkg.contains("connectbot") ||
            pkg.contains("juicessh") ||
            pkg.contains("acode") ||
            isUri || isEmail

        val imeAction = editorInfo.imeOptions and EditorInfo.IME_MASK_ACTION
        val noSuggestions = (flags and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0

        val allowsLearning = !isPassword && !isNoPersonalizedLearning && !isNumeric && !isPhone
        val allowsClipboardCapture = !isPassword && !isNoPersonalizedLearning
        val allowsAutocorrect = allowsLearning && !noSuggestions && !isCodeOrTerminal && !isUri && !isEmail

        return InputFieldProfile(
            isPassword = isPassword,
            isNoPersonalizedLearning = isNoPersonalizedLearning,
            isNumeric = isNumeric,
            isPhone = isPhone,
            isEmail = isEmail,
            isUri = isUri,
            isMultiline = isMultiline,
            isCodeOrTerminal = isCodeOrTerminal,
            imeAction = imeAction,
            allowsLearning = allowsLearning,
            allowsClipboardCapture = allowsClipboardCapture,
            allowsAutocorrect = allowsAutocorrect
        )
    }
}
