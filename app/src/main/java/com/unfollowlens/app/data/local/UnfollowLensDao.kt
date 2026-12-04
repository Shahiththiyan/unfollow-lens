package com.unfollowlens.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UnfollowLensDao {

    @Query("SELECT * FROM snapshots ORDER BY importedAtMillis DESC, id DESC")
    fun observeSnapshots(): Flow<List<SnapshotEntity>>

    @Query("SELECT * FROM snapshots ORDER BY importedAtMillis DESC, id DESC LIMIT 1")
    suspend fun getLatestSnapshot(): SnapshotEntity?

    @Query("SELECT * FROM snapshots WHERE id = :snapshotId LIMIT 1")
    suspend fun getSnapshotById(snapshotId: Long): SnapshotEntity?

    @Query(
        """
        SELECT * FROM snapshots
        WHERE (importedAtMillis < :importedAtMillis)
           OR (importedAtMillis = :importedAtMillis AND id < :snapshotId)
        ORDER BY importedAtMillis DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun getPreviousSnapshot(snapshotId: Long, importedAtMillis: Long): SnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: SnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshotAccounts(accounts: List<SnapshotAccountEntity>)

    @Query("SELECT * FROM snapshot_accounts WHERE snapshotId = :snapshotId")
    fun observeAccountsForSnapshot(snapshotId: Long): Flow<List<SnapshotAccountEntity>>

    @Query("SELECT * FROM snapshot_accounts WHERE snapshotId = :snapshotId")
    suspend fun getAccountsForSnapshot(snapshotId: Long): List<SnapshotAccountEntity>

    @Query("DELETE FROM snapshots WHERE id = :snapshotId")
    suspend fun deleteSnapshotById(snapshotId: Long)

    @Query("SELECT username FROM whitelisted_accounts")
    fun observeWhitelistedUsernames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWhitelistedAccount(entity: WhitelistedAccountEntity)

    @Query("DELETE FROM whitelisted_accounts WHERE username = :username")
    suspend fun removeWhitelistedAccount(username: String)
}
