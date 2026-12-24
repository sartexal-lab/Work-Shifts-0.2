package com.shiftsapp.domain

import com.shiftsapp.data.HolidayEntity
import com.shiftsapp.data.ManualLineEntity
import com.shiftsapp.data.LineKind
import com.shiftsapp.data.PaySettingsEntity
import com.shiftsapp.data.ShiftEntity
import com.shiftsapp.data.ShiftTypeEntity

data class MonthSummary(
    val shifts: Int = 0,
    val hours: Double = 0.0,
    val normHours: Double = 0.0,
    val overtimeHours: Double = 0.0,
    val basePay: Double = 0.0,
    val nightHours: Double = 0.0,
    val nightPay: Double = 0.0,
    val holidayHours: Double = 0.0,
    val holidayPay: Double = 0.0,
    val hazard: Double = 0.0,
    val personal: Double = 0.0,
    val bonus: Double = 0.0,
    val seniority: Double = 0.0,
    val acceptPay: Double = 0.0,
    val acceptHours: Double = 0.0,
    val extraIncomeTaxed: Double = 0.0,
    val extraIncomeExempt: Double = 0.0,
    val taxBase: Double = 0.0,
    val gross: Double = 0.0,
    val tax: Double = 0.0,
    val alimony: Double = 0.0,
    val fixedWithhold: Double = 0.0,
    val advance: Double = 0.0,
    val net: Double = 0.0
)

data class ShiftPayDetail(
    val hours: Double,
    val nightHours: Double,
    val holidayHours: Double
)

object Earnings {

    fun hourlyRate(salary: Double, normHours: Double): Double =
        if (normHours > 0.0) salary / normHours else 0.0

    fun r2(v: Double): Double = kotlin.math.round(v * 100.0) / 100.0

    fun rRub(v: Double): Double = kotlin.math.floor(v + 0.5)

    /** Часы смены (без перерыва), ночные часы и праздничные часы. */
    fun detailOfShift(
        type: ShiftTypeEntity,
        shift: ShiftEntity,
        holidayEpochDays: Set<Long>
    ): ShiftPayDetail {
        val start = shift.dateEpochDay * 1440L + type.startMinutes
        val end = shift.dateEpochDay * 1440L + type.endMinutes
        val totalMinutes = (end - start).coerceAtLeast(0)
        val paidMinutes = (totalMinutes - shift.breakMinutes).coerceAtLeast(0)
        val hours = paidMinutes / 60.0

        val nightHours = when {
            type.isNight -> hours
            else -> {
                // Если задано окно ночных часов — считаем пересечение, иначе 0
                0.0
            }
        }

        // Праздничные часы: пересечение длительности смены с праздничными календарными днями
        var holidayMinutes = 0L
        if (holidayEpochDays.isNotEmpty()) {
            val firstDay = shift.dateEpochDay
            val lastDay = (end - 1) / 1440
            var d = firstDay
            while (d <= lastDay) {
                if (holidayEpochDays.contains(d)) {
                    val dayStart = d * 1440L
                    val dayEnd = dayStart + 1440
                    val a = maxOf(start, dayStart)
                    val b = minOf(end, dayEnd)
                    if (b > a) holidayMinutes += (b - a)
                }
                d++
            }
        }
        return ShiftPayDetail(
            hours = hours,
            nightHours = nightHours,
            holidayHours = holidayMinutes / 60.0
        )
    }

    /** НДФЛ по прогрессивной шкале от накопленной базы. */
    fun taxOn(base: Double, pay: PaySettingsEntity): Double {
        val thresholds = parseDoubles(pay.taxThresholds)
        val rates = parseDoubles(pay.taxRates).map { it / 100.0 }
        if (thresholds.isEmpty() || rates.isEmpty()) return base * 0.13
        var remaining = base
        var tax = 0.0
        var prev = 0.0
        for (i in rates.indices) {
            if (remaining <= 0) break
            val upper = thresholds.getOrElse(i) { Double.MAX_VALUE }
            val span = (upper - prev).coerceAtLeast(0.0)
            val chunk = minOf(remaining, span)
            tax += chunk * rates[i]
            remaining -= chunk
            prev = upper
        }
        if (remaining > 0) tax += remaining * rates.last()
        return tax
    }

