package com.shiftsapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.shiftsapp.domain.Format
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayEditor(vm: CalendarViewModel, day: Long, ui: CalendarUi) {
    val date = LocalDate.ofEpochDay(day)
    val label = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", Locale("ru")))
        .replaceFirstChar { it.uppercaseChar() }

    ModalBottomSheet(onDismissRequest = { vm.closeDay() }) {
        Column(Modifier.padding(16.dp)) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (date.toEpochDay() in ui.holidays) {
                Text("Праздничный день", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))

            val shifts = ui.dayShifts[day].orEmpty()
            shifts.forEach { v ->
                ShiftRow(v, onRemove = { vm.removeShift(v) }, onSave = { br, bonus, exp ->
                    vm.updateShift(v, br, bonus, exp)
                })
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(8.dp))
            AddShiftBlock(ui = ui, onAdd = { typeId -> vm.addManualShift(day, typeId) })

            Spacer(Modifier.height(12.dp))
            var noteText by remember(day) { mutableStateOf(ui.dayNotes[day] ?: "") }
            OutlinedTextField(
                value = noteText,
                onValueChange = {
                    noteText = it
                    vm.setNote(day, it)
                },
                label = { Text("Заметка") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ShiftRow(v: ShiftView, onRemove: () -> Unit, onSave: (Int, Double, Double) -> Unit) {
    var breakText by remember(v.id) { mutableStateOf(if (v.breakMinutes == 0) "" else v.breakMinutes.toString()) }
    var bonusText by remember(v.id) { mutableStateOf(if (v.bonus == 0.0) "" else com.shiftsapp.ui.common.fmtNum(v.bonus)) }
    var expText by remember(v.id) { mutableStateOf(if (v.expense == 0.0) "" else com.shiftsapp.ui.common.fmtNum(v.expense)) }

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(Color(v.color), CircleShape))
            Spacer(Modifier.size(6.dp))
            Text(v.name, fontWeight = FontWeight.Medium)
            Spacer(Modifier.size(6.dp))
            Text(
                Format.time(v.startMinutes) + "–" + Format.time(v.endMinutes) +
                    if (v.endMinutes > 1440) " (+1)" else "",
                fontSize = 12.sp
            )
            if (v.scheduleId == null) {
                Spacer(Modifier.size(6.dp))
                Text("ручная", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = breakText,
                onValueChange = { breakText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Перерыв, мин") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = bonusText,
                onValueChange = { bonusText = it },
                label = { Text("Бонус") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = expText,
                onValueChange = { expText = it },
                label = { Text("Расход") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
        Row {
            TextButton(onClick = {
                val br = breakText.toIntOrNull() ?: 0
                val b = bonusText.replace(',', '.').toDoubleOrNull() ?: 0.0
                val e = expText.replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(br, b, e)
            }) { Text("Сохранить") }
            TextButton(onClick = onRemove) { Text("Убрать смену") }
        }
    }
}

@Composable
private fun AddShiftBlock(ui: CalendarUi, onAdd: (Long) -> Unit) {
    var selected by remember { mutableStateOf(-1) }
    val options = ui.types.map { it.name }
    Column {
        Text("Добавить смену вручную", fontWeight = FontWeight.Medium, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        if (ui.types.isEmpty()) {
            Text("Сначала создайте тип смены на вкладке «Графики»", fontSize = 12.sp)
        } else {
            com.shiftsapp.ui.common.SelectField(
                label = "Тип смены",
                options = options,
                selectedIndex = selected
            ) { selected = it }
            Spacer(Modifier.height(6.dp))
            Button(
                enabled = selected in options.indices,
                onClick = { onAdd(ui.types[selected].id) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Добавить") }
        }
    }
}
