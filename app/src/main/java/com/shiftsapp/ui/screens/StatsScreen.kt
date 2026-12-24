package com.shiftsapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shiftsapp.data.FactCheckEntity
import com.shiftsapp.data.Graph
import com.shiftsapp.data.LineKind
import com.shiftsapp.data.ManualLineEntity
import com.shiftsapp.data.OvertimeAdjustEntity
import com.shiftsapp.data.PaySettingsEntity
import com.shiftsapp.data.ShiftTypeEntity
import com.shiftsapp.domain.PayCalc
import com.shiftsapp.domain.Format
import com.shiftsapp.domain.MonthSummary
import com.shiftsapp.ui.common.SelectField
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatsUi(
    val month: YearMonth,
    val summary: MonthSummary,
    val yearGross: Double,
    val yearNet: Double,
    val pay: PaySettingsEntity,
    val lines: List<ManualLineEntity>,
    val fact: FactCheckEntity?
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(app: android.app.Application) : AndroidViewModel(app) {
    private val db = Graph.db

    val month = MutableStateFlow(YearMonth.now())

    private val types = db.shiftTypes().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<ShiftTypeEntity>())

    val ui: kotlinx.coroutines.flow.StateFlow<StatsUi?> = kotlinx.coroutines.flow.combine(
        month, types, db.pay().get()
    ) { m, ty, payOpt ->
        val pay = payOpt ?: return@combine null
        build(m, ty, pay)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private suspend fun build(m: YearMonth, ty: List<ShiftTypeEntity>, pay: PaySettingsEntity): StatsUi {
        val summary = PayCalc.summaryFor(db, m, pay, ty)
        var yearGross = 0.0
        var yearNet = 0.0
        for (mm in 1..m.monthValue) {
            val s = PayCalc.summaryFor(db, YearMonth.of(m.year, mm), pay, ty)
            yearGross += s.gross
            yearNet += s.net
        }
        val lines = db.manual().rangeList(m.toString(), m.toString())
        val fact = db.factCheck().getOnce(m.toString())
        return StatsUi(m, summary, yearGross, yearNet, pay, lines, fact)
    }

    fun nextMonth() { month.value = month.value.plusMonths(1) }
    fun prevMonth() { month.value = month.value.minusMonths(1) }

    fun setOvertime(hours: Double) = viewModelScope.launch {
        db.overtime().set(OvertimeAdjustEntity(month.value.toString(), hours))
    }

    fun clearOvertime() = viewModelScope.launch {
        db.overtime().clear(month.value.toString())
    }

    fun addLine(kind: String, title: String, amount: Double) = viewModelScope.launch {
        db.manual().insert(ManualLineEntity(monthKey = month.value.toString(), kind = kind, title = title, amount = amount))
    }

    fun deleteLine(e: ManualLineEntity) = viewModelScope.launch { db.manual().delete(e) }

    fun setFact(gross: Double?, net: Double?) = viewModelScope.launch {
        val key = month.value.toString()
        val old = db.factCheck().getOnce(key)
        db.factCheck().set(
            FactCheckEntity(
                monthKey = key,
                actualGross = gross ?: old?.actualGross ?: 0.0,
                actualNet = net ?: old?.actualNet ?: 0.0
            )
        )
    }
}

@Composable
fun StatsScreen(vm: StatsViewModel = viewModel()) {
    val data = vm.ui.collectAsState().value

    if (data == null) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            MonthNav(vm)
            Text("Загрузка…", modifier = Modifier.padding(16.dp))
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
        MonthNav(vm)
        Spacer(Modifier.height(8.dp))

        val cur = data.pay.currency
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Расчёт за месяц", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                RowOf("Смен", data.summary.shifts.toString())
                RowOf("Отработано часов", Format.hours(data.summary.hours))
                RowOf("Норма часов", Format.hours(data.summary.normHours))
                RowOf("Сверхурочные", Format.hours(data.summary.overtimeHours))
                Spacer(Modifier.height(6.dp))
                RowOf("Оплата по окладу", Format.money(data.summary.basePay, cur))
                RowOf("Ночные (" + Format.hours(data.summary.nightHours) + ")", Format.money(data.summary.nightPay, cur))
                RowOf("Праздничные (" + Format.hours(data.summary.holidayHours) + ")", Format.money(data.summary.holidayPay, cur))
                RowOf("Вредные условия", Format.money(data.summary.hazard, cur))
                RowOf("Персональная надбавка", Format.money(data.summary.personal, cur))
                RowOf("Премия", Format.money(data.summary.bonus, cur))
                if (data.summary.seniority > 0) RowOf("Выслуга лет", Format.money(data.summary.seniority, cur))
                if (data.summary.acceptPay > 0) RowOf("Приём смены", Format.money(data.summary.acceptPay, cur))
                if (data.summary.extraIncomeTaxed > 0) RowOf("Прочие начисления", Format.money(data.summary.extraIncomeTaxed, cur))
                if (data.summary.extraIncomeExempt > 0) RowOf("Не облагается НДФЛ", Format.money(data.summary.extraIncomeExempt, cur))
                Spacer(Modifier.height(6.dp))
                RowOf("Начислено", Format.money(data.summary.gross, cur), bold = true)
                RowOf("НДФЛ", Format.money(data.summary.tax, cur))
                RowOf("Алименты (ИЛ)", Format.money(data.summary.alimony, cur))
                if (data.summary.fixedWithhold > 0) RowOf("Прочие удержания", Format.money(data.summary.fixedWithhold, cur))
                RowOf("Аванс", Format.money(data.summary.advance, cur))
                RowOf("К выплате", Format.money(data.summary.net, cur), bold = true)
            }
        }

        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Годовые итоги (с января)", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                RowOf("Начислено за год", Format.money(data.yearGross, cur))
                RowOf("К выплате за год", Format.money(data.yearNet, cur))
            }
        }

        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Сверхурочные за месяц", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Расчёт: ${Format.hours(data.summary.hours - data.summary.normHours).replace("- ч", " ч")} — правится вручную, выплата отгулами не считается помесячно.", fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    com.shiftsapp.ui.common.NumberField("Сверхурочные, ч", data.summary.overtimeHours) { vm.setOvertime(it) }
                }
                TextButton(onClick = { vm.clearOvertime() }) { Text("Вернуть авторасчёт") }
            }
        }

        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Доп. строки за месяц", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Кафетерий, удержания по ИЛ фиксированной суммой, задолженность — всё вручную.", fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                data.lines.forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${kindName(line.kind)}: ${line.title} — ${Format.money(line.amount, cur)}",
                            modifier = Modifier.weight(1f),
                            fontSize = 13.sp
                        )
                        TextButton(onClick = { vm.deleteLine(line) }) { Text("✕") }
                    }
                }
                AddLineButton { kind, title, amount -> vm.addLine(kind, title, amount) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Сверка с расчётным листом", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Впишите цифры из листа — приложение покажет расхождение.", fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.shiftsapp.ui.common.NumberField("Лист: начислено", data.fact?.actualGross ?: 0.0) { vm.setFact(it, null) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.shiftsapp.ui.common.NumberField("Лист: к выплате", data.fact?.actualNet ?: 0.0) { vm.setFact(null, it) }
                }
                val diffGross = data.summary.gross - (data.fact?.actualGross ?: 0.0)
                val diffNet = data.summary.net - (data.fact?.actualNet ?: 0.0)
                if ((data.fact?.actualGross ?: 0.0) > 0) {
                    Text("Расхождение по начислено: ${Format.money(diffGross, cur)}", fontSize = 13.sp, color = if (kotlin.math.abs(diffGross) < 1.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
                if ((data.fact?.actualNet ?: 0.0) > 0) {
                    Text("Расхождение по к выплате: ${Format.money(diffNet, cur)}", fontSize = 13.sp, color = if (kotlin.math.abs(diffNet) < 1.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MonthNav(vm: StatsViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = { vm.prevMonth() }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
        }
        Text(CalendarScreenNames.month(vm.month.collectAsState().value), modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Medium)
        IconButton(onClick = { vm.nextMonth() }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

object CalendarScreenNames {
    fun month(m: YearMonth): String {
        val names = listOf("Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь")
        return names[m.monthValue - 1] + " " + m.year
    }
}

private fun kindName(k: String): String = when (k) {
    LineKind.INCOME_EXEMPT -> "Не облагается"
    LineKind.INCOME_TAXED -> "Начисление"
    LineKind.WITHHOLD_FIXED -> "Удержание"
    LineKind.WITHHOLD_DEBT -> "Долг по ИЛ"
    else -> k
}

@Composable
private fun AddLineButton(onAdd: (String, String, Double) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { show = true }, modifier = Modifier.fillMaxWidth()) { Text("Добавить строку") }
    if (show) {
        var kind by remember { mutableStateOf(LineKind.INCOME_EXEMPT) }
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Доп. строка") },
            text = {
                Column {
                    SelectField(
                        label = "Тип",
                        options = listOf("Не облагается НДФЛ", "Прочее начисление", "Удержание фикс.", "Долг по ИЛ"),
                        selectedIndex = when (kind) {
                            LineKind.INCOME_EXEMPT -> 0; LineKind.INCOME_TAXED -> 1; LineKind.WITHHOLD_FIXED -> 2; else -> 3
                        }
                    ) { i ->
                        kind = when (i) {
                            0 -> LineKind.INCOME_EXEMPT; 1 -> LineKind.INCOME_TAXED; 2 -> LineKind.WITHHOLD_FIXED; else -> LineKind.WITHHOLD_DEBT
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Сумма") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank() && amount.replace(',', '.').toDoubleOrNull() != null, onClick = {
                    onAdd(kind, title.trim(), amount.replace(',', '.').toDouble())
                    show = false
                }) { Text("Добавить") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun RowOf(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}
