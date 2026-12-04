package com.unfollowlens.app.data.parser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale

@Serializable
internal data class RawRelationshipEntry(
    @SerialName("title") val title: String? = null,
    @SerialName("string_list_data") val stringListData: List<RawStringData>? = null
)

@Serializable
internal data class RawStringData(
    @SerialName("href") val href: String? = null,
    @SerialName("value") val value: String? = null,
    @SerialName("timestamp") val timestamp: Long? = null
)

/**
 * Decodes classic and 2025-2026 Instagram relationship JSON files, normalizes usernames,
 * and repairs Meta's Latin-1 byte-escaped UTF-8 strings.
 */
object InstagramJsonDecoder {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val knownWrapperKeys = listOf(
        "relationships_following",
        "relationships_followers"
    )

    private val markdownLinkRegex = Regex("""^\[([^\]]+)]\(([^)]+)\)$""")

    /**
     * Parses raw JSON text from either a root JSON array (`followers_1.json`) or a wrapped
     * JSON object (`following.json` with `relationships_following`).
     */
    fun decodeEntries(rawJson: String, entryFileName: String = "export.json"): List<ParsedAccountEntry> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()

        val rootElement: JsonElement = try {
            json.parseToJsonElement(trimmed)
        } catch (e: Exception) {
            throw ImportException(
                ImportError.MalformedExportFile(entryFileName, e.message ?: "syntax error"),
                e
            )
        }

        val entryArray: JsonArray = when (rootElement) {
            is JsonArray -> rootElement
            is JsonObject -> findRelationshipArray(rootElement)
                ?: throw ImportException(
                    ImportError.MalformedExportFile(
                        entryFileName,
                        "Expected a JSON array or relationships_* list"
                    )
                )
            else -> throw ImportException(
                ImportError.MalformedExportFile(entryFileName, "Unexpected JSON root element")
            )
        }

        val results = ArrayList<ParsedAccountEntry>(entryArray.size)
        for (element in entryArray) {
            val rawEntry = try {
                json.decodeFromJsonElement<RawRelationshipEntry>(element)
            } catch (e: Exception) {
                throw ImportException(
                    ImportError.MalformedExportFile(entryFileName, "Invalid relationship entry"),
                    e
                )
            }
            extractFromEntry(rawEntry, results)
        }
        return results
    }

    private fun findRelationshipArray(obj: JsonObject): JsonArray? {
        for (key in knownWrapperKeys) {
            val candidate = obj[key]
            if (candidate is JsonArray) return candidate
        }
        // Fallback for future Meta wrapper key renames: pick the first array property
        return obj.values.firstOrNull { it is JsonArray } as? JsonArray
    }

    private fun extractFromEntry(
        entry: RawRelationshipEntry,
        out: MutableList<ParsedAccountEntry>
    ) {
        val listData = entry.stringListData
        if (listData.isNullOrEmpty()) {
            val candidate = normalizeUsername(entry.title)
            if (candidate != null) {
                out.add(ParsedAccountEntry(username = candidate, timestampEpochSec = null))
            }
            return
        }

        for (item in listData) {
            val rawCandidate = item.value?.takeIf { it.isNotBlank() }
                ?: entry.title?.takeIf { it.isNotBlank() }
                ?: extractUsernameFromHref(item.href)

            val normalized = normalizeUsername(rawCandidate)
            if (normalized != null) {
                val ts = normalizeTimestampEpochSec(item.timestamp)
                out.add(ParsedAccountEntry(username = normalized, timestampEpochSec = ts))
            }
        }
    }

    /**
     * Normalizes usernames via Meta UTF-8 byte-unescaping followed by `trim().lowercase()`.
     */
    fun normalizeUsername(raw: String?): String? {
        if (raw == null) return null
        val decoded = decodeMetaUtf8(raw).trim().lowercase(Locale.ROOT)
        return decoded.takeIf { it.isNotEmpty() }
    }

    /**
     * Extracts username from classic (`https://www.instagram.com/user`) and newer
     * (`https://www.instagram.com/_u/user`) href values, stripping accidental markdown links.
     */
    internal fun extractUsernameFromHref(rawHref: String?): String? {
        if (rawHref.isNullOrBlank()) return null
        val cleanedInput = decodeMetaUtf8(rawHref).trim().let { text ->
            markdownLinkRegex.matchEntire(text)?.groupValues?.get(2)?.trim() ?: text
        }

        val withoutQuery = cleanedInput
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')

        val marker = "instagram.com/"
        val idx = withoutQuery.lowercase(Locale.ROOT).indexOf(marker)
        val pathPart = if (idx >= 0) {
            withoutQuery.substring(idx + marker.length)
        } else {
            withoutQuery.substringAfterLast('/')
        }.trim('/')

        if (pathPart.isEmpty()) return null

        val segments = pathPart.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null

        val candidate = if (segments[0].equals("_u", ignoreCase = true) && segments.size >= 2) {
            segments[1]
        } else {
            segments.last()
        }
        return candidate.takeIf { it.isNotBlank() }
    }

    private fun normalizeTimestampEpochSec(timestamp: Long?): Long? {
        if (timestamp == null || timestamp <= 0L) return null
        // Meta exports Unix epoch seconds; convert gracefully if milliseconds are ever encountered
        return if (timestamp > 10_000_000_000L) timestamp / 1000L else timestamp
    }

    /**
     * Meta's JSON exporter encodes UTF-8 multi-byte sequences as ISO-8859-1 `\u00XX` escapes
     * (e.g. "é" -> "\u00c3\u00a9", emojis -> "\u00f0\u009f..."). Once parsed by a JSON reader,
     * those bytes sit as chars in U+0080..U+00FF. This function converts contiguous runs of
     * U+0080..U+00FF back to UTF-8 whenever they form a valid UTF-8 byte sequence.
     */
    fun decodeMetaUtf8(input: String): String {
        if (input.isEmpty() || input.all { it.code < 0x80 }) {
            return input
        }

        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch.code in 0x80..0xFF) {
                val runStart = i
                while (i < input.length && input[i].code in 0x80..0xFF) {
                    i++
                }
                val runLength = i - runStart
                val bytes = ByteArray(runLength) { offset ->
                    input[runStart + offset].code.toByte()
                }
                val decodedRun = tryDecodeStrictUtf8(bytes)
                if (decodedRun != null) {
                    sb.append(decodedRun)
                } else {
                    sb.append(input, runStart, i)
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun tryDecodeStrictUtf8(bytes: ByteArray): String? {
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            null
        }
    }
}
