package com.shiftsapp.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import com.shiftsapp.data.Graph
import com.shiftsapp.data.HolidayEntity
import com.shiftsapp.data.MonthNormEntity
import com.shiftsapp.data.PaySettingsEntity
import com.shiftsapp.data.SalaryEntity
import com.shiftsapp.data.ThemeSettingsEntity
import com.shiftsapp.ui.common.SelectField
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: android.app.Application) : AndroidViewModel(app) {
    private val db = Graph.db

    val pay: StateFlow<PaySettingsEntity?> = db.pay().get()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val salaries: StateFlow<List<SalaryEntity>> = db.salary().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val norms: StateFlow<List<MonthNormEntity>> = db.monthNorm().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val holidays: StateFlow<List<HolidayEntity>> = db.holidays()
        .range(LocalDate.of(2024, 1, 1).toEpochDay(), LocalDate.of(2040, 12, 31).toEpochDay())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val theme: StateFlow<ThemeSettingsEntity?> = db.theme().get()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun savePay(p: PaySettingsEntity) = viewModelScope.launch { db.pay().set(p) }

    fun saveSalary(key: String, value: Double) = viewModelScope.launch {
        if (value > 0) db.salary().set(SalaryEntity(key, value))
    }

    fun deleteSalary(key: String) = viewModelScope.launch { db.salary().delete(key) }

    fun saveNorm(key: String, value: Double) = viewModelScope.launch {
        if (value > 0) db.monthNorm().set(MonthNormEntity(key, value))
    }

    fun clearNorm(key: String) = viewModelScope.launch { db.monthNorm().clear(key) }

    fun addHoliday(date: LocalDate, name: String) = viewModelScope.launch {
        db.holidays().insertAll(listOf(HolidayEntity(date.toEpochDay(), name)))
    }

    fun deleteHoliday(e: HolidayEntity) = viewModelScope.launch { db.holidays().deleteDay(e.dateEpochDay) }

    fun setTheme(mode: String) = viewModelScope.launch {
        db.theme().set(ThemeSettingsEntity(themeMode = mode))
    }

    fun resetTax() = viewModelScope.launch {
        pay.value?.let {
            db.pay().set(
                it.copy(
                    taxThresholds = "2400000,5000000,20000000,50000000",
                    taxRates = "13,15,18,20,22"
                )
            )
        }
    }
}

private val currencies = listOf("RUB", "USD", "EUR", "CNY", "GBP")

