package com.qalam.keyboard.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

data class CapturedClip(
    val text: String,
    val mimeType: String,
    val mediaUri: String?,
    val contentType: ClipboardContentType,
    val isSensitive: Boolean
)

/**
 * Reads accessible clipboard items using compliant Android ClipboardManager APIs.
 * Respects EXTRA_IS_SENSITIVE and never attempts to bypass Android clipboard restrictions.
 */
object ClipboardCaptureHelper {
    private const val EXTRA_IS_SENSITIVE_COMPAT = "android.content.extra.IS_SENSITIVE"

    fun isClipSensitive(description: ClipDescription?): Boolean {
        if (description == null) return false
        val extras = description.extras ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)) {
                return true
            }
        }
        return extras.getBoolean(EXTRA_IS_SENSITIVE_COMPAT, false)
    }

    fun readPrimaryClip(context: Context): CapturedClip? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        if (!cm.hasPrimaryClip()) return null
        val clip: ClipData = try {
            cm.primaryClip
        } catch (_: SecurityException) {
            null
        } ?: return null

        if (clip.itemCount <= 0) return null
        val description = clip.description
        if (isClipSensitive(description)) {
            return CapturedClip(
                text = "",
                mimeType = "text/plain",
                mediaUri = null,
                contentType = ClipboardContentType.TEXT,
                isSensitive = true
            )
        }

        val item = clip.getItemAt(0)
        val mime = if (description != null && description.mimeTypeCount > 0) {
            description.getMimeType(0)
        } else {
            "text/plain"
        }

        val uri = item.uri
        if (uri != null) {
            val type = if (mime.startsWith("image/")) ClipboardContentType.IMAGE else ClipboardContentType.FILE
            val labelText = item.text?.toString()?.takeIf { it.isNotBlank() }
                ?: description?.label?.toString()?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment.orEmpty()
            return CapturedClip(
                text = labelText,
                mimeType = mime,
                mediaUri = uri.toString(),
                contentType = type,
                isSensitive = false
            )
        }

        val plainText = item.text?.toString()
            ?: item.coerceToText(context)?.toString()
            ?: return null
        if (plainText.isBlank()) return null

        return CapturedClip(
            text = plainText,
            mimeType = mime,
            mediaUri = null,
            contentType = ClipboardContentType.TEXT,
            isSensitive = false
        )
    }
}
