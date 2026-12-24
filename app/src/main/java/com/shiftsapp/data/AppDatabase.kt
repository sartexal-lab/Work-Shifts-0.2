package com.shiftsapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ShiftTypeEntity::class, ScheduleEntity::class, ShiftEntity::class, NoteEntity::class,
        PaySettingsEntity::class, SalaryEntity::class, MonthNormEntity::class,
        HolidayEntity::class, OvertimeAdjustEntity::class, ManualLineEntity::class, ThemeSettingsEntity::class, FactCheckEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftTypes(): ShiftTypeDao
    abstract fun schedules(): ScheduleDao
    abstract fun shifts(): ShiftDao
    abstract fun notes(): NoteDao
    abstract fun pay(): PayDao
    abstract fun salary(): SalaryDao
    abstract fun monthNorm(): MonthNormDao
    abstract fun holidays(): HolidayDao
    abstract fun overtime(): OvertimeDao
    abstract fun manual(): ManualLineDao
    abstract fun theme(): ThemeDao
    abstract fun factCheck(): FactCheckDao
}

object Graph {
    lateinit var db: AppDatabase
        private set

    fun init(context: Context) {
        if (!::db.isInitialized) {
            db = Room.databaseBuilder(context, AppDatabase::class.java, "shifts.db").build()
            CoroutineScope(Dispatchers.IO).launch { seed() }
        }
    }

    private suspend fun seed() {
        if (db.shiftTypes().count() == 0) {
            db.shiftTypes().insert(ShiftTypeEntity(name = "День", color = 0xFF1976D2, startMinutes = 480, endMinutes = 1200))
            db.shiftTypes().insert(ShiftTypeEntity(name = "Ночь", color = 0xFF512DA8, startMinutes = 1200, endMinutes = 1920, isNight = true))
            db.shiftTypes().insert(ShiftTypeEntity(name = "Спецподготовка", color = 0xFF00897B, startMinutes = 480, endMinutes = 960, noAccept = true))
        }
        if (db.pay().getOnce() == null) {
            db.pay().set(
                PaySettingsEntity(
                    salary = 93726.0, nightSurcharge = 0.40, nightWindowStart = 0, nightWindowEnd = 0,
                    holidayExtra = 1.0, hazardRate = 0.04, personalRate = 0.15, bonusRate = 0.15,
                    acceptMinutes = 20, acceptEnabled = true, seniorityPercent = 0.10,
                    seniorityYears = 0.0, seniorityThreshold = 3.0, advancePercent = 23.0,
                    alimonyPercent = 0.333333333, currency = "RUB",
                    taxThresholds = "2400000,5000000,20000000,50000000",
                    taxRates = "13,15,18,20,22"
                )
            )
        }
        if (db.theme().getOnce() == null) db.theme().set(ThemeSettingsEntity(themeMode = "SYSTEM"))
        db.holidays().insertAll(Holidays.rf2026())
    }
}
