package com.bambufoodtruck.pos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CashShiftDao {
    @Query("SELECT * FROM cash_shifts WHERE status = 'OPEN' ORDER BY openedAt DESC LIMIT 1")
    fun getOpenShift(): Flow<CashShiftEntity?>

    @Query("SELECT * FROM cash_shifts WHERE status = 'OPEN' ORDER BY openedAt DESC LIMIT 1")
    suspend fun getOpenShiftOnce(): CashShiftEntity?

    @Query("SELECT * FROM cash_shifts ORDER BY openedAt DESC")
    fun getAllShifts(): Flow<List<CashShiftEntity>>

    @Query("SELECT * FROM cash_shifts ORDER BY openedAt DESC")
    suspend fun getAllShiftsOnce(): List<CashShiftEntity>

    @Query(
        "SELECT * FROM cash_shifts " +
                "WHERE openedAt >= :startMillis AND openedAt <= :endMillis " +
                "ORDER BY openedAt DESC"
    )
    fun getShiftsInRange(
        startMillis: Long,
        endMillis: Long
    ): Flow<List<CashShiftEntity>>

    @Query("SELECT * FROM cash_shifts WHERE id = :id LIMIT 1")
    suspend fun getShiftById(id: String): CashShiftEntity?

    @Query("SELECT MAX(shiftNumber) FROM cash_shifts")
    suspend fun getMaxShiftNumber(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shift: CashShiftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shifts: List<CashShiftEntity>)

    @Update
    suspend fun update(shift: CashShiftEntity)

    @Query("DELETE FROM cash_shifts")
    suspend fun deleteAllShifts()

    @Transaction
    suspend fun replaceAllShifts(shifts: List<CashShiftEntity>) {
        deleteAllShifts()
        if (shifts.isNotEmpty()) {
            insertAll(shifts)
        }
    }
}