package com.unfollowlens.app.data.parser

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/**
 * Streams an official Instagram Data Export `.zip` (in either JSON or HTML format) directly via
 * [ZipInputStream] without writing extracted files to disk.
 */
object InstagramZipParser {

    private const val MAX_SINGLE_ENTRY_BYTES = 64 * 1024 * 1024 // 64 MB safety cap per entry

    private val connectionsFileRegex = Regex(
        pattern = """^(?:.*/)?connections/followers_and_following/([^/]+)$""",
        option = RegexOption.IGNORE_CASE
    )
    private val followersJsonRegex = Regex(
        pattern = """^followers(?:_\d+)?\.json$""",
        option = RegexOption.IGNORE_CASE
    )
    private val followersHtmlRegex = Regex(
        pattern = """^followers(?:_\d+)?\.html?$""",
        option = RegexOption.IGNORE_CASE
    )
    private val followingJsonRegex = Regex(
        pattern = """^following(?:_\d+)?\.json$""",
        option = RegexOption.IGNORE_CASE
    )
    private val followingHtmlRegex = Regex(
        pattern = """^following(?:_\d+)?\.html?$""",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * Reads [inputStream] as a ZIP archive and returns deduplicated follower and following maps.
     */
    fun parse(inputStream: InputStream): ParsedInstagramExport {
        val followersMap = LinkedHashMap<String, Long?>()
        val followingMap = LinkedHashMap<String, Long?>()

        var totalEntries = 0
        var sawConnectionsFolder = false
        var sawThreadsData = false
        var followerFilesParsed = 0
        var followingFilesParsed = 0

        try {
            val zis = ZipInputStream(BufferedInputStream(inputStream))
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val normalizedPath = entry.name
                    .replace('\\', '/')
                    .trimStart('/')

                if (normalizedPath.isNotEmpty() && !normalizedPath.startsWith("__MACOSX/", ignoreCase = true)) {
                    totalEntries++
                }

                if (isThreadsEntry(normalizedPath)) {
                    sawThreadsData = true
                    zis.closeEntry()
                    entry = zis.nextEntry
                    continue
                }

                if (normalizedPath.contains("connections/followers_and_following", ignoreCase = true)) {
                    sawConnectionsFolder = true
                }

                if (!entry.isDirectory) {
                    val match = connectionsFileRegex.matchEntire(normalizedPath)
                    if (match != null) {
                        sawConnectionsFolder = true
                        val fileName = match.groupValues[1]

                        when {
                            followersJsonRegex.matches(fileName) -> {
                                val text = readCurrentEntryUtf8(zis, fileName)
                                val parsed = InstagramJsonDecoder.decodeEntries(text, fileName)
                                mergeEntries(followersMap, parsed)
                                followerFilesParsed++
                            }

                            followersHtmlRegex.matches(fileName) -> {
                                val text = readCurrentEntryUtf8(zis, fileName)
                                val parsed = InstagramHtmlDecoder.decodeEntries(text, fileName)
                                mergeEntries(followersMap, parsed)
                                followerFilesParsed++
                            }

                            followingJsonRegex.matches(fileName) -> {
                                val text = readCurrentEntryUtf8(zis, fileName)
                                val parsed = InstagramJsonDecoder.decodeEntries(text, fileName)
                                mergeEntries(followingMap, parsed)
                                followingFilesParsed++
                            }

                            followingHtmlRegex.matches(fileName) -> {
                                val text = readCurrentEntryUtf8(zis, fileName)
                                val parsed = InstagramHtmlDecoder.decodeEntries(text, fileName)
                                mergeEntries(followingMap, parsed)
                                followingFilesParsed++
                            }
                        }
                    }
                }

                zis.closeEntry()
                entry = zis.nextEntry
            }
        } catch (e: ImportException) {
            throw e
        } catch (e: ZipException) {
            throw ImportException(ImportError.EmptyOrCorruptZip, e)
        } catch (e: Exception) {
            throw ImportException(ImportError.EmptyOrCorruptZip, e)
        }

        if (totalEntries == 0) {
            throw ImportException(ImportError.EmptyOrCorruptZip)
        }

        if (followerFilesParsed > 0 && followingFilesParsed > 0) {
            return ParsedInstagramExport(
                followers = followersMap,
                following = followingMap,
                followerFilesParsed = followerFilesParsed,
                followingFilesParsed = followingFilesParsed
            )
        }

        if (!sawConnectionsFolder) {
            if (sawThreadsData) {
                throw ImportException(ImportError.ThreadsOnlyArchive)
            }
            throw ImportException(ImportError.MissingConnectionsFolder)
        }

        throw ImportException(
            ImportError.MissingRequiredAccountFiles(
                hasFollowersFile = followerFilesParsed > 0,
                hasFollowingFile = followingFilesParsed > 0
            )
        )
    }

    /**
     * Identifies Threads export files/directories so they are never mixed with Instagram relationships.
     */
    internal fun isThreadsEntry(normalizedPath: String): Boolean {
        if (normalizedPath.isEmpty()) return false
        val segments = normalizedPath.lowercase(Locale.ROOT).split('/')
        if (segments.any { it == "threads" }) return true
        val fileName = segments.lastOrNull().orEmpty()
        return fileName.startsWith("threads_") || fileName.contains("threads_followers") || fileName.contains("threads_following")
    }

    private fun mergeEntries(
        target: MutableMap<String, Long?>,
        incoming: List<ParsedAccountEntry>
    ) {
        for (item in incoming) {
            val existing = target[item.username]
            if (!target.containsKey(item.username)) {
                target[item.username] = item.timestampEpochSec
            } else if (existing == null && item.timestampEpochSec != null) {
                target[item.username] = item.timestampEpochSec
            } else if (existing != null && item.timestampEpochSec != null && item.timestampEpochSec > existing) {
                target[item.username] = item.timestampEpochSec
            }
        }
    }

    private fun readCurrentEntryUtf8(zis: ZipInputStream, entryName: String): String {
        val output = ByteArrayOutputStream(8 * 1024)
        val buffer = ByteArray(8 * 1024)
        var totalRead = 0
        while (true) {
            val count = zis.read(buffer)
            if (count == -1) break
            totalRead += count
            if (totalRead > MAX_SINGLE_ENTRY_BYTES) {
                throw ImportException(
                    ImportError.MalformedExportFile(entryName, "Entry exceeds maximum supported size (64 MB)")
                )
            }
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }
}