@Composable
fun SettingsScreen(vm: SettingsViewModel = viewModel()) {
    val pay by vm.pay.collectAsState()
    val salaries by vm.salaries.collectAsState()
    val norms by vm.norms.collectAsState()
    val holidays by vm.holidays.collectAsState()
    val theme by vm.theme.collectAsState()

    val p = pay
    if (p == null) {
        Column(Modifier.fillMaxSize().padding(12.dp)) { Text("Загрузка…") }
        return
    }

    var edit by remember(p) { mutableStateOf(p) }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {

        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Оплата", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                com.shiftsapp.ui.common.NumberField("Оклад (базовый)", edit.salary) { edit = edit.copy(salary = it) }
                com.shiftsapp.ui.common.NumberField("Ночные, %", edit.nightSurcharge * 100) { edit = edit.copy(nightSurcharge = it / 100.0) }
                com.shiftsapp.ui.common.NumberField("Праздничные, % к часу", edit.holidayExtra * 100) { edit = edit.copy(holidayExtra = it / 100.0) }
                com.shiftsapp.ui.common.NumberField("Вредность, %", edit.hazardRate * 100) { edit = edit.copy(hazardRate = it / 100.0) }
                com.shiftsapp.ui.common.NumberField("Персональная надбавка, %", edit.personalRate * 100) { edit = edit.copy(personalRate = it / 100.0) }
                com.shiftsapp.ui.common.NumberField("Премия, %", edit.bonusRate * 100) { edit = edit.copy(bonusRate = it / 100.0) }
                com.shiftsapp.ui.common.NumberField("Приём смены, минут", edit.acceptMinutes.toDouble()) { edit = edit.copy(acceptMinutes = it.toInt()) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = edit.acceptEnabled, onCheckedChange = { edit = edit.copy(acceptEnabled = it) })
                    Text("Считать доплату за приём смены")
                }
                com.shiftsapp.ui.common.NumberField("Выслуга лет, %", edit.seniorityPercent * 100) { edit = edit.copy(seniorityPercent = it / 100.0) }
                com.shiftsapp.ui.common.NumberField("Стаж, лет", edit.seniorityYears) { edit = edit.copy(seniorityYears = it) }
                com.shiftsapp.ui.common.NumberField("Порог выслуги, лет", edit.seniorityThreshold) { edit = edit.copy(seniorityThreshold = it) }
                com.shiftsapp.ui.common.NumberField("Аванс, % от начисленного", edit.advancePercent) { edit = edit.copy(advancePercent = it) }
                com.shiftsapp.ui.common.NumberField("Алименты, % после НДФЛ", edit.alimonyPercent * 100) { edit = edit.copy(alimonyPercent = it / 100.0) }
                Spacer(Modifier.height(4.dp))
                Text("Валюта", fontSize = 12.sp)
                SelectField(
                    label = "Валюта",
                    options = currencies,
                    selectedIndex = currencies.indexOf(edit.currency)
                ) { edit = edit.copy(currency = currencies[it]) }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { vm.savePay(edit) }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить оплату") }
            }
        }

        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("НДФЛ (прогрессивная шкала)", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Пороги накопленной базы за год (руб):", fontSize = 12.sp)
                OutlinedTextField(
                    value = edit.taxThresholds,
                    onValueChange = { edit = edit.copy(taxThresholds = it) },
                    label = { Text("Пороги через запятую") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Ставки по ступеням, %:", fontSize = 12.sp)
                OutlinedTextField(
                    value = edit.taxRates,
                    onValueChange = { edit = edit.copy(taxRates = it) },
                    label = { Text("Ставки через запятую") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("До 2,4 млн — 13%, до 5 млн — 15%, до 20 млн — 18%, до 50 млн — 20%, свыше — 22%", fontSize = 11.sp)
                Row {
                    Button(onClick = { vm.savePay(edit) }) { Text("Сохранить") }
                    Spacer(Modifier.padding(2.dp))
                    TextButton(onClick = { vm.resetTax() }) { Text("Стандартные") }
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Оклад по месяцам", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Если оклад меняется по датам — задайте значения здесь. Используется последний известный до месяца.", fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                salaries.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${s.monthKey}: ${com.shiftsapp.ui.common.fmtNum(s.salary)}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        TextButton(onClick = { vm.deleteSalary(s.monthKey) }) { Text("✕") }
                    }
                }
                SalaryAdder { key, value -> vm.saveSalary(key, value) }
            }
        }

        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Норма часов по месяцам", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("По умолчанию считается автоматически (рабочие дни × 8 − 1 ч перед праздником). Здесь можно задать вручную.", fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                norms.forEach { n ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${n.monthKey}: ${com.shiftsapp.ui.common.fmtNum(n.normHours)} ч", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        TextButton(onClick = { vm.clearNorm(n.monthKey) }) { Text("Сброс") }
                    }
                }
                NormAdder { key, value -> vm.saveNorm(key, value) }
            }
        }

        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Праздники", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                holidays.sortedBy { it.dateEpochDay }.forEach { h ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${java.time.LocalDate.ofEpochDay(h.dateEpochDay)} — ${h.name}",
                            modifier = Modifier.weight(1f),
                            fontSize = 13.sp
                        )
                        TextButton(onClick = { vm.deleteHoliday(h) }) { Text("✕") }
                    }
                }
                Spacer(Modifier.height(4.dp))
                HolidayAdder { date, name -> vm.addHoliday(date, name) }
            }
        }

        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("Тема", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row {
                    listOf("SYSTEM" to "Системная", "DARK" to "Тёмная", "LIGHT" to "Светлая").forEach { (mode, label) ->
                        OutlinedButton(
                            onClick = { vm.setTheme(mode) },
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            val active = theme?.themeMode == mode
                            Text(if (active) "• $label" else label)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SalaryAdder(onAdd: (String, Double) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now().toString()) }
    var value by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = month,
            onValueChange = { month = it },
            label = { Text("Месяц (2026-01)") },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text("Оклад") },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        TextButton(
            enabled = month.isNotBlank() && value.replace(',', '.').toDoubleOrNull() != null,
            onClick = {
                onAdd(month.trim(), value.replace(',', '.').toDouble())
                value = ""
            }
        ) { Text("OK") }
    }
}

@Composable
private fun NormAdder(onAdd: (String, Double) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now().toString()) }
    var value by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = month,
            onValueChange = { month = it },
            label = { Text("Месяц (2026-01)") },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text("Часы") },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        TextButton(
            enabled = month.isNotBlank() && value.replace(',', '.').toDoubleOrNull() != null,
            onClick = {
                onAdd(month.trim(), value.replace(',', '.').toDouble())
                value = ""
            }
        ) { Text("OK") }
    }
}

@Composable
private fun HolidayAdder(onAdd: (LocalDate, String) -> Unit) {
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var name by remember { mutableStateOf("") }
    val parsed = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Дата (2027-01-01)") },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Название") },
            modifier = Modifier.weight(1f),
            singleLine = true
        )
        TextButton(
            enabled = parsed != null && name.isNotBlank(),
            onClick = {
                onAdd(parsed!!, name.trim())
                name = ""
            }
        ) { Text("OK") }
    }
}
