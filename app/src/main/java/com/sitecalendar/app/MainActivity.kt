package com.sitecalendar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class SiteTask(val date: String, val title: String, val detail: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SiteCalendarApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteCalendarApp() {
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var tasks by remember { mutableStateOf(listOf<SiteTask>()) }

    val todayTasks = tasks.filter { it.date == selectedDate.toString() }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(title = { Text("SiteCalendar") })
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Construction Site Daily Planner")
                    Text(
                        selectedDate.format(
                            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy")
                        ),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Row {
                        OutlinedButton(onClick = {
                            selectedDate = selectedDate.minusDays(1)
                        }) { Text("Previous") }

                        OutlinedButton(onClick = {
                            selectedDate = LocalDate.now()
                        }) { Text("Today") }

                        OutlinedButton(onClick = {
                            selectedDate = selectedDate.plusDays(1)
                        }) { Text("Next") }
                    }
                }

                item {
                    Text("Add site task")
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Work activity") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                tasks = tasks + SiteTask(
                                    selectedDate.toString(),
                                    title,
                                    detail
                                )
                                title = ""
                                detail = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save task") }
                }

                item {
                    Text("Tasks for this day")
                }

                items(todayTasks) { task ->
                    ElevatedCard {
                        Column(Modifier.padding(16.dp)) {
                            Text(task.title)
                            Text(task.detail)
                        }
                    }
                }
            }
        }
    }

}
