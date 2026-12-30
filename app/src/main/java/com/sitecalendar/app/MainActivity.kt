package com.sitecalendar.app

import android.app.Activity
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SiteCalendarApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteCalendarApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sitecalendar_v2", Activity.MODE_PRIVATE) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var tab by remember { mutableStateOf("Calendar") }
    var taskTitle by remember { mutableStateOf("") }
    var taskNote by remember { mutableStateOf("") }
    var workerName by remember { mutableStateOf("") }
    var workerHours by remember { mutableStateOf("8") }
    var workerPresent by remember { mutableStateOf(true) }
    var materialName by remember { mutableStateOf("") }
    var materialQty by remember { mutableStateOf("") }
    var machineName by remember { mutableStateOf("") }
    var machineHours by remember { mutableStateOf("") }
    var diaryText by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val observedRefresh = refresh

    fun readList(key: String): MutableList<JSONObject> {
        val arr = try { JSONArray(prefs.getString(key, "[]")) } catch (_: Exception) { JSONArray() }
        return MutableList(arr.length()) { i -> arr.optJSONObject(i) ?: JSONObject() }
    }
    fun saveList(key: String, list: List<JSONObject>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
        refresh++
    }
    fun add(key: String, obj: JSONObject) {
        val list = readList(key)
        list.add(obj)
        saveList(key, list)
    }
    fun forDate(key: String): List<JSONObject> = readList(key).filter { it.optString("date") == selectedDate.toString() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            photoUri = uri.toString()
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) {
            try {
                val pdf = PdfDocument()
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                val heading = Paint().apply { textSize = 17f }
                val body = Paint().apply { textSize = 11f }
                var y = 48f
                page.canvas.drawText("SiteCalendar - Daily Site Report", 40f, y, heading)
                y += 25f
                page.canvas.drawText("Date: $selectedDate", 40f, y, body)
                y += 28f
                listOf("Tasks" to forDate("tasks"), "Workers" to forDate("workers"),
                    "Materials" to forDate("materials"), "Equipment" to forDate("machines"),
                    "Diary" to forDate("diary")).forEach { (label, entries) ->
                    page.canvas.drawText(label, 40f, y, heading); y += 20f
                    if (entries.isEmpty()) { page.canvas.drawText("No entries", 48f, y, body); y += 17f }
                    entries.forEach { e ->
                        val line = when (label) {
                            "Workers" -> "${e.optString("name")} | ${e.optString("hours")} hours | ${if (e.optBoolean("present")) "Present" else "Absent"}"
                            "Materials" -> "${e.optString("name")} | ${e.optString("qty")}"
                            "Equipment" -> "${e.optString("name")} | ${e.optString("hours")}"
                            else -> "${e.optString("title")}: ${e.optString("note")}"
                        }
                        if (y < 810f) { page.canvas.drawText(line.take(88), 48f, y, body); y += 17f }
                    }
                    y += 8f
                }
                pdf.finishPage(page)
                context.contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) }
                pdf.close()
            } catch (_: Exception) { }
        }
    }

    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Text("SiteCalendar 2.0") }) },
            bottomBar = {
                NavigationBar {
                    listOf("Calendar", "Workers", "Materials", "Equipment", "Diary", "PDF").forEach { label ->
                        NavigationBarItem(selected = tab == label, onClick = { tab = label },
                            icon = {}, label = { Text(label) })
                    }
                }
            }
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(selectedDate.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")),
                        style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        OutlinedButton(onClick = { selectedDate = selectedDate.minusDays(1) }) { Text("Previous") }
                        OutlinedButton(onClick = { selectedDate = LocalDate.now() }) { Text("Today") }
                        OutlinedButton(onClick = { selectedDate = selectedDate.plusDays(1) }) { Text("Next") }
                    }
                    Text("Month: ${YearMonth.from(selectedDate)}")
                }
                when (tab) {
                    "Calendar" -> {
                        item { Text("Planned activities", style = MaterialTheme.typography.titleMedium) }
                        item { OutlinedTextField(taskTitle, { taskTitle = it }, label = { Text("Work activity") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(taskNote, { taskNote = it }, label = { Text("Details / location") }, modifier = Modifier.fillMaxWidth()) }
                        item { Button(onClick = { if (taskTitle.isNotBlank()) { add("tasks", JSONObject().put("date", selectedDate.toString()).put("title", taskTitle).put("note", taskNote)); taskTitle = ""; taskNote = "" } }, modifier = Modifier.fillMaxWidth()) { Text("Add activity") } }
                        items(forDate("tasks")) { e -> SiteEntry(e.optString("title"), e.optString("note")) }
                    }
                    "Workers" -> {
                        item { Text("Worker attendance and hours", style = MaterialTheme.typography.titleMedium) }
                        item { OutlinedTextField(workerName, { workerName = it }, label = { Text("Worker name") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(workerHours, { workerHours = it }, label = { Text("Hours worked") }, modifier = Modifier.fillMaxWidth()) }
                        item { Row { Checkbox(workerPresent, { workerPresent = it }); Text("Present"); Spacer(Modifier.width(12.dp)); Button(onClick = { if (workerName.isNotBlank()) { add("workers", JSONObject().put("date", selectedDate.toString()).put("name", workerName).put("hours", workerHours).put("present", workerPresent)); workerName = "" } }) { Text("Save") } } }
                        items(forDate("workers")) { e -> SiteEntry(e.optString("name"), "${if (e.optBoolean("present")) "Present" else "Absent"} • ${e.optString("hours")} hours") }
                    }
                    "Materials" -> {
                        item { Text("Materials register", style = MaterialTheme.typography.titleMedium) }
                        item { OutlinedTextField(materialName, { materialName = it }, label = { Text("Material") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(materialQty, { materialQty = it }, label = { Text("Quantity / unit") }, modifier = Modifier.fillMaxWidth()) }
                        item { Button(onClick = { if (materialName.isNotBlank()) { add("materials", JSONObject().put("date", selectedDate.toString()).put("name", materialName).put("qty", materialQty)); materialName = ""; materialQty = "" } }, modifier = Modifier.fillMaxWidth()) { Text("Add material") } }
                        items(forDate("materials")) { e -> SiteEntry(e.optString("name"), e.optString("qty")) }
                    }
                    "Equipment" -> {
                        item { Text("Machinery and equipment register", style = MaterialTheme.typography.titleMedium) }
                        item { OutlinedTextField(machineName, { machineName = it }, label = { Text("Machine / equipment") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(machineHours, { machineHours = it }, label = { Text("Hours used / status") }, modifier = Modifier.fillMaxWidth()) }
                        item { Button(onClick = { if (machineName.isNotBlank()) { add("machines", JSONObject().put("date", selectedDate.toString()).put("name", machineName).put("hours", machineHours)); machineName = ""; machineHours = "" } }, modifier = Modifier.fillMaxWidth()) { Text("Add equipment") } }
                        items(forDate("machines")) { e -> SiteEntry(e.optString("name"), e.optString("hours")) }
                    }
                    "Diary" -> {
                        item { Text("Daily site diary", style = MaterialTheme.typography.titleMedium) }
                        item { OutlinedTextField(diaryText, { diaryText = it }, label = { Text("Weather, progress, incidents, notes…") }, modifier = Modifier.fillMaxWidth(), minLines = 4) }
                        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { photoPicker.launch(arrayOf("image/*")) }) { Text("Choose photo") }; if (photoUri.isNotBlank()) Text("Photo selected") } }
                        item { Button(onClick = { if (diaryText.isNotBlank() || photoUri.isNotBlank()) { add("diary", JSONObject().put("date", selectedDate.toString()).put("title", "Site diary").put("note", diaryText).put("photo", photoUri)); diaryText = ""; photoUri = "" } }, modifier = Modifier.fillMaxWidth()) { Text("Save diary entry") } }
                        items(forDate("diary")) { e -> SiteEntry("Site diary", e.optString("note") + if (e.optString("photo").isNotBlank()) "\nPhoto selected: saved reference" else "") }
                    }
                    "PDF" -> {
                        item { Text("PDF daily report", style = MaterialTheme.typography.titleMedium) }
                        item { Text("Export tasks, worker attendance, materials, equipment and diary entries for the selected date.") }
                        item { Button(onClick = { pdfLauncher.launch("SiteCalendar-$selectedDate.pdf") }, modifier = Modifier.fillMaxWidth()) { Text("Create PDF report") } }
                    }
                }
                item { if (observedRefresh < 0) Text("") }
            }
        }
    }
}

@Composable
fun SiteEntry(title: String, detail: String) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotBlank()) Text(detail)
        }
    }
}
