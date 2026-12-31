package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CashMovementDao {
    @Query(
        "SELECT * FROM cash_movements " +
                "WHERE timestamp >= :startOfDayMillis AND timestamp <= :endOfDayMillis " +
                "ORDER BY timestamp DESC"
    )
    fun getMovementsInRange(
        startOfDayMillis: Long,
        endOfDayMillis: Long
    ): Flow<List<CashMovementEntity>>

    @Query("SELECT * FROM cash_movements ORDER BY timestamp DESC")
    fun getAllMovements(): Flow<List<CashMovementEntity>>

    @Query("SELECT * FROM cash_movements ORDER BY timestamp DESC")
    suspend fun getAllMovementsOnce(): List<CashMovementEntity>
    @Query("SELECT * FROM cash_movements WHERE orderId = :orderId ORDER BY timestamp ASC")
    suspend fun getMovementsByOrderId(orderId: String): List<CashMovementEntity>

    @Query("SELECT * FROM cash_movements WHERE shiftId = :shiftId ORDER BY timestamp DESC")
    fun getMovementsByShiftId(shiftId: String): Flow<List<CashMovementEntity>>

    @Query("SELECT * FROM cash_movements WHERE shiftId = :shiftId ORDER BY timestamp ASC")
    suspend fun getMovementsByShiftIdOnce(shiftId: String): List<CashMovementEntity>

    @Query(
        "SELECT COALESCE(SUM(amountUSD), 0.0) FROM cash_movements " +
                "WHERE orderId = :orderId AND type = 'TIP' AND isCancelled = 0"
    )
    suspend fun getTipTotalUSDByOrderId(orderId: String): Double

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(movement: CashMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(movements: List<CashMovementEntity>)

    @Query("UPDATE cash_movements SET isCancelled = 1, isSynced = 0 WHERE id = :id")
    suspend fun cancelMovement(id: String)

    @Query("UPDATE cash_movements SET isCancelled = 1, isSynced = 0 WHERE orderId = :orderId")
    suspend fun cancelMovementsByOrderId(orderId: String)

    @Query("DELETE FROM cash_movements")
    suspend fun deleteAllMovements()

    @Transaction
    suspend fun replaceAllMovements(movements: List<CashMovementEntity>) {
        deleteAllMovements()
        if (movements.isNotEmpty()) {
            insertAll(movements)
        }
    }
}