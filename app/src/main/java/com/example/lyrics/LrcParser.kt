package com.example.lyrics

import com.example.data.model.LyricLine
import com.example.data.model.LyricsDocument
import com.example.data.model.LyricsSource
import kotlin.math.abs

object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val META_TAG_REGEX = Regex("""^\[([a-zA-Z]{2,8}):(.*)]$""")

    fun parse(
        rawText: String?,
        source: LyricsSource = LyricsSource.EXTERNAL_LRC,
        manualLrcUri: String? = null
    ): LyricsDocument {
        if (rawText.isNullOrBlank()) {
            return LyricsDocument(source = LyricsSource.NONE)
        }

        val cleaned = rawText.removePrefix("\uFEFF")
        val rawLines = cleaned.split(Regex("""\r\n|\n|\r"""))

        var title: String? = null
        var artist: String? = null
        var languageHint: String? = null
        var offsetMs = 0L

        val timedEntries = mutableListOf<Pair<Long, String>>()
        val plainLines = mutableListOf<String>()

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (plainLines.isNotEmpty() && plainLines.last().isNotEmpty()) {
                    plainLines.add("")
                }
                continue
            }

            val timestampMatches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (timestampMatches.isNotEmpty()) {
                val lyricBody = trimmed.replace(TIMESTAMP_REGEX, "").trim()
                for (match in timestampMatches) {
                    val ts = parseTimestampMs(
                        minutesStr = match.groupValues[1],
                        secondsStr = match.groupValues[2],
                        fractionStr = match.groupValues.getOrNull(3).orEmpty()
                    )
                    if (ts != null) {
                        timedEntries.add(ts to lyricBody)
                    }
                }
                continue
            }

            val metaMatch = META_TAG_REGEX.matchEntire(trimmed)
            if (metaMatch != null) {
                val key = metaMatch.groupValues[1].lowercase()
                val value = metaMatch.groupValues[2].trim()
                when (key) {
                    "ti" -> if (value.isNotEmpty()) title = value
                    "ar" -> if (value.isNotEmpty()) artist = value
                    "la", "lang" -> if (value.isNotEmpty()) languageHint = value.uppercase()
                    "offset" -> offsetMs = value.toLongOrNull() ?: 0L
                }
                continue
            }

            // Skip stray non-lyric bracket tags (e.g. [00:xx.xx malformed)
            if (trimmed.startsWith("[") && trimmed.endsWith("]") && !trimmed.contains(" ")) {
                continue
            }

            plainLines.add(trimmed)
        }

        if (timedEntries.isNotEmpty()) {
            val merged = mergeSynchronizedLines(timedEntries)
            if (merged.isEmpty()) {
                return LyricsDocument(source = LyricsSource.NONE)
            }
            return LyricsDocument(
                title = title,
                artist = artist,
                offsetMs = offsetMs,
                lines = merged,
                source = source,
                hasTimestamps = true,
                languageHint = languageHint ?: inferLanguageHint(merged),
                manualLrcUri = manualLrcUri
            )
        }

        val trimmedPlain = plainLines
            .dropWhile { it.isBlank() }
            .dropLastWhile { it.isBlank() }

        if (trimmedPlain.isEmpty()) {
            return LyricsDocument(source = LyricsSource.NONE)
        }

        val staticLines = trimmedPlain.map { line ->
            val split = splitInlineBilingual(line)
            LyricLine(
                timestampMs = null,
                primaryText = split.first,
                secondaryText = split.second
            )
        }

        return LyricsDocument(
            title = title,
            artist = artist,
            offsetMs = offsetMs,
            lines = staticLines,
            source = source,
            hasTimestamps = false,
            languageHint = languageHint ?: inferLanguageHint(staticLines),
            manualLrcUri = manualLrcUri
        )
    }

    private fun mergeSynchronizedLines(entries: List<Pair<Long, String>>): List<LyricLine> {
        val sorted = entries.sortedBy { it.first }
        val result = mutableListOf<LyricLine>()

        var index = 0
        while (index < sorted.size) {
            val (ts, text) = sorted[index]
            if (text.isBlank()) {
                // Keep instrumental break only if there are subsequent lyric lines
                if (result.isNotEmpty() && index < sorted.lastIndex) {
                    val prev = result.last()
                    if (prev.primaryText.isNotBlank()) {
                        result.add(LyricLine(timestampMs = ts, primaryText = ""))
                    }
                }
                index++
                continue
            }

            // Check if next entry shares nearly the same timestamp (bilingual LRC)
            val next = sorted.getOrNull(index + 1)
            if (next != null && next.second.isNotBlank() && abs(next.first - ts) <= 40L) {
                result.add(
                    LyricLine(
                        timestampMs = ts,
                        primaryText = text,
                        secondaryText = next.second
                    )
                )
                index += 2
            } else {
                val (primary, secondary) = splitInlineBilingual(text)
                result.add(
                    LyricLine(
                        timestampMs = ts,
                        primaryText = primary,
                        secondaryText = secondary
                    )
                )
                index++
            }
        }

        return result.dropWhile { it.primaryText.isBlank() }
            .dropLastWhile { it.primaryText.isBlank() }
    }

    private fun splitInlineBilingual(line: String): Pair<String, String?> {
        val separator = when {
            line.contains(" // ") -> " // "
            line.contains(" || ") -> " || "
            else -> null
        } ?: return line to null

        val parts = line.split(separator, limit = 2)
        val primary = parts[0].trim()
        val secondary = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        return primary to secondary
    }

    private fun parseTimestampMs(
        minutesStr: String,
        secondsStr: String,
        fractionStr: String
    ): Long? {
        val minutes = minutesStr.toLongOrNull() ?: return null
        val seconds = secondsStr.toLongOrNull() ?: return null
        if (seconds >= 60L) return null

        val millis = when (fractionStr.length) {
            0 -> 0L
            1 -> (fractionStr.toLongOrNull() ?: return null) * 100L
            2 -> (fractionStr.toLongOrNull() ?: return null) * 10L
            else -> fractionStr.take(3).toLongOrNull() ?: return null
        }
        return (minutes * 60_000L) + (seconds * 1_000L) + millis
    }

    private fun inferLanguageHint(lines: List<LyricLine>): String? {
        val hasBilingual = lines.any { !it.secondaryText.isNullOrBlank() }
        return if (hasBilingual) "DUAL" else null
    }

    fun findActiveLineIndex(document: LyricsDocument, positionMs: Long): Int {
        if (!document.hasTimestamps || document.lines.isEmpty()) return -1
        var low = 0
        var high = document.lines.lastIndex
        var activeIndex = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            val ts = document.effectiveTimestampMs(mid)
            if (ts != null && ts <= positionMs) {
                activeIndex = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return activeIndex
    }
}
