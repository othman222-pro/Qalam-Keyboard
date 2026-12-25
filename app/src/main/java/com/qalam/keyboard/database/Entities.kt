package com.qalam.keyboard.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clipboard_entries",
    indices = [
        Index(value = ["contentHash"]),
        Index(value = ["isPinned", "pinnedOrder", "createdAt"])
    ]
)
data class ClipboardEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val encryptedContent: String,
    val contentHash: String,
    val contentType: String, // TEXT, URL, CODE, IMAGE, FILE
    val mimeType: String = "text/plain",
    val mediaUri: String? = null,
    val isPinned: Boolean = false,
    val pinnedOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val contentLength: Int = 0
)

@Entity(
    tableName = "personal_words",
    indices = [
        Index(value = ["normalizedWord", "language"], unique = true),
        Index(value = ["language", "isPinned", "frequency"])
    ]
)
data class PersonalWordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val word: String,
    val normalizedWord: String,
    val language: String, // "ar" or "en"
    val frequency: Int = 1,
    val lastUsedAt: Long,
    val isPinned: Boolean = false,
    val source: String = "learned" // "learned" or "user"
)

@Entity(
    tableName = "bigrams",
    indices = [
        Index(value = ["prevNormalized", "nextNormalized", "language"], unique = true),
        Index(value = ["prevNormalized", "language", "frequency"])
    ]
)
data class BigramEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val prevNormalized: String,
    val nextWord: String,
    val nextNormalized: String,
    val language: String,
    val frequency: Int = 1,
    val lastUsedAt: Long
)
