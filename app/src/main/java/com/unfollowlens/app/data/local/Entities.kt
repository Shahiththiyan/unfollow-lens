package com.unfollowlens.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.unfollowlens.app.domain.AccountRecord

@Immutable
@Entity(tableName = "snapshots")
data class SnapshotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val importedAtMillis: Long,
    val sourceFileName: String,
    val followingCount: Int,
    val followersCount: Int,
    val notFollowingBackCount: Int,
    val mutualsCount: Int,
    val fansCount: Int,
    val newUnfollowersCount: Int,
    val newFollowersCount: Int
)

@Entity(
    tableName = "snapshot_accounts",
    primaryKeys = ["snapshotId", "username"],
    foreignKeys = [
        ForeignKey(
            entity = SnapshotEntity::class,
            parentColumns = ["id"],
            childColumns = ["snapshotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["snapshotId"])]
)
data class SnapshotAccountEntity(
    val snapshotId: Long,
    val username: String,
    val isFollower: Boolean,
    val isFollowing: Boolean,
    val followedAtEpochSec: Long?,
    val followerSinceEpochSec: Long?
) {
    fun toDomainRecord(): AccountRecord = AccountRecord(
        username = username,
        isFollower = isFollower,
        isFollowing = isFollowing,
        followedAtEpochSec = followedAtEpochSec,
        followerSinceEpochSec = followerSinceEpochSec
    )
}

@Entity(tableName = "whitelisted_accounts")
data class WhitelistedAccountEntity(
    @PrimaryKey
    val username: String,
    val addedAtMillis: Long
)
