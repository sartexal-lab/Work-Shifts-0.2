package com.shiftsapp.ui.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.shiftsapp.data.PaySettingsEntity
import com.shiftsapp.domain.Format
import com.shiftsapp.domain.MonthSummary
import java.io.ByteArrayOutputStream
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object MonthPdf {

    fun build(
        month: YearMonth,
        dayLabels: Map<Long, String>,
        notes: Map<Long, String>,
        holidays: Set<Long>,
        summary: MonthSummary,
        pay: PaySettingsEntity
    ): ByteArray {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas
        val margin = 30f
        var y = margin + 8f

        val title = Paint().apply {
            textSize = 16f; isAntiAlias = true; isFakeBoldText = true; color = Color.BLACK
        }
        val sub = Paint().apply { textSize = 10f; isAntiAlias = true; color = Color.DKGRAY }
        val cellText = Paint().apply { textSize = 9f; isAntiAlias = true; color = Color.BLACK }
        val box = Paint().apply { style = Paint.Style.STROKE; color = Color.LTGRAY; strokeWidth = 0.8f }
        val fill = Paint().apply { style = Paint.Style.FILL; color = Color.WHITE }

        val formatter = DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))
        c.drawText("График смен — " + month.format(formatter).replaceFirstChar { it.uppercaseChar() }, margin, y, title)
        y += 18f

        val width = 595f - margin * 2
        val cols = 7
        val colW = width / cols
        val headerH = 16f
        val rowH = 58f
        val dowNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        val firstDow = (month.atDay(1).dayOfWeek.value + 6) % 7
        val len = month.lengthOfMonth()
        val weeks = (firstDow + len + 6) / 7

        for (i in 0 until cols) {
            val x = margin + i * colW
            fill.color = Color.rgb(238, 238, 238)
            c.drawRect(x, y, x + colW, y + headerH, fill)
            c.drawRect(x, y, x + colW, y + headerH, box)
            c.drawText(dowNames[i], x + 6f, y + 12f, cellText)
        }
        y += headerH

        for (w in 0 until weeks) {
            for (i in 0 until cols) {
                val dayNum = w * cols + i - firstDow + 1
                val x = margin + i * colW
                fill.color = Color.WHITE
                c.drawRect(x, y, x + colW, y + rowH, fill)
                c.drawRect(x, y, x + colW, y + rowH, box)
                if (dayNum in 1..len) {
                    val date = month.atDay(dayNum)
                    val ep = date.toEpochDay()
                    if (ep in holidays) {
                        fill.color = Color.rgb(255, 235, 238)
                        c.drawRect(x, y, x + colW, y + rowH, fill)
                    } else {
                        val dow = date.dayOfWeek
                        if (dow == java.time.DayOfWeek.SATURDAY || dow == java.time.DayOfWeek.SUNDAY) {
                            fill.color = Color.rgb(232, 245, 233)
                            c.drawRect(x, y, x + colW, y + rowH, fill)
                        }
                    }
                    fill.color = Color.WHITE
                    c.drawText(dayNum.toString(), x + 5f, y + 11f, cellText)
                    val label = dayLabels[ep]
                    if (label != null) {
                        cellText.isFakeBoldText = true
                        c.drawText(label, x + 5f, y + 26f, cellText)
                        cellText.isFakeBoldText = false
                    }
                    if (notes[ep] != null) {
                        fill.color = Color.GRAY
                        c.drawCircle(x + colW - 6f, y + 8f, 2.5f, fill)
                        fill.color = Color.WHITE
                    }
                }
            }
            y += rowH
        }

        y += 14f
        title.textSize = 13f
        c.drawText("Сводка за месяц", margin, y, title)
        y += 16f

        fun line(label: String, value: String) {
            c.drawText(label, margin, y, sub)
            val w = sub.measureText(value)
            c.drawText(value, 595f - margin - w, y, sub)
            y += 14f
        }

        line("Смен: ", summary.shifts.toString())
        line("Отработано часов: ", Format.hours(summary.hours))
        line("Норма часов: ", Format.hours(summary.normHours))
        line("Сверхурочные: ", Format.hours(summary.overtimeHours))
        line("Ночные часы: ", Format.hours(summary.nightHours))
        line("Праздничные часы: ", Format.hours(summary.holidayHours))
        line("Оплата по окладу (по часам): ", Format.money(summary.basePay, pay.currency))
        line("Доплата за ночные: ", Format.money(summary.nightPay, pay.currency))
        line("Доплата за праздничные: ", Format.money(summary.holidayPay, pay.currency))
        line("Вредные условия: ", Format.money(summary.hazard, pay.currency))
        line("Персональная надбавка: ", Format.money(summary.personal, pay.currency))
        line("Премия: ", Format.money(summary.bonus, pay.currency))
        if (summary.seniority > 0) line("Выслуга лет: ", Format.money(summary.seniority, pay.currency))
        if (summary.acceptPay > 0) line("Приём смены: ", Format.money(summary.acceptPay, pay.currency))
        if (summary.extraIncomeTaxed > 0) line("Прочие начисления: ", Format.money(summary.extraIncomeTaxed, pay.currency))
        if (summary.extraIncomeExempt > 0) line("Необлагаемые начисления: ", Format.money(summary.extraIncomeExempt, pay.currency))
        line("Начислено: ", Format.money(summary.gross, pay.currency))
        line("НДФЛ: ", Format.money(summary.tax, pay.currency))
        line("Алименты/удержания: ", Format.money(summary.alimony + summary.fixedWithhold, pay.currency))
        line("Аванс: ", Format.money(summary.advance, pay.currency))
        line("К выплате: ", Format.money(summary.net, pay.currency))

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }
}
