package com.shiftsapp.data

import java.time.LocalDate

object Holidays {
    // Праздники РФ 2026 (нерабочие дни; сокращённый день перед праздником учитывается в норме часов отдельно)
    fun rf2026(): List<HolidayEntity> {
        val d: (Int, Int) -> HolidayEntity = { m, day ->
            HolidayEntity(LocalDate.of(2026, m, day).toEpochDay(), "Праздник")
        }
        return buildList {
            for (day in 1..8) add(d(1, day))            // Новогодние каникулы
            add(d(2, 23))                                // День защитника Отечества
            add(d(3, 8))                                 // Международный женский день
            add(d(3, 9))                                 // перенос с 8 марта (воскресенье)
            add(d(5, 1))                                 // Праздник Весны и Труда
            add(d(5, 9))                                 // День Победы
            add(d(5, 11))                                // перенос с 9 мая (суббота)
            add(d(6, 12))                                // День России
            add(d(11, 4))                                // День народного единства
        }
    }
}
