package com.shiftsapp.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shiftsapp.data.Graph
import com.shiftsapp.data.HolidayEntity
import com.shiftsapp.data.ManualLineEntity
import com.shiftsapp.data.NoteEntity
import com.shiftsapp.data.PaySettingsEntity
import com.shiftsapp.data.ScheduleEntity
import com.shiftsapp.data.ShiftEntity
import com.shiftsapp.data.ShiftTypeEntity
import com.shiftsapp.domain.Earnings
import com.shiftsapp.domain.Format
import com.shiftsapp.domain.MonthSummary
import com.shiftsapp.domain.PayCalc
import com.shiftsapp.domain.TemplateFill
import com.shiftsapp.ui.pdf.MonthPdf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShiftView(
    val id: Long,
    val scheduleId: Long?,
    val typeId: Long,
    val name: String,
    val color: Long,
    val startMinutes: Int,
    val endMinutes: Int,
    val breakMinutes: Int,
    val bonus: Double,
    val expense: Double
)

private data class MonthData(
    val shifts: List<ShiftEntity>,
    val notes: Map<Long, String>,
    val holidays: List<HolidayEntity>,
    val lines: List<ManualLineEntity>,
    val overtimeAdjust: Map<String, Double>
)

data class CalendarUi(
    val month: YearMonth,
    val dayShifts: Map<Long, List<ShiftView>>,
    val dayNotes: Map<Long, String>,
    val holidays: Set<Long>,
    val summary: MonthSummary,
    val pay: PaySettingsEntity,
    val types: List<ShiftTypeEntity>,
    val schedules: List<ScheduleEntity>
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(app: android.app.Application) : AndroidViewModel(app) {
    private val db = Graph.db

    val month = MutableStateFlow(YearMonth.now())
    val selectedDay = MutableStateFlow<Long?>(null)

    private val schedules = db.schedules().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val types = db.shiftTypes().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val monthScope = month.flatMapLatest { m ->
        val from = m.atDay(1).toEpochDay()
        val to = m.atEndOfMonth().toEpochDay()
        combine(
            combine(db.shifts().range(from, to), db.notes().range(from, to)) { s, n -> s to n },
            combine(db.holidays().range(from, to), db.manual().range(m.toString()), db.overtime().all()) { h, l, o -> Triple(h, l, o) }
        ) { sn, trio ->
            MonthData(
                sn.first,
                sn.second.associate { it.dateEpochDay to it.text },
                trio.first,
                trio.second,
                trio.third.associate { it.monthKey to it.overtimeHours }
            )
        }
    }

    val ui: StateFlow<CalendarUi?> = combine(
        month, monthScope, schedules, types, db.pay().get()
    ) { m, data, scheds, ty, payOpt ->
        build(m, data, scheds, ty, payOpt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            month.collect { m ->
                val from = YearMonth.of(m.year, 1).atDay(1).toEpochDay()
                val to = YearMonth.of(m.year, 12).atEndOfMonth().toEpochDay()
                TemplateFill.fillRange(db, db.schedules().all().first(), from, to)
            }
        }
    }

    private suspend fun build(m: YearMonth, data: MonthData, scheds: List<ScheduleEntity>, ty: List<ShiftTypeEntity>, payOpt: PaySettingsEntity?): CalendarUi {
        val pay = payOpt ?: return CalendarUi(
            m, emptyMap(), data.notes, data.holidays.map { it.dateEpochDay }.toSet(),
            MonthSummary(), defaultPay(), ty, scheds
        )
        val byType = ty.associateBy { it.id }
        val dayShifts = data.shifts.groupBy { it.dateEpochDay }.mapValues { (_, list) ->
            list.mapNotNull { s ->
                val t = byType[s.shiftTypeId] ?: return@mapNotNull null
                ShiftView(s.id, s.scheduleId, t.id, t.name, t.color, t.startMinutes, t.endMinutes, s.breakMinutes, s.bonus, s.expense)
            }
        }
        val summary = PayCalc.summaryFor(db, m, pay, ty)
        return CalendarUi(m, dayShifts, data.notes, data.holidays.map { it.dateEpochDay }.toSet(), summary, pay, ty, scheds)
    }

    private fun defaultPay(): PaySettingsEntity = PaySettingsEntity(
        salary = 0.0, nightSurcharge = 0.4, nightWindowStart = 0, nightWindowEnd = 0, holidayExtra = 1.0,
        hazardRate = 0.04, personalRate = 0.15, bonusRate = 0.15, acceptMinutes = 20, acceptEnabled = true,
        seniorityPercent = 0.0, seniorityYears = 0.0, seniorityThreshold = 3.0, advancePercent = 0.0,
        alimonyPercent = 0.0, currency = "RUB", taxThresholds = "", taxRates = ""
    )

    fun setMonth(m: YearMonth) { month.value = m }
    fun nextMonth() { month.value = month.value.plusMonths(1) }
    fun prevMonth() { month.value = month.value.minusMonths(1) }
    fun today() { month.value = YearMonth.now() }

    fun openDay(day: Long) { selectedDay.value = day }
    fun closeDay() { selectedDay.value = null }

    fun addManualShift(day: Long, typeId: Long) = viewModelScope.launch {
        db.shifts().insert(ShiftEntity(scheduleId = null, dateEpochDay = day, shiftTypeId = typeId))
    }

    fun removeShift(view: ShiftView) = viewModelScope.launch {
        if (view.scheduleId == null) {
            db.shifts().deleteById(view.id)
        } else {
            val e = db.shifts().byId(view.id) ?: return@launch
            db.shifts().update(e.copy(removed = true))
        }
    }

    fun updateShift(view: ShiftView, breakMinutes: Int, bonus: Double, expense: Double) = viewModelScope.launch {
        val e = db.shifts().byId(view.id) ?: return@launch
        db.shifts().update(e.copy(breakMinutes = breakMinutes, bonus = bonus, expense = expense))
    }

    fun setNote(day: Long, text: String) = viewModelScope.launch {
        db.notes().upsert(NoteEntity(dateEpochDay = day, text = text.trim()))
    }
}

@Composable
fun CalendarScreen(vm: CalendarViewModel = viewModel()) {
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingPdf by remember { mutableStateOf<ByteArray?>(null) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val bytes = pendingPdf
        if (uri != null && bytes != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            pendingPdf = null
        }
    }

    val data = ui
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { vm.prevMonth() }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Предыдущий")
            }
            Text(
                text = data?.month?.let { MonthNames.russian(it) } ?: "",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium
            )
            IconButton(onClick = { vm.nextMonth() }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Следующий")
            }
            TextButton(onClick = { vm.today() }) { Text("Сегодня") }
            TextButton(onClick = {
                val d = data ?: return@TextButton
                scope.launch {
                    pendingPdf = MonthPdf.build(d.month, labelMap(d), d.dayNotes, d.holidays, d.summary, d.pay)
                    pdfLauncher.launch("График_${d.month.year}_" + "%02d".format(d.month.monthValue) + ".pdf")
                }
            }) { Text("PDF") }
        }

        if (data == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Загрузка…") }
        } else {
            MonthGrid(data, onDayClick = { vm.openDay(it) })

            Spacer(Modifier.height(8.dp))
            Card {
                Column(Modifier.padding(10.dp)) {
                    Text("Заработок за месяц", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Смен: ${data.summary.shifts} • Часы: ${Format.hours(data.summary.hours)} (норма ${Format.hours(data.summary.normHours)})", fontSize = 13.sp)
                    Text("Начислено: ${Format.money(data.summary.gross, data.pay.currency)}", fontSize = 13.sp)
                    Text("НДФЛ: ${Format.money(data.summary.tax, data.pay.currency)} • Алименты: ${Format.money(data.summary.alimony, data.pay.currency)}", fontSize = 13.sp)
                    Text("К выплате: ${Format.money(data.summary.net, data.pay.currency)}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        val day = vm.selectedDay.collectAsState().value
        if (day != null && data != null) {
            DayEditor(vm, day, data)
        }
    }
}

private fun labelMap(d: CalendarUi): Map<Long, String> =
    d.dayShifts.mapValues { (_, list) ->
        list.firstOrNull()?.let { v -> v.name + " " + Format.time(v.startMinutes) + "–" + Format.time(v.endMinutes) } ?: ""
    }

object MonthNames {
    fun russian(m: YearMonth): String {
        val names = listOf("Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь")
        return names[m.monthValue - 1] + " " + m.year
    }
}

@Composable
private fun MonthGrid(data: CalendarUi, onDayClick: (Long) -> Unit) {
    val firstDow = (data.month.atDay(1).dayOfWeek.value + 6) % 7
    val len = data.month.lengthOfMonth()
    val weeks = (firstDow + len + 6) / 7
    val dowNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val today = LocalDate.now()

    Column {
        Row(Modifier.fillMaxWidth()) {
            dowNames.forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it, fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
        }
        repeat(weeks) { w ->
            Row(Modifier.fillMaxWidth().height(52.dp)) {
                repeat(7) { c ->
                    val dayNum = w * 7 + c - firstDow + 1
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(1.dp)
                            .background(
                                when {
                                    dayNum in 1..len && data.month.atDay(dayNum).toEpochDay() in data.holidays -> Color(0x22F44336)
                                    dayNum in 1..len && data.month.atDay(dayNum).dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY } -> Color(0x224CAF50)
                                    else -> Color.Transparent
                                },
                                RoundedCornerShape(6.dp)
                            )
                            .clickable(enabled = dayNum in 1..len) { onDayClick(data.month.atDay(dayNum).toEpochDay()) },
                        contentAlignment = Alignment.TopStart
                    ) {
                        if (dayNum in 1..len) {
                            val ep = data.month.atDay(dayNum).toEpochDay()
                            val isToday = today.year == data.month.year && today.monthValue == data.month.monthValue && today.dayOfMonth == dayNum
                            Column(Modifier.padding(3.dp)) {
                                Text(dayNum.toString(), fontSize = 11.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                                data.dayShifts[ep]?.firstOrNull()?.let { v ->
                                    Box(
                                        Modifier
                                            .padding(top = 1.dp)
                                            .background(Color(v.color), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                    ) {
                                        Text(v.name, fontSize = 9.sp, color = Color.White, maxLines = 1)
                                    }
                                }
                                if (data.dayNotes[ep] != null) {
                                    Box(
                                        Modifier
                                            .padding(top = 2.dp)
                                            .size(5.dp)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
