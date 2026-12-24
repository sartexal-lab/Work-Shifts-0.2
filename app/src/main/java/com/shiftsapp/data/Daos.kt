package com.shiftsapp.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftTypeDao {
    @Query("SELECT * FROM shift_types ORDER BY id") fun all(): Flow<List<ShiftTypeEntity>>
    @Query("SELECT COUNT(*) FROM shift_types") suspend fun count(): Int
    @Insert suspend fun insert(e: ShiftTypeEntity): Long
    @Update suspend fun update(e: ShiftTypeEntity)
    @Delete suspend fun delete(e: ShiftTypeEntity)
    @Query("DELETE FROM shift_types WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY id") fun all(): Flow<List<ScheduleEntity>>
    @Query("SELECT COUNT(*) FROM schedules") suspend fun count(): Int
    @Insert suspend fun insert(e: ScheduleEntity): Long
    @Update suspend fun update(e: ScheduleEntity)
    @Query("DELETE FROM schedules WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM shifts WHERE scheduleId = :scheduleId") suspend fun deleteShiftsOf(scheduleId: Long)
}

@Dao
interface ShiftDao {
    @Query("SELECT * FROM shifts WHERE dateEpochDay BETWEEN :from AND :to AND removed = 0")
    fun range(from: Long, to: Long): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts WHERE dateEpochDay BETWEEN :from AND :to")
    suspend fun rangeList(from: Long, to: Long): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE scheduleId = :scheduleId AND dateEpochDay = :day")
    suspend fun find(scheduleId: Long, day: Long): ShiftEntity?

    @Query("SELECT COUNT(*) FROM shifts WHERE dateEpochDay = :day AND removed = 0")
    suspend fun countOnDay(day: Long): Int

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun byId(id: Long): ShiftEntity?

    @Insert suspend fun insert(e: ShiftEntity): Long
    @Update suspend fun update(e: ShiftEntity)
    @Query("DELETE FROM shifts WHERE id = :id") suspend fun deleteById(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE dateEpochDay BETWEEN :from AND :to")
    fun range(from: Long, to: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE dateEpochDay = :day") suspend fun forDay(day: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(e: NoteEntity)
}

@Dao
interface PayDao {
    @Query("SELECT * FROM pay_settings WHERE id = 1") fun get(): Flow<PaySettingsEntity?>
    @Query("SELECT * FROM pay_settings WHERE id = 1") suspend fun getOnce(): PaySettingsEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(e: PaySettingsEntity)
}

@Dao
interface SalaryDao {
    @Query("SELECT * FROM salary_history ORDER BY monthKey") fun all(): Flow<List<SalaryEntity>>
    @Query("SELECT * FROM salary_history WHERE monthKey <= :key ORDER BY monthKey DESC LIMIT 1")
    suspend fun latestFor(key: String): SalaryEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(e: SalaryEntity)
    @Query("DELETE FROM salary_history WHERE monthKey = :key") suspend fun delete(key: String)
}

@Dao
interface FactCheckDao {
    @Query("SELECT * FROM fact_check") fun all(): Flow<List<FactCheckEntity>>
    @Query("SELECT * FROM fact_check WHERE monthKey = :key") suspend fun getOnce(key: String): FactCheckEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(e: FactCheckEntity)
}

@Dao
interface MonthNormDao {
    @Query("SELECT * FROM month_norm") fun all(): Flow<List<MonthNormEntity>>
    @Query("SELECT * FROM month_norm WHERE monthKey = :key") fun observe(key: String): Flow<MonthNormEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(e: MonthNormEntity)
    @Query("DELETE FROM month_norm WHERE monthKey = :key") suspend fun clear(key: String)
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays WHERE dateEpochDay BETWEEN :from AND :to")
    fun range(from: Long, to: Long): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holidays WHERE dateEpochDay BETWEEN :from AND :to")
    suspend fun rangeList(from: Long, to: Long): List<HolidayEntity>

    @Query("SELECT * FROM holidays WHERE dateEpochDay = :day") suspend fun forDay(day: Long): HolidayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<HolidayEntity>)
    @Query("DELETE FROM holidays WHERE dateEpochDay = :day") suspend fun deleteDay(day: Long)
    @Query("DELETE FROM holidays") suspend fun clearAll()
}

@Dao
interface OvertimeDao {
    @Query("SELECT * FROM overtime_adjust") fun all(): Flow<List<OvertimeAdjustEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(e: OvertimeAdjustEntity)
    @Query("DELETE FROM overtime_adjust WHERE monthKey = :key") suspend fun clear(key: String)
}

@Dao
interface ManualLineDao {
    @Query("SELECT * FROM manual_lines WHERE monthKey = :key")
    fun range(key: String): Flow<List<ManualLineEntity>>

    @Query("SELECT * FROM manual_lines WHERE monthKey BETWEEN :from AND :to")
    suspend fun rangeList(from: String, to: String): List<ManualLineEntity>

    @Insert suspend fun insert(e: ManualLineEntity): Long
    @Update suspend fun update(e: ManualLineEntity)
    @Delete suspend fun delete(e: ManualLineEntity)
}

@Dao
interface ThemeDao {
    @Query("SELECT * FROM theme_settings WHERE id = 1") fun get(): Flow<ThemeSettingsEntity?>
    @Query("SELECT * FROM theme_settings WHERE id = 1") suspend fun getOnce(): ThemeSettingsEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(e: ThemeSettingsEntity)
}
