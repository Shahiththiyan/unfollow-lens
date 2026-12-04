package com.unfollowlens.app.domain

import java.util.Locale

/**
 * Pure Kotlin comparison, filtering, sorting, and snapshot-diff calculator.
 */
object ComparisonCalculator {

    fun categorize(
        records: List<AccountRecord>,
        whitelistedUsernames: Set<String>
    ): CategorizedAccounts {
        var totalFollowing = 0
        var totalFollowers = 0
        var hiddenByWhitelistCount = 0

        val notFollowingBack = ArrayList<AccountItem>()
        val fans = ArrayList<AccountItem>()
        val mutuals = ArrayList<AccountItem>()
        val recordByUsername = HashMap<String, AccountRecord>(records.size)

        for (record in records) {
            recordByUsername[record.username] = record
            if (record.isFollowing) totalFollowing++
            if (record.isFollower) totalFollowers++

            val isWhitelisted = record.username in whitelistedUsernames
            val item = AccountItem(
                username = record.username,
                isFollower = record.isFollower,
                isFollowing = record.isFollowing,
                followedAtEpochSec = record.followedAtEpochSec,
                followerSinceEpochSec = record.followerSinceEpochSec,
                isWhitelisted = isWhitelisted
            )

            when {
                record.isFollowing && record.isFollower -> mutuals.add(item)
                record.isFollowing && !record.isFollower -> {
                    if (isWhitelisted) {
                        hiddenByWhitelistCount++
                    } else {
                        notFollowingBack.add(item)
                    }
                }
                record.isFollower && !record.isFollowing -> fans.add(item)
            }
        }

        // Include every whitelisted username (even if no longer in current snapshot)
        val whitelistedItems = whitelistedUsernames.map { username ->
            val record = recordByUsername[username]
            AccountItem(
                username = username,
                isFollower = record?.isFollower ?: false,
                isFollowing = record?.isFollowing ?: false,
                followedAtEpochSec = record?.followedAtEpochSec,
                followerSinceEpochSec = record?.followerSinceEpochSec,
                isWhitelisted = true
            )
        }

        val summary = DashboardSummary(
            totalFollowing = totalFollowing,
            totalFollowers = totalFollowers,
            notFollowingBackCount = notFollowingBack.size,
            hiddenByWhitelistCount = hiddenByWhitelistCount,
            mutualsCount = mutuals.size,
            fansCount = fans.size,
            whitelistCount = whitelistedItems.size
        )

        return CategorizedAccounts(
            summary = summary,
            notFollowingBack = notFollowingBack,
            fans = fans,
            mutuals = mutuals,
            whitelisted = whitelistedItems
        )
    }

    fun filterAndSort(
        items: List<AccountItem>,
        tab: DashboardTab,
        searchQuery: String,
        sortOption: SortOption
    ): List<AccountItem> {
        val normalizedQuery = searchQuery.trim().removePrefix("@").lowercase(Locale.ROOT)
        val filtered = if (normalizedQuery.isEmpty()) {
            items
        } else {
            items.filter { it.username.contains(normalizedQuery) }
        }

        val comparator: Comparator<AccountItem> = when (sortOption) {
            SortOption.USERNAME_ASC -> compareBy { it.username }
            SortOption.USERNAME_DESC -> compareByDescending { it.username }
            SortOption.DATE_NEWEST -> Comparator { a, b ->
                val tsA = a.relevantTimestamp(tab)
                val tsB = b.relevantTimestamp(tab)
                when {
                    tsA == null && tsB == null -> a.username.compareTo(b.username)
                    tsA == null -> 1 // Place missing timestamps last
                    tsB == null -> -1
                    tsA != tsB -> tsB.compareTo(tsA) // Descending (newest first)
                    else -> a.username.compareTo(b.username)
                }
            }
            SortOption.DATE_OLDEST -> Comparator { a, b ->
                val tsA = a.relevantTimestamp(tab)
                val tsB = b.relevantTimestamp(tab)
                when {
                    tsA == null && tsB == null -> a.username.compareTo(b.username)
                    tsA == null -> 1 // Place missing timestamps last
                    tsB == null -> -1
                    tsA != tsB -> tsA.compareTo(tsB) // Ascending (oldest first)
                    else -> a.username.compareTo(b.username)
                }
            }
        }

        return filtered.sortedWith(comparator)
    }

    /**
     * Calculates New Unfollowers (present in [previousRecords] followers, absent in [currentRecords] followers)
     * and New Followers (present in [currentRecords] followers, absent in [previousRecords] followers).
     */
    fun calculateFollowerDiff(
        previousSnapshotId: Long,
        previousImportedAtMillis: Long,
        previousRecords: List<AccountRecord>,
        currentRecords: List<AccountRecord>
    ): SnapshotDiff {
        val previousFollowers = HashMap<String, AccountRecord>()
        for (rec in previousRecords) {
            if (rec.isFollower) {
                previousFollowers[rec.username] = rec
            }
        }

        val currentFollowers = HashMap<String, AccountRecord>()
        val currentFollowingSet = HashSet<String>()
        for (rec in currentRecords) {
            if (rec.isFollower) {
                currentFollowers[rec.username] = rec
            }
            if (rec.isFollowing) {
                currentFollowingSet.add(rec.username)
            }
        }

        val newUnfollowers = previousFollowers.values
            .asSequence()
            .filter { it.username !in currentFollowers }
            .map { prev ->
                DiffAccountItem(
                    username = prev.username,
                    isCurrentlyFollowing = prev.username in currentFollowingSet,
                    timestampEpochSec = prev.followerSinceEpochSec
                )
            }
            .sortedWith(
                compareByDescending<DiffAccountItem> { it.isCurrentlyFollowing }
                    .thenBy { it.username }
            )
            .toList()

        val newFollowers = currentFollowers.values
            .asSequence()
            .filter { it.username !in previousFollowers }
            .map { curr ->
                DiffAccountItem(
                    username = curr.username,
                    isCurrentlyFollowing = curr.username in currentFollowingSet,
                    timestampEpochSec = curr.followerSinceEpochSec
                )
            }
            .sortedWith(
                Comparator<DiffAccountItem> { a, b ->
                    val tsA = a.timestampEpochSec
                    val tsB = b.timestampEpochSec
                    when {
                        tsA == null && tsB == null -> a.username.compareTo(b.username)
                        tsA == null -> 1
                        tsB == null -> -1
                        tsA != tsB -> tsB.compareTo(tsA)
                        else -> a.username.compareTo(b.username)
                    }
                }
            )
            .toList()

        return SnapshotDiff(
            previousSnapshotId = previousSnapshotId,
            previousImportedAtMillis = previousImportedAtMillis,
            newUnfollowers = newUnfollowers,
            newFollowers = newFollowers
        )
    }
}
