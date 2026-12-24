package com.shiftsapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shiftsapp.data.Graph
import com.shiftsapp.data.ScheduleEntity
import com.shiftsapp.data.ShiftTypeEntity
import com.shiftsapp.domain.Format
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SchedulesViewModel(app: android.app.Application) : AndroidViewModel(app) {
    private val db = Graph.db

    val types: StateFlow<List<ShiftTypeEntity>> = db.shiftTypes().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val schedules: StateFlow<List<ScheduleEntity>> = db.schedules().all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveType(id: Long?, name: String, color: Long, startMinutes: Int, endMinutes: Int, isNight: Boolean, noAccept: Boolean) =
        viewModelScope.launch {
            val e = ShiftTypeEntity(id = id ?: 0, name = name, color = color, startMinutes = startMinutes, endMinutes = endMinutes, isNight = isNight, noAccept = noAccept)
            if (id == null) db.shiftTypes().insert(e) else db.shiftTypes().update(e)
        }

    fun deleteType(id: Long) = viewModelScope.launch {
        db.shiftTypes().deleteById(id)
    }

    fun saveSchedule(id: Long?, name: String, color: Long, startDay: Long, cycle: List<Long>) = viewModelScope.launch {
        val e = ScheduleEntity(id = id ?: 0, name = name, color = color, cycleStartEpochDay = startDay, cycle = cycle.joinToString(","))
        if (id == null) {
            val newId = db.schedules().insert(e)
            com.shiftsapp.domain.TemplateFill.fillRange(db, listOf(e.copy(id = newId)), startDay, startDay + 400)
        } else {
            db.schedules().update(e)
            com.shiftsapp.domain.TemplateFill.fillRange(db, listOf(e), startDay, startDay + 400)
        }
    }

    fun deleteSchedule(id: Long) = viewModelScope.launch {
        db.schedules().deleteShiftsOf(id)
        db.schedules().delete(id)
    }
}

private val palette = listOf(
    0xFF1976D2, 0xFF512DA8, 0xFF00897B, 0xFFE65100,
    0xFFC2185B, 0xFF455A64, 0xFF2E7D32, 0xFF6D4C41
)

@Composable
fun SchedulesScreen(vm: SchedulesViewModel = viewModel()) {
    val types by vm.types.collectAsState()
    val schedules by vm.schedules.collectAsState()

    var typeEditor by remember { mutableStateOf<ShiftTypeEntity?>(null) }
    var showTypeEditor by remember { mutableStateOf(false) }
    var schedEditor by remember { mutableStateOf<ScheduleEntity?>(null) }
    var showSchedEditor by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
        Text("Графики", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        if (schedules.isEmpty()) Text("Пока нет графиков. Создайте график-шаблон с циклом смен.", fontSize = 13.sp)
        schedules.forEach { s ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(Color(s.color), CircleShape))
                        Spacer(Modifier.size(6.dp))
                        Text(s.name, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(4.dp))
                    val names = s.cycleDays().map { id ->
                        types.firstOrNull { it.id == id }?.name ?: "?"
                    }
                    Text("Старт: ${java.time.LocalDate.ofEpochDay(s.cycleStartEpochDay)} • Цикл (${names.size} дн.): ${names.joinToString(", ")}", fontSize = 12.sp)
                    Row {
                        TextButton(onClick = { schedEditor = s; showSchedEditor = true }) { Text("Изменить") }
                        TextButton(onClick = { vm.deleteSchedule(s.id) }) { Text("Удалить") }
                    }
                }
            }
        }
        Button(onClick = { schedEditor = null; showSchedEditor = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Создать график")
        }

        Spacer(Modifier.height(16.dp))
        Text("Типы смен", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        types.forEach { t ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(Color(t.color), CircleShape))
                    Spacer(Modifier.size(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.name, fontWeight = FontWeight.Medium)
                        Text(
                            Format.time(t.startMinutes) + "–" + Format.time(t.endMinutes) +
                                (if (t.endMinutes > 1440) " (+1)" else "") +
                                (if (t.isNight) " • ночные" else "") +
                                (if (t.noAccept) " • без приёмки" else ""),
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = { typeEditor = t; showTypeEditor = true }) { Text("Изменить") }
                }
            }
        }
        OutlinedButton(
            onClick = { typeEditor = null; showTypeEditor = true },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Создать тип смены") }

        Spacer(Modifier.height(20.dp))
    }

    if (showTypeEditor) {
        TypeEditorDialog(
            initial = typeEditor,
            onDismiss = { showTypeEditor = false },
            onSave = { id, name, color, start, end, isNight, noAccept ->
                vm.saveType(id, name, color, start, end, isNight, noAccept)
                showTypeEditor = false
            }
        )
    }
    if (showSchedEditor) {
        ScheduleEditorDialog(
            initial = schedEditor,
            types = types,
            onDismiss = { showSchedEditor = false },
            onSave = { id, name, color, startDay, cycle ->
                vm.saveSchedule(id, name, color, startDay, cycle)
                showSchedEditor = false
            }
        )
    }
}

