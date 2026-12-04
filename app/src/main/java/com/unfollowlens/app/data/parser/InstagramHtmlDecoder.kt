package com.unfollowlens.app.data.parser

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/**
 * Parses official Instagram HTML Data Export files (`followers_1.html`, `followers_2.html`,
 * `following.html`, etc.) across both classic and 2025-2026 Meta Accounts Center HTML templates.
 */
object InstagramHtmlDecoder {

    // Matches <a ... href="...">inner</a> across multi-line HTML
    private val anchorRegex = Regex(
        pattern = """<a\b[^>]*?\bhref\s*=\s*(?:"([^"]*)"|'([^']*)')[^>]*>(.*?)</a>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""[\s\u00A0\u202F]+""")
    private val validUsernameRegex = Regex("""^[a-z0-9._]{1,64}$""")

    private val datePatterns = listOf(
        "MMM d, yyyy h:mm:ss a",
        "MMM d, yyyy, h:mm:ss a",
        "MMM d, yyyy h:mm a",
        "MMM d, yyyy, h:mm a",
        "MMMM d, yyyy h:mm:ss a",
        "MMMM d, yyyy, h:mm:ss a",
        "MMMM d, yyyy h:mm a",
        "MMMM d, yyyy, h:mm a",
        "d MMM yyyy, HH:mm:ss",
        "d MMM yyyy HH:mm:ss",
        "d MMM yyyy, HH:mm",
        "d MMM yyyy HH:mm",
        "d MMM yyyy, h:mm a",
        "d MMM yyyy h:mm a",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm"
    )

    private val englishFormatters: List<DateTimeFormatter> by lazy {
        datePatterns.map { pattern ->
            DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH)
        }
    }

    /**
     * Extracts normalized usernames and optional timestamps from an Instagram export HTML file.
     */
    fun decodeEntries(rawHtml: String, entryFileName: String = "export.html"): List<ParsedAccountEntry> {
        if (rawHtml.isBlank()) return emptyList()

        val matches = anchorRegex.findAll(rawHtml).toList()
        if (matches.isEmpty()) return emptyList()

        val results = ArrayList<ParsedAccountEntry>(matches.size)
        for (index in matches.indices) {
            val match = matches[index]
            val rawHref = (match.groupValues[1].ifEmpty { match.groupValues[2] }).trim()
            val innerHtml = match.groupValues[3]

            val usernameFromHref = extractInstagramProfileUsername(rawHref)
            val username = usernameFromHref ?: extractFallbackAnchorUsername(rawHref, innerHtml)
            if (username == null) continue

            // Inspect the HTML slice between this </a> and the next <a ...> for the follow date
            val tailStart = match.range.last + 1
            val tailEnd = if (index + 1 < matches.size) {
                matches[index + 1].range.first
            } else {
                minOf(rawHtml.length, tailStart + 600)
            }

            val timestampEpochSec = if (tailStart < tailEnd) {
                extractTimestampFromTrailingHtml(rawHtml.substring(tailStart, tailEnd))
            } else {
                null
            }

            results.add(
                ParsedAccountEntry(
                    username = username,
                    timestampEpochSec = timestampEpochSec
                )
            )
        }
        return results
    }

    /**
     * Extracts an Instagram profile username from `(www.)instagram.com/{user}` or
     * `(www.)instagram.com/_u/{user}` while rejecting non-profile hosts (`help.instagram.com`,
     * `about.instagram.com`) and non-profile multi-segment paths (`/accounts/login`, `/p/...`).
     */
    internal fun extractInstagramProfileUsername(rawHref: String): String? {
        if (rawHref.isBlank()) return null
        val unescaped = unescapeHtmlEntities(rawHref).trim()
        val withoutQuery = unescaped
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')

        val lower = withoutQuery.lowercase(Locale.ROOT)
        val pathPart = when {
            lower.startsWith("https://www.instagram.com/") ->
                withoutQuery.substring("https://www.instagram.com/".length)
            lower.startsWith("https://instagram.com/") ->
                withoutQuery.substring("https://instagram.com/".length)
            lower.startsWith("http://www.instagram.com/") ->
                withoutQuery.substring("http://www.instagram.com/".length)
            lower.startsWith("http://instagram.com/") ->
                withoutQuery.substring("http://instagram.com/".length)
            lower.startsWith("_u/") -> withoutQuery
            else -> return null
        }.trim('/')

        if (pathPart.isEmpty()) return null
        val segments = pathPart.split('/').filter { it.isNotBlank() }

        val rawCandidate = when {
            segments.size == 1 -> segments[0]
            segments.size == 2 && segments[0].equals("_u", ignoreCase = true) -> segments[1]
            else -> return null
        }

        val normalized = InstagramJsonDecoder.normalizeUsername(rawCandidate) ?: return null
        return normalized.takeIf { validUsernameRegex.matches(it) }
    }

    private fun extractFallbackAnchorUsername(rawHref: String, innerHtml: String): String? {
        // Only use fallback when href is a relative username link (not an external domain)
        if (rawHref.contains("://")) return null
        val plainText = cleanHtmlText(innerHtml)
        val normalized = InstagramJsonDecoder.normalizeUsername(plainText) ?: return null
        return normalized.takeIf { validUsernameRegex.matches(it) }
    }

    internal fun extractTimestampFromTrailingHtml(trailingHtml: String): Long? {
        // Split by block tags so each <div>Jul 01, 2024 10:00 am</div> becomes an isolated candidate line
        val candidates = trailingHtml
            .replace(Regex("""</?(?:div|p|li|span|td|br|h\d)\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .lineSequence()
            .map { cleanHtmlText(it) }
            .filter { it.length in 8..60 && it.any(Char::isDigit) }
            .take(5)

        val zone = ZoneId.systemDefault()
        for (candidate in candidates) {
            for (formatter in englishFormatters) {
                try {
                    val dateTime = LocalDateTime.parse(candidate, formatter)
                    val epochSec = dateTime.atZone(zone).toEpochSecond()
                    if (epochSec > 0L) return epochSec
                } catch (_: Exception) {
                    // Try next pattern
                }
            }
        }
        return null
    }

    private fun cleanHtmlText(htmlFragment: String): String {
        val withoutTags = htmlTagRegex.replace(htmlFragment, " ")
        val unescaped = unescapeHtmlEntities(withoutTags)
        return whitespaceRegex.replace(unescaped, " ").trim()
    }

    internal fun unescapeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        return input
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("""&#(\d+);""")) { m ->
                val code = m.groupValues[1].toIntOrNull()
                if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
            }
            .replace(Regex("""&#x([0-9a-fA-F]+);""")) { m ->
                val code = m.groupValues[1].toIntOrNull(16)
                if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
            }
    }
}
