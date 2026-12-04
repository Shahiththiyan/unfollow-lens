package com.unfollowlens.app.data.repository

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.unfollowlens.app.data.local.SnapshotAccountEntity
import com.unfollowlens.app.data.local.SnapshotEntity
import com.unfollowlens.app.data.local.UnfollowLensDatabase
import com.unfollowlens.app.data.local.WhitelistedAccountEntity
import com.unfollowlens.app.data.parser.ImportError
import com.unfollowlens.app.data.parser.ImportException
import com.unfollowlens.app.data.parser.InstagramJsonDecoder
import com.unfollowlens.app.data.parser.InstagramZipParser
import com.unfollowlens.app.data.parser.ParsedInstagramExport
import com.unfollowlens.app.domain.AccountRecord
import com.unfollowlens.app.domain.ComparisonCalculator
import com.unfollowlens.app.domain.SnapshotDiff
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class ImportSnapshotOutcome(
    val snapshot: SnapshotEntity,
    val diffFromPrevious: SnapshotDiff?
)

class SnapshotRepository(
    private val database: UnfollowLensDatabase
) {
    private val dao = database.dao()

    fun observeSnapshots(): Flow<List<SnapshotEntity>> = dao.observeSnapshots()

    fun observeAccountsForSnapshot(snapshotId: Long): Flow<List<AccountRecord>> =
        dao.observeAccountsForSnapshot(snapshotId).map { rows ->
            rows.map { it.toDomainRecord() }
        }

    fun observeWhitelist(): Flow<Set<String>> =
        dao.observeWhitelistedUsernames().map { it.toSet() }

    suspend fun importZipUri(
        contentResolver: ContentResolver,
        uri: Uri
    ): ImportSnapshotOutcome = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(contentResolver, uri)
        val parsed = contentResolver.openInputStream(uri)?.use { stream ->
            InstagramZipParser.parse(stream)
        } ?: throw ImportException(ImportError.EmptyOrCorruptZip)

        persistParsedExport(parsed = parsed, sourceFileName = displayName)
    }

    suspend fun persistParsedExport(
        parsed: ParsedInstagramExport,
        sourceFileName: String,
        importedAtMillis: Long = System.currentTimeMillis()
    ): ImportSnapshotOutcome = withContext(Dispatchers.IO) {
        val allUsernames = LinkedHashSet<String>(parsed.followers.size + parsed.following.size).apply {
            addAll(parsed.following.keys)
            addAll(parsed.followers.keys)
        }

        val currentRecords = ArrayList<AccountRecord>(allUsernames.size)
        var notFollowingBackRaw = 0
        var mutualsCount = 0
        var fansCount = 0

        for (username in allUsernames) {
            val isFollower = parsed.followers.containsKey(username)
            val isFollowing = parsed.following.containsKey(username)
            when {
                isFollowing && isFollower -> mutualsCount++
                isFollowing && !isFollower -> notFollowingBackRaw++
                isFollower && !isFollowing -> fansCount++
            }
            currentRecords.add(
                AccountRecord(
                    username = username,
                    isFollower = isFollower,
                    isFollowing = isFollowing,
                    followedAtEpochSec = parsed.following[username],
                    followerSinceEpochSec = parsed.followers[username]
                )
            )
        }

        database.withTransaction {
            val previousSnapshot = dao.getLatestSnapshot()
            val diff = if (previousSnapshot != null) {
                val previousRecords = dao.getAccountsForSnapshot(previousSnapshot.id)
                    .map { it.toDomainRecord() }
                ComparisonCalculator.calculateFollowerDiff(
                    previousSnapshotId = previousSnapshot.id,
                    previousImportedAtMillis = previousSnapshot.importedAtMillis,
                    previousRecords = previousRecords,
                    currentRecords = currentRecords
                )
            } else {
                null
            }

            val snapshotToInsert = SnapshotEntity(
                importedAtMillis = importedAtMillis,
                sourceFileName = sourceFileName,
                followingCount = parsed.following.size,
                followersCount = parsed.followers.size,
                notFollowingBackCount = notFollowingBackRaw,
                mutualsCount = mutualsCount,
                fansCount = fansCount,
                newUnfollowersCount = diff?.newUnfollowers?.size ?: 0,
                newFollowersCount = diff?.newFollowers?.size ?: 0
            )

            val snapshotId = dao.insertSnapshot(snapshotToInsert)

            // Batch-insert in chunks of 500 to keep memory usage tiny on large accounts
            currentRecords.chunked(500).forEach { batch ->
                dao.insertSnapshotAccounts(
                    batch.map { rec ->
                        SnapshotAccountEntity(
                            snapshotId = snapshotId,
                            username = rec.username,
                            isFollower = rec.isFollower,
                            isFollowing = rec.isFollowing,
                            followedAtEpochSec = rec.followedAtEpochSec,
                            followerSinceEpochSec = rec.followerSinceEpochSec
                        )
                    }
                )
            }

            ImportSnapshotOutcome(
                snapshot = snapshotToInsert.copy(id = snapshotId),
                diffFromPrevious = diff
            )
        }
    }

    suspend fun computeDiffAgainstPredecessor(snapshotId: Long): SnapshotDiff? =
        withContext(Dispatchers.IO) {
            val currentSnapshot = dao.getSnapshotById(snapshotId) ?: return@withContext null
            val previousSnapshot = dao.getPreviousSnapshot(
                snapshotId = currentSnapshot.id,
                importedAtMillis = currentSnapshot.importedAtMillis
            ) ?: return@withContext null

            val currentRecords = dao.getAccountsForSnapshot(currentSnapshot.id).map { it.toDomainRecord() }
            val previousRecords = dao.getAccountsForSnapshot(previousSnapshot.id).map { it.toDomainRecord() }

            ComparisonCalculator.calculateFollowerDiff(
                previousSnapshotId = previousSnapshot.id,
                previousImportedAtMillis = previousSnapshot.importedAtMillis,
                previousRecords = previousRecords,
                currentRecords = currentRecords
            )
        }

    suspend fun setWhitelisted(username: String, whitelisted: Boolean) = withContext(Dispatchers.IO) {
        val normalized = InstagramJsonDecoder.normalizeUsername(username) ?: return@withContext
        if (whitelisted) {
            dao.insertWhitelistedAccount(
                WhitelistedAccountEntity(
                    username = normalized,
                    addedAtMillis = System.currentTimeMillis()
                )
            )
        } else {
            dao.removeWhitelistedAccount(normalized)
        }
    }

    suspend fun deleteSnapshot(snapshotId: Long) = withContext(Dispatchers.IO) {
        dao.deleteSnapshotById(snapshotId)
    }

    private fun resolveDisplayName(contentResolver: ContentResolver, uri: Uri): String {
        return try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index)?.takeIf { it.isNotBlank() } else null
                } else {
                    null
                }
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "instagram-export.zip"
        } catch (_: Exception) {
            "instagram-export.zip"
        }
    }
}