@Composable
private fun TypeEditorDialog(
    initial: ShiftTypeEntity?,
    onDismiss: () -> Unit,
    onSave: (Long?, String, Long, Int, Int, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var color by remember { mutableStateOf(initial?.color ?: palette[0]) }
    var startText by remember { mutableStateOf(Format.time(initial?.startMinutes ?: 480)) }
    var endText by remember { mutableStateOf(Format.time(initial?.endMinutes ?: 1200)) }
    var isNight by remember { mutableStateOf(initial?.isNight ?: false) }
    var noAccept by remember { mutableStateOf(initial?.noAccept ?: false) }

    fun parseTime(text: String): Int? {
        val m = Regex("(\\d{1,2}):(\\d{2})").find(text.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val mm = m.groupValues[2].toInt()
        if (mm > 59) return null
        return h * 60 + mm
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый тип смены" else "Тип смены") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Цвет:", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    palette.forEach { c ->
                        Box(
                            Modifier
                                .size(24.dp)
                                .background(Color(c), CircleShape)
                                .padding(2.dp)
                                .then(if (color == c) Modifier.background(Color.White, CircleShape) else Modifier)
                                .padding(2.dp)
                                .then(if (color == c) Modifier.background(Color(c), CircleShape) else Modifier)
                                .size(20.dp)
                                .clickable { color = c }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = startText, onValueChange = { startText = it }, label = { Text("Начало (ЧЧ:ММ)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = endText, onValueChange = { endText = it }, label = { Text("Конец (до 47:59)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Text("Ночь 20:00–08:00 = конец 08:00 следующего дня. Пишите часы свыше 24 как 24:00, 32:00.", fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isNight, onCheckedChange = { isNight = it })
                    Text("Вся смена считается ночной")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = noAccept, onCheckedChange = { noAccept = it })
                    Text("Без доплаты за приём смены")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && parseTime(startText) != null && parseTime(endText) != null, onClick = {
                onSave(initial?.id, name.trim(), color, parseTime(startText)!!, parseTime(endText)!!, isNight, noAccept)
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ScheduleEditorDialog(
    initial: ScheduleEntity?,
    types: List<ShiftTypeEntity>,
    onDismiss: () -> Unit,
    onSave: (Long?, String, Long, Long, List<Long>) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var color by remember { mutableStateOf(initial?.color ?: palette[1]) }
    var dateText by remember {
        mutableStateOf(initial?.let { java.time.LocalDate.ofEpochDay(it.cycleStartEpochDay).toString() }
            ?: java.time.LocalDate.now().toString())
    }
    var cycle by remember {
        mutableStateOf(initial?.cycleDays() ?: listOf(0L, 0L, 0L, 0L))
    }

    val date = runCatching { java.time.LocalDate.parse(dateText.trim()) }.getOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый график" else "График") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Начало цикла (ГГГГ-ММ-ДД)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                Text("Цвет цикла:", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    palette.forEach { c ->
                        Box(
                            Modifier
                                .size(22.dp)
                                .background(Color(c), CircleShape)
                                .clickable { color = c }
                                .padding(2.dp)
                                .then(if (color == c) Modifier.background(Color.White, CircleShape) else Modifier)
                                .size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Длина цикла:", fontSize = 13.sp)
                    OutlinedTextField(
                        value = cycle.size.toString(),
                        onValueChange = { t ->
                            val n = t.toIntOrNull()
                            if (n != null && n in 1..14) {
                                cycle = List(n) { cycle.getOrElse(it) { 0L } }
                            }
                        },
                        modifier = Modifier.width(70.dp),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(6.dp))
                val options = mutableListOf("Выходной").apply { types.forEach { add(it.name) } }
                cycle.forEachIndexed { i, v ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("День ${i + 1}:", fontSize = 12.sp, modifier = Modifier.width(52.dp))
                        com.shiftsapp.ui.common.SelectField(
                            label = "Выбрать",
                            options = options,
                            selectedIndex = if (v == 0L) 0 else types.indexOfFirst { it.id == v } + 1
                        ) { sel ->
                            cycle = cycle.toMutableList().also {
                                it[i] = if (sel == 0) 0L else types[sel - 1].id
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && date != null, onClick = {
                onSave(initial?.id, name.trim(), color, date!!.toEpochDay(), cycle)
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
