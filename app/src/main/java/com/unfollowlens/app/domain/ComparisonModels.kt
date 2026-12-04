package com.unfollowlens.app.domain

import androidx.compose.runtime.Immutable
import com.unfollowlens.app.ui.components.DateFormatters

enum class DashboardTab(val label: String) {
    NOT_FOLLOWING_BACK("Not Following"),
    FANS("Fans"),
    MUTUALS("Mutuals"),
    WHITELIST("Ignored")
}

enum class SortOption(val label: String) {
    USERNAME_ASC("A → Z"),
    USERNAME_DESC("Z → A"),
    DATE_NEWEST("Newest first"),
    DATE_OLDEST("Oldest first")
}

data class AccountRecord(
    val username: String,
    val isFollower: Boolean,
    val isFollowing: Boolean,
    val followedAtEpochSec: Long?,
    val followerSinceEpochSec: Long?
)

@Immutable
data class AccountItem(
    val username: String,
    val isFollower: Boolean,
    val isFollowing: Boolean,
    val followedAtEpochSec: Long?,
    val followerSinceEpochSec: Long?,
    val isWhitelisted: Boolean,
    val formattedFollowedDate: String? = DateFormatters.formatEpochSecDate(followedAtEpochSec),
    val formattedFollowerDate: String? = DateFormatters.formatEpochSecDate(followerSinceEpochSec)
) {
    val profileUrl: String
        get() = "https://www.instagram.com/$username/"

    val avatarInitial: String = username.firstOrNull()?.uppercase() ?: "?"

    fun relevantTimestamp(tab: DashboardTab): Long? = when (tab) {
        DashboardTab.FANS -> followerSinceEpochSec ?: followedAtEpochSec
        DashboardTab.NOT_FOLLOWING_BACK,
        DashboardTab.MUTUALS,
        DashboardTab.WHITELIST -> followedAtEpochSec ?: followerSinceEpochSec
    }

    fun subtitleForTab(tab: DashboardTab): String = when (tab) {
        DashboardTab.NOT_FOLLOWING_BACK -> {
            formattedFollowedDate?.let { "You followed on $it" } ?: "Doesn't follow you back"
        }
        DashboardTab.FANS -> {
            formattedFollowerDate?.let { "Follows you since $it" } ?: "Follows you • You don't follow back"
        }
        DashboardTab.MUTUALS -> {
            formattedFollowedDate?.let { "Mutual • Followed $it" } ?: "You follow each other"
        }
        DashboardTab.WHITELIST -> {
            val status = when {
                isFollowing && isFollower -> "Mutual"
                isFollowing -> "Ignored non-follower"
                isFollower -> "Fan"
                else -> "Saved in whitelist"
            }
            val date = formattedFollowedDate ?: formattedFollowerDate
            if (date != null) "$status • $date" else status
        }
    }
}

@Immutable
data class DashboardSummary(
    val totalFollowing: Int = 0,
    val totalFollowers: Int = 0,
    val notFollowingBackCount: Int = 0,
    val hiddenByWhitelistCount: Int = 0,
    val mutualsCount: Int = 0,
    val fansCount: Int = 0,
    val whitelistCount: Int = 0
)

@Immutable
data class CategorizedAccounts(
    val summary: DashboardSummary,
    val notFollowingBack: List<AccountItem>,
    val fans: List<AccountItem>,
    val mutuals: List<AccountItem>,
    val whitelisted: List<AccountItem>
) {
    fun listForTab(tab: DashboardTab): List<AccountItem> = when (tab) {
        DashboardTab.NOT_FOLLOWING_BACK -> notFollowingBack
        DashboardTab.FANS -> fans
        DashboardTab.MUTUALS -> mutuals
        DashboardTab.WHITELIST -> whitelisted
    }
}

@Immutable
data class DiffAccountItem(
    val username: String,
    val isCurrentlyFollowing: Boolean,
    val timestampEpochSec: Long?,
    val formattedDate: String? = DateFormatters.formatEpochSecDate(timestampEpochSec)
) {
    val profileUrl: String
        get() = "https://www.instagram.com/$username/"

    val avatarInitial: String = username.firstOrNull()?.uppercase() ?: "?"
}

@Immutable
data class SnapshotDiff(
    val previousSnapshotId: Long,
    val previousImportedAtMillis: Long,
    val formattedPreviousDate: String = DateFormatters.formatShortSnapshotDate(previousImportedAtMillis),
    val formattedPreviousFullTimestamp: String = DateFormatters.formatSnapshotTimestamp(previousImportedAtMillis),
    val newUnfollowers: List<DiffAccountItem>,
    val newFollowers: List<DiffAccountItem>
)
