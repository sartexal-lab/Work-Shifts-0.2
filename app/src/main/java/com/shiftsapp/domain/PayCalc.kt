package com.shiftsapp.domain

import com.shiftsapp.data.AppDatabase
import com.shiftsapp.data.PaySettingsEntity
import com.shiftsapp.data.ShiftTypeEntity
import java.time.DayOfWeek
import java.time.YearMonth
import kotlinx.coroutines.flow.first

object PayCalc {

    suspend fun salaryFor(db: AppDatabase, m: YearMonth, fallback: Double): Double =
        db.salary().latestFor(m.toString())?.salary ?: fallback

    /** Норма часов: ручная правка имеет приоритет, иначе авторасчёт по праздникам. */
    suspend fun normFor(db: AppDatabase, m: YearMonth): Double {
        val manual = db.monthNorm().observe(m.toString()).first()
        if (manual != null) return manual.normHours
        val hol = db.holidays().rangeList(m.atDay(1).toEpochDay(), m.atEndOfMonth().toEpochDay())
            .map { it.dateEpochDay }.toSet()
        var work = 0
        var reduced = 0
        for (day in 1..m.lengthOfMonth()) {
            val date = m.atDay(day)
            if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) continue
            if (date.toEpochDay() in hol) continue
            work++
            if (date.plusDays(1).toEpochDay() in hol) reduced++
        }
        return work * 8.0 - reduced
    }

    suspend fun taxBaseBefore(db: AppDatabase, m: YearMonth, pay: PaySettingsEntity, ty: List<ShiftTypeEntity>): Double {
        if (m.monthValue == 1) return 0.0
        var base = 0.0
        for (mm in 1 until m.monthValue) {
            val ym = YearMonth.of(m.year, mm)
            val from = ym.atDay(1).toEpochDay()
            val to = ym.atEndOfMonth().toEpochDay()
            val shifts = db.shifts().rangeList(from, to)
            val pairs = shifts.mapNotNull { s -> ty.firstOrNull { it.id == s.shiftTypeId }?.let { s to it } }
            if (pairs.isEmpty()) continue
            val lines = db.manual().rangeList(ym.toString(), ym.toString())
            val s = Earnings.summarize(
                pairs, pay, salaryFor(db, ym, pay.salary), normFor(db, ym),
                db.holidays().rangeList(from, to), lines, 0.0
            )
            base += s.taxBase.coerceAtLeast(0.0)
        }
        return base
    }

    suspend fun summaryFor(db: AppDatabase, m: YearMonth, pay: PaySettingsEntity, ty: List<ShiftTypeEntity>): MonthSummary {
        val from = m.atDay(1).toEpochDay()
        val to = m.atEndOfMonth().toEpochDay()
        val shifts = db.shifts().rangeList(from, to)
        val pairs = shifts.mapNotNull { s -> ty.firstOrNull { it.id == s.shiftTypeId }?.let { s to it } }
        val holidays = db.holidays().rangeList(from, to)
        val lines = db.manual().rangeList(m.toString(), m.toString())
        val salary = salaryFor(db, m, pay.salary)
        val norm = normFor(db, m)
        val base = taxBaseBefore(db, m, pay, ty)
        val override = db.overtime().all().first().firstOrNull { it.monthKey == m.toString() }?.overtimeHours
        return Earnings.summarize(pairs, pay, salary, norm, holidays, lines, base, override)
    }
}
