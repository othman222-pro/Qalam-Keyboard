package com.qalam.keyboard.clipboard

enum class ClipboardContentType {
    TEXT,
    URL,
    CODE,
    IMAGE,
    FILE;

    companion object {
        fun fromString(raw: String?): ClipboardContentType {
            return entries.firstOrNull { it.name == raw } ?: TEXT
        }
    }
}

data class ClipboardItem(
    val id: Long,
    val text: String,
    val contentType: ClipboardContentType,
    val mimeType: String = "text/plain",
    val mediaUri: String? = null,
    val isPinned: Boolean = false,
    val pinnedOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)