    fun parseDoubles(s: String): List<Double> =
        s.split(',').mapNotNull { it.trim().toDoubleOrNull() }

    /**
     * Полный расчёт месяца по формулам расчётного листа.
     * taxBaseBefore — накопленная облагаемая база с начала года до начала месяца.
     */
    fun summarize(
        pairs: List<Pair<ShiftEntity, ShiftTypeEntity>>,
        pay: PaySettingsEntity,
        salary: Double,
        normHours: Double,
        holidays: List<HolidayEntity>,
        lines: List<ManualLineEntity>,
        taxBaseBefore: Double,
        overtimeOverride: Double? = null
    ): MonthSummary {
        val rate = hourlyRate(salary, normHours)
        val holidaySet = holidays.map { it.dateEpochDay }.toSet()

        var shiftsCount = 0
        var paidHours = 0.0
        var nightHours = 0.0
        var holidayHours = 0.0
        var bonuses = 0.0
        var expenses = 0.0
        var acceptShifts = 0

        for ((shift, type) in pairs) {
            val d = detailOfShift(type, shift, holidaySet)
            shiftsCount++
            paidHours += d.hours
            nightHours += d.nightHours
            holidayHours += d.holidayHours
            bonuses += shift.bonus
            expenses += shift.expense
            if (pay.acceptEnabled && !type.noAccept) acceptShifts++
        }

        val basePay = r2(rate * paidHours)
        val nightPay = r2(nightHours * rate * pay.nightSurcharge)
        val holidayPay = r2(holidayHours * rate * pay.holidayExtra)
        val sub = basePay + nightPay + holidayPay
        val hazard = r2(sub * pay.hazardRate)
        val base2 = sub + hazard
        val personal = r2(base2 * pay.personalRate)
        val bonus = r2(base2 * pay.bonusRate)
        val seniorityActive = pay.seniorityYears >= pay.seniorityThreshold && pay.seniorityPercent > 0
        val seniority = if (seniorityActive) r2(base2 * pay.seniorityPercent) else 0.0
        val acceptHours = r2((pay.acceptMinutes * acceptShifts) / 60.0)
        val acceptPay = r2(acceptHours * rate)

        val extraExempt = lines.filter { it.kind == LineKind.INCOME_EXEMPT }.sumOf { it.amount }
        val extraTaxed = lines.filter { it.kind == LineKind.INCOME_TAXED }.sumOf { it.amount }

        val gross = base2 + personal + bonus + seniority + acceptPay + bonuses - expenses + extraExempt + extraTaxed

        val monthTaxBase = (base2 + personal + bonus + seniority + acceptPay + bonuses - expenses + extraTaxed).coerceAtLeast(0.0)
        val taxBaseAfter = taxBaseBefore + monthTaxBase
        val tax = rRub(taxOn(taxBaseAfter, pay)) - rRub(taxOn(taxBaseBefore, pay))

        val afterTax = gross - tax
        val alimony = if (pay.alimonyPercent > 0) afterTax * pay.alimonyPercent else 0.0
        val fixedWithhold = lines.filter {
            it.kind == LineKind.WITHHOLD_FIXED || it.kind == LineKind.WITHHOLD_DEBT
        }.sumOf { it.amount }

        val advance = gross * pay.advancePercent / 100.0
        val net = gross - tax - alimony - fixedWithhold - advance

        val overtime = overtimeOverride ?: (paidHours - normHours).coerceAtLeast(0.0)

        return MonthSummary(
            shifts = shiftsCount,
            hours = paidHours,
            normHours = normHours,
            overtimeHours = overtime,
            basePay = basePay,
            nightHours = nightHours,
            nightPay = nightPay,
            holidayHours = holidayHours,
            holidayPay = holidayPay,
            hazard = hazard,
            personal = personal,
            bonus = bonus,
            seniority = seniority,
            acceptPay = acceptPay,
            acceptHours = acceptHours,
            extraIncomeTaxed = extraTaxed,
            extraIncomeExempt = extraExempt,
            taxBase = monthTaxBase,
            gross = gross,
            tax = tax,
            alimony = alimony,
            fixedWithhold = fixedWithhold,
            advance = advance,
            net = net
        )
    }
}
