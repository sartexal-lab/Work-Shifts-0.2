package com.shiftsapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shiftsapp.data.Graph
import com.shiftsapp.data.ThemeSettingsEntity
import com.shiftsapp.ui.screens.CalendarScreen
import com.shiftsapp.ui.screens.SchedulesScreen
import com.shiftsapp.ui.screens.SettingsScreen
import com.shiftsapp.ui.screens.StatsScreen
import com.shiftsapp.ui.theme.ShiftsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Graph.init(this)
        setContent {
            val theme = Graph.db.theme().get()
                .collectAsState(initial = ThemeSettingsEntity(themeMode = "SYSTEM")).value
            ShiftsTheme(theme?.themeMode ?: "SYSTEM") { MainRoot() }
        }
    }
}

private enum class Tab(val label: String) {
    CALENDAR("Календарь"),
    STATS("Статистика"),
    SCHEDULES("Графики"),
    SETTINGS("Настройки")
}

@Composable
fun MainRoot() {
    var tab by remember { mutableStateOf(Tab.CALENDAR) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.CALENDAR,
                    onClick = { tab = Tab.CALENDAR },
                    icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                    label = { Text(Tab.CALENDAR.label) }
                )
                NavigationBarItem(
                    selected = tab == Tab.STATS,
                    onClick = { tab = Tab.STATS },
                    icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                    label = { Text(Tab.STATS.label) }
                )
                NavigationBarItem(
                    selected = tab == Tab.SCHEDULES,
                    onClick = { tab = Tab.SCHEDULES },
                    icon = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                    label = { Text(Tab.SCHEDULES.label) }
                )
                NavigationBarItem(
                    selected = tab == Tab.SETTINGS,
                    onClick = { tab = Tab.SETTINGS },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text(Tab.SETTINGS.label) }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.CALENDAR -> CalendarScreen()
                Tab.STATS -> StatsScreen()
                Tab.SCHEDULES -> SchedulesScreen()
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
}
