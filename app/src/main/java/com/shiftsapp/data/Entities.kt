package com.shiftsapp.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "shift_types")
data class ShiftTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    val startMinutes: Int,              // минуты от полуночи (480 = 8:00)
    val endMinutes: Int,                // может быть > 1440 (1920 = 8:00 следующего дня)
    val isNight: Boolean = false,       // вся смена считается ночной
    val noAccept: Boolean = false       // не даёт доплату за приём смены (спецподготовка и т.п.)
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    val cycleStartEpochDay: Long,
    val active: Boolean = true,
    val cycle: String                   // «12,12,0,0,10,10,0,0» — shiftTypeId по дням цикла, 0 = выходной
) {
    fun cycleDays(): List<Long> = cycle.split(',').mapNotNull { it.trim().toLongOrNull() }

    fun shiftForDay(day: Long): Long? {
        val c = cycleDays()
        if (c.isEmpty()) return null
        val idx = Math.floorMod(day - cycleStartEpochDay, c.size.toLong()).toInt()
        val t = c[idx]
        return if (t == 0L) null else t
    }

    fun cycleToText(days: List<Long>): String = days.joinToString(",")
}

@Entity(
    tableName = "shifts",
    indices = [Index(value = ["scheduleId", "dateEpochDay"], unique = true), Index("dateEpochDay")]
)
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long?,              // null = ручная смена
    val dateEpochDay: Long,
    val shiftTypeId: Long,
    val removed: Boolean = false,       // смена графика убрана вручную (восстанавливается при возврате)
    val breakMinutes: Int = 0,
    val bonus: Double = 0.0,
    val expense: Double = 0.0
)

@Entity(tableName = "notes")
data class NoteEntity(@PrimaryKey val dateEpochDay: Long, val text: String)

@Entity(tableName = "pay_settings")
data class PaySettingsEntity(
    @PrimaryKey val id: Long = 1,
    val salary: Double,                 // действующий оклад (история — в salary_history)
    val nightSurcharge: Double,         // 0.40
    val nightWindowStart: Int,          // если >0 — ночные считаются в этом окне (минуты от полуночи)
    val nightWindowEnd: Int,            // конец окна (напр. 360 = 6:00); при 0 — вся ночная смена
    val holidayExtra: Double,           // 1.00 — доплата за праздничные часы
    val hazardRate: Double,             // 0.04
    val personalRate: Double,           // 0.15
    val bonusRate: Double,              // 0.15
    val acceptMinutes: Int,             // минуты за приём смены (20)
    val acceptEnabled: Boolean,
    val seniorityPercent: Double,       // выслуга лет, %
    val seniorityYears: Double,         // стаж в годах
    val seniorityThreshold: Double,     // порог активации (3.0)
    val advancePercent: Double,         // аванс, % от расчётного месяца
    val alimonyPercent: Double,         // ИЛ: доля от дохода после НДФЛ (0.3333)
    val currency: String,
    val taxThresholds: String,          // «2400000,5000000,20000000,50000000»
    val taxRates: String                // «13,15,18,20,22» (проценты)
)

@Entity(tableName = "salary_history")
data class SalaryEntity(
    @PrimaryKey val monthKey: String,   // «2026-11»
    val salary: Double
)

@Entity(tableName = "month_norm")
data class MonthNormEntity(
    @PrimaryKey val monthKey: String,
    val normHours: Double
)

@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey val dateEpochDay: Long,
    val name: String
)

@Entity(tableName = "overtime_adjust")
data class OvertimeAdjustEntity(
    @PrimaryKey val monthKey: String,
    val overtimeHours: Double           // ручное значение сверхурочных за месяц
)

@Entity(tableName = "manual_lines")
data class ManualLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthKey: String,
    val kind: String,                   // INCOME_EXEMPT / INCOME_TAXED / WITHHOLD_FIXED / WITHHOLD_DEBT
    val title: String,
    val amount: Double
)

@Entity(tableName = "theme_settings")
data class ThemeSettingsEntity(
    @PrimaryKey val id: Long = 1,
    val themeMode: String               // SYSTEM / DARK / LIGHT
)

object LineKind {
    const val INCOME_EXEMPT = "INCOME_EXEMPT"   // начисление без НДФЛ (Кафетерий)
    const val INCOME_TAXED = "INCOME_TAXED"     // прочее облагаемое начисление
    const val WITHHOLD_FIXED = "WITHHOLD_FIXED" // удержание фикс. суммой
    const val WITHHOLD_DEBT = "WITHHOLD_DEBT"   // задолженность по ИЛ
}

@Entity(tableName = "fact_check")
data class FactCheckEntity(
    @PrimaryKey val monthKey: String,
    val actualGross: Double,   // начислено по расчётному листу
    val actualNet: Double      // к выплате по расчётному листу
)
