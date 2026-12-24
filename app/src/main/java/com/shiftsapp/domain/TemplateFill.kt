package com.shiftsapp.domain

import com.shiftsapp.data.AppDatabase
import com.shiftsapp.data.ScheduleEntity
import com.shiftsapp.data.ShiftEntity

object TemplateFill {
    /** Заполняет диапазон дат сменами по шаблонам графиков, не трогая ручные правки. */
    suspend fun fillRange(db: AppDatabase, schedules: List<ScheduleEntity>, first: Long, last: Long) {
        for (s in schedules.filter { it.active }) {
            for (day in first..last) {
                if (day < s.cycleStartEpochDay) continue
                val typeId = s.shiftForDay(day)
                val existing = db.shifts().find(s.id, day)
                when {
                    existing == null && typeId != null ->
                        db.shifts().insert(ShiftEntity(scheduleId = s.id, dateEpochDay = day, shiftTypeId = typeId))
                    existing != null && typeId == null ->
                        if (!existing.removed) db.shifts().update(existing.copy(removed = true))
                    existing != null && typeId != null ->
                        if (existing.removed || existing.shiftTypeId != typeId)
                            db.shifts().update(existing.copy(removed = false, shiftTypeId = typeId))
                }
            }
        }
    }
}
