package com.unfollowlens.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComparisonCalculatorTest {

    @Test
    fun `categorizes accounts into Not Following Back, Mutuals, Fans, and Whitelist`() {
        val records = listOf(
            AccountRecord("mutual_friend", isFollower = true, isFollowing = true, followedAtEpochSec = 100L, followerSinceEpochSec = 90L),
            AccountRecord("unreciprocated_1", isFollower = false, isFollowing = true, followedAtEpochSec = 200L, followerSinceEpochSec = null),
            AccountRecord("favorite_brand", isFollower = false, isFollowing = true, followedAtEpochSec = 300L, followerSinceEpochSec = null),
            AccountRecord("loyal_fan", isFollower = true, isFollowing = false, followedAtEpochSec = null, followerSinceEpochSec = 400L)
        )

        val categorized = ComparisonCalculator.categorize(
            records = records,
            whitelistedUsernames = setOf("favorite_brand")
        )

        assertEquals(3, categorized.summary.totalFollowing)
        assertEquals(2, categorized.summary.totalFollowers)
        assertEquals(1, categorized.summary.notFollowingBackCount)
        assertEquals(1, categorized.summary.hiddenByWhitelistCount)
        assertEquals(1, categorized.summary.mutualsCount)
        assertEquals(1, categorized.summary.fansCount)
        assertEquals(1, categorized.summary.whitelistCount)

        assertEquals(listOf("unreciprocated_1"), categorized.notFollowingBack.map { it.username })
        assertEquals(listOf("mutual_friend"), categorized.mutuals.map { it.username })
        assertEquals(listOf("loyal_fan"), categorized.fans.map { it.username })
        assertEquals(listOf("favorite_brand"), categorized.whitelisted.map { it.username })
    }

    @Test
    fun `filters by search query and sorts by A-Z and follow dates`() {
        val items = listOf(
            AccountItem("charlie", isFollower = false, isFollowing = true, followedAtEpochSec = 2000L, followerSinceEpochSec = null, isWhitelisted = false),
            AccountItem("alice", isFollower = false, isFollowing = true, followedAtEpochSec = 3000L, followerSinceEpochSec = null, isWhitelisted = false),
            AccountItem("bob_no_date", isFollower = false, isFollowing = true, followedAtEpochSec = null, followerSinceEpochSec = null, isWhitelisted = false),
            AccountItem("david", isFollower = false, isFollowing = true, followedAtEpochSec = 1000L, followerSinceEpochSec = null, isWhitelisted = false)
        )

        val az = ComparisonCalculator.filterAndSort(items, DashboardTab.NOT_FOLLOWING_BACK, "", SortOption.USERNAME_ASC)
        assertEquals(listOf("alice", "bob_no_date", "charlie", "david"), az.map { it.username })

        val newest = ComparisonCalculator.filterAndSort(items, DashboardTab.NOT_FOLLOWING_BACK, "", SortOption.DATE_NEWEST)
        assertEquals(listOf("alice", "charlie", "david", "bob_no_date"), newest.map { it.username })

        val oldest = ComparisonCalculator.filterAndSort(items, DashboardTab.NOT_FOLLOWING_BACK, "", SortOption.DATE_OLDEST)
        assertEquals(listOf("david", "charlie", "alice", "bob_no_date"), oldest.map { it.username })

        val searched = ComparisonCalculator.filterAndSort(items, DashboardTab.NOT_FOLLOWING_BACK, "@CHAR", SortOption.USERNAME_ASC)
        assertEquals(listOf("charlie"), searched.map { it.username })
    }

    @Test
    fun `calculates New Unfollowers and New Followers between snapshots`() {
        val snapshot1 = listOf(
            AccountRecord("stayed_follower", isFollower = true, isFollowing = true, followedAtEpochSec = 100L, followerSinceEpochSec = 100L),
            AccountRecord("left_and_i_still_follow", isFollower = true, isFollowing = true, followedAtEpochSec = 120L, followerSinceEpochSec = 110L),
            AccountRecord("left_fan", isFollower = true, isFollowing = false, followedAtEpochSec = null, followerSinceEpochSec = 130L)
        )

        val snapshot2 = listOf(
            AccountRecord("stayed_follower", isFollower = true, isFollowing = true, followedAtEpochSec = 100L, followerSinceEpochSec = 100L),
            AccountRecord("left_and_i_still_follow", isFollower = false, isFollowing = true, followedAtEpochSec = 120L, followerSinceEpochSec = null),
            AccountRecord("brand_new_follower", isFollower = true, isFollowing = false, followedAtEpochSec = null, followerSinceEpochSec = 500L)
        )

        val diff = ComparisonCalculator.calculateFollowerDiff(
            previousSnapshotId = 1L,
            previousImportedAtMillis = 1_700_000_000_000L,
            previousRecords = snapshot1,
            currentRecords = snapshot2
        )

        assertEquals(2, diff.newUnfollowers.size)
        // Accounts we still follow sort first among unfollowers
        assertEquals("left_and_i_still_follow", diff.newUnfollowers[0].username)
        assertTrue(diff.newUnfollowers[0].isCurrentlyFollowing)
        assertEquals("left_fan", diff.newUnfollowers[1].username)
        assertFalse(diff.newUnfollowers[1].isCurrentlyFollowing)

        assertEquals(1, diff.newFollowers.size)
        assertEquals("brand_new_follower", diff.newFollowers[0].username)
        assertEquals(500L, diff.newFollowers[0].timestampEpochSec)
    }
}
