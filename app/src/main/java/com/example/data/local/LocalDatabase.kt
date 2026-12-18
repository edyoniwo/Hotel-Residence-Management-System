package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_units")
data class LocalUnitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val unitNumber: String,
    val category: String,
    val stayMode: String,
    val housekeepingStatus: String,
    val occupancyStatus: String,
    val baseRate: Double,
    val dynamicAiRate: Double,
    val currency: String,
    val smartLockId: String,
    val hvacTempCelsius: Long,
    val guestName: String?,
    val guestEmail: String?,
    val digitalKeyToken: String?,
    val stayType: String?,
    val version: Long,
    val updatedAtEpoch: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val mutationId: String,
    val userId: String,
    val operationType: String, // HOUSEKEEPING, HVAC, CHECK_IN, CHECK_OUT, AI_RATE, PAYMENT
    val targetDocId: String,
    val baseVersion: Long,
    val payloadJson: String,
    val summary: String,
    val status: String = "PENDING", // PENDING, CONFLICT, SYNCED
    val conflictReason: String? = null,
    val createdAtEpoch: Long = System.currentTimeMillis()
)

@Dao
interface LocalUnitDao {
    @Query("SELECT * FROM local_units WHERE userId = :userId ORDER BY unitNumber ASC")
    fun observeUnits(userId: String): Flow<List<LocalUnitEntity>>

    @Query("SELECT * FROM local_units WHERE userId = :userId")
    suspend fun getUnitsOnce(userId: String): List<LocalUnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(units: List<LocalUnitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(unit: LocalUnitEntity)
}

@Dao
interface SyncOutboxDao {
    @Query("SELECT * FROM sync_outbox WHERE userId = :userId AND status != 'SYNCED' ORDER BY createdAtEpoch ASC")
    fun observePendingAndConflicts(userId: String): Flow<List<SyncOutboxEntity>>

    @Query("SELECT * FROM sync_outbox WHERE userId = :userId AND status = 'PENDING' ORDER BY createdAtEpoch ASC")
    suspend fun getPendingMutations(userId: String): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncOutboxEntity)

    @Query("UPDATE sync_outbox SET status = :status, conflictReason = :reason WHERE mutationId = :mutationId")
    suspend fun updateStatus(mutationId: String, status: String, reason: String? = null)

    @Query("DELETE FROM sync_outbox WHERE mutationId = :mutationId")
    suspend fun deleteById(mutationId: String)
}

@Database(
    entities = [LocalUnitEntity::class, SyncOutboxEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VanguardRoomDatabase : RoomDatabase() {
    abstract fun unitDao(): LocalUnitDao
    abstract fun outboxDao(): SyncOutboxDao

    companion object {
        @Volatile
        private var INSTANCE: VanguardRoomDatabase? = null

        fun getInstance(context: Context): VanguardRoomDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VanguardRoomDatabase::class.java,
                    "vanguardstay_offline_core.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
