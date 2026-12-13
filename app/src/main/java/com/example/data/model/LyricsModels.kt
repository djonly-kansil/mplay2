package com.example.data.model

import androidx.compose.runtime.Immutable

enum class LyricsMode {
    SYNCHRONIZED,
    STATIC
}

enum class LyricsSource {
    EXTERNAL_LRC,
    EMBEDDED,
    NONE
}

@Immutable
data class LyricLine(
    val timestampMs: Long?,
    val primaryText: String,
    val secondaryText: String? = null
)

@Immutable
data class LyricsDocument(
    val title: String? = null,
    val artist: String? = null,
    val offsetMs: Long = 0L,
    val lines: List<LyricLine> = emptyList(),
    val source: LyricsSource = LyricsSource.NONE,
    val hasTimestamps: Boolean = false,
    val languageHint: String? = null,
    val manualLrcUri: String? = null
) {
    val isEmpty: Boolean get() = lines.isEmpty()

    fun effectiveTimestampMs(index: Int): Long? {
        val raw = lines.getOrNull(index)?.timestampMs ?: return null
        return (raw - offsetMs).coerceAtLeast(0L)
    }

    fun toStaticPlainText(): List<String> =
        lines.flatMap { line ->
            buildList {
                if (line.primaryText.isNotBlank()) add(line.primaryText)
                if (!line.secondaryText.isNullOrBlank()) add(line.secondaryText)
                if (line.primaryText.isBlank() && line.secondaryText.isNullOrBlank()) add("")
            }
        }
}
