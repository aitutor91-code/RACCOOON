package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CipheraDao {

    @Query("SELECT * FROM rooms ORDER BY lastActivityMs DESC")
    fun observeRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms ORDER BY lastActivityMs DESC")
    suspend fun getAllRoomsOnce(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE id = :roomId LIMIT 1")
    fun observeRoom(roomId: String): Flow<RoomEntity?>

    @Query("SELECT * FROM rooms WHERE id = :roomId LIMIT 1")
    suspend fun getRoomById(roomId: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE channelTag = :channelTag LIMIT 1")
    suspend fun getRoomByChannelTag(channelTag: String): RoomEntity?

    @Query("SELECT COUNT(*) FROM rooms")
    suspend fun countRooms(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoom(room: RoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRooms(rooms: List<RoomEntity>)

    @Query("DELETE FROM rooms WHERE moodName = 'EPHEMERAL_BURN'")
    suspend fun deleteEphemeralRooms(): Int

    @Query("DELETE FROM rooms")
    suspend fun deleteAllRooms()

    @Query("SELECT * FROM sealed_envelopes WHERE roomId = :roomId ORDER BY createdAtMs ASC")
    fun observeEnvelopesForRoom(roomId: String): Flow<List<EnvelopeEntity>>

    @Query("SELECT * FROM sealed_envelopes WHERE id = :envelopeId LIMIT 1")
    suspend fun getEnvelopeById(envelopeId: String): EnvelopeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnvelope(envelope: EnvelopeEntity)

    @Query("DELETE FROM sealed_envelopes WHERE expiresAtMs IS NOT NULL AND expiresAtMs <= :nowMs")
    suspend fun deleteExpiredEnvelopes(nowMs: Long): Int

    @Query("DELETE FROM sealed_envelopes WHERE roomId = :roomId")
    suspend fun deleteEnvelopesForRoom(roomId: String): Int

    @Query("DELETE FROM sealed_envelopes")
    suspend fun deleteAllEnvelopes(): Int

    @Query("UPDATE rooms SET isFavorite = :isFavorite WHERE id = :roomId")
    suspend fun setRoomFavorite(roomId: String, isFavorite: Boolean)

    @Query("UPDATE rooms SET lastPreview = '' WHERE id = :roomId")
    suspend fun clearRoomPreview(roomId: String)

    @Query("UPDATE rooms SET lastPreview = ''")
    suspend fun clearAllRoomPreviews()

    @Query("UPDATE sealed_envelopes SET isStarred = :isStarred WHERE id = :envelopeId")
    suspend fun setEnvelopeStarred(envelopeId: String, isStarred: Boolean)

    @Query("SELECT * FROM sealed_envelopes WHERE isStarred = 1 ORDER BY createdAtMs DESC")
    fun observeStarredEnvelopes(): Flow<List<EnvelopeEntity>>

    @Query("SELECT COUNT(*) FROM sealed_envelopes")
    fun observeTotalEnvelopeCount(): Flow<Int>

    @Query("SELECT * FROM local_identity WHERE id = 1 LIMIT 1")
    fun observeIdentity(): Flow<IdentityEntity?>

    @Query("SELECT * FROM local_identity WHERE id = 1 LIMIT 1")
    suspend fun getIdentityOnce(): IdentityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentity(identity: IdentityEntity)
}
