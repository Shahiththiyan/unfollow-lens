package com.unfollowlens.app.data.parser

/**
 * Normalized account record extracted from an Instagram export JSON or HTML entry.
 */
data class ParsedAccountEntry(
    val username: String,
    val timestampEpochSec: Long?
)

/**
 * Aggregated result from streaming an Instagram Data Export .zip archive (JSON or HTML).
 */
data class ParsedInstagramExport(
    val followers: Map<String, Long?>,
    val following: Map<String, Long?>,
    val followerFilesParsed: Int,
    val followingFilesParsed: Int
)

/**
 * Structured, user-actionable errors surfaced when an archive cannot be imported.
 */
sealed class ImportError(val title: String, val message: String) {
    data object ThreadsOnlyArchive : ImportError(
        title = "Threads Data Only",
        message = "Found Threads data in this archive, but could not find your Instagram 'connections/followers_and_following/' folder. Please export from your Instagram profile in Meta Accounts Center."
    )

    data object MissingConnectionsFolder : ImportError(
        title = "Missing Followers & Following Folder",
        message = "Could not find 'connections/followers_and_following/' inside this .zip file. In Meta Accounts Center, select 'Followers and following', Date range: 'All time', and Format: 'JSON' or 'HTML'."
    )

    data class MissingRequiredAccountFiles(
        val hasFollowersFile: Boolean,
        val hasFollowingFile: Boolean
    ) : ImportError(
        title = "Incomplete Followers/Following Data",
        message = buildString {
            append("Found 'connections/followers_and_following/', but ")
            when {
                !hasFollowersFile && !hasFollowingFile ->
                    append("neither 'followers_*' nor 'following' (.json or .html) was present.")
                !hasFollowersFile ->
                    append("no 'followers_*' (.json or .html) file was found. Ensure Date range is set to 'All time'.")
                else ->
                    append("'following.json' / 'following.html' was missing. Ensure Date range is set to 'All time'.")
            }
        }
    )

    data object EmptyOrCorruptZip : ImportError(
        title = "Invalid or Empty ZIP File",
        message = "The selected file is empty, corrupted, or not a valid .zip archive. Please pick the original Instagram export .zip file directly."
    )

    data class MalformedExportFile(val entryName: String, val reason: String) : ImportError(
        title = "Invalid Export File",
        message = "Could not parse '$entryName' inside the archive ($reason). Please re-download your Instagram export .zip."
    )
}

class ImportException(val error: ImportError, cause: Throwable? = null) : Exception(error.message, cause)
