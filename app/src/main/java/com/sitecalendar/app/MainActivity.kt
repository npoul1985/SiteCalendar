package com.sitecalendar.app

import android.app.Activity
import android.app.DatePickerDialog
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Calendar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SiteCalendarApp() }
    }
}

private val sections = listOf(
    "Calendar", "Workers", "Materials", "Equipment", "Diary", "PDF"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteCalendarApp() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("sitecalendar_v2", Activity.MODE_PRIVATE)
    }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var tab by remember { mutableStateOf("Home") }
    var refresh by remember { mutableIntStateOf(0) }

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
    var reportStart by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var reportEnd by remember { mutableStateOf(LocalDate.now()) }

    fun readList(key: String): MutableList<JSONObject> {
        val array = try { JSONArray(prefs.getString(key, "[]")) } catch (_: Exception) { JSONArray() }
        return MutableList(array.length()) { i -> array.optJSONObject(i) ?: JSONObject() }
    }
    fun saveList(key: String, list: List<JSONObject>) {
        val array = JSONArray()
        list.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
        refresh++
    }
    fun add(key: String, obj: JSONObject) {
        val list = readList(key)
        list.add(obj)
        saveList(key, list)
    }
    fun forDate(key: String): List<JSONObject> =
        readList(key).filter { it.optString("date") == selectedDate.toString() }
    fun forRange(key: String): List<JSONObject> =
        readList(key).filter {
            val d = try { LocalDate.parse(it.optString("date")) } catch (_: Exception) { null }
            d != null && !d.isBefore(reportStart) && !d.isAfter(reportEnd)
        }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }
            photoUri = uri.toString()
        }
    }

    fun chooseDate(initial: LocalDate, onChosen: (LocalDate) -> Unit) {
        DatePickerDialog(
            context,
            { _, year, month, day -> onChosen(LocalDate.of(year, month + 1, day)) },
            initial.year, initial.monthValue - 1, initial.dayOfMonth
        ).show()
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null && !reportEnd.isBefore(reportStart)) {
            try {
                val pdf = PdfDocument()
                val pageWidth = 595
                val pageHeight = 842
                val titlePaint = Paint().apply {
                    textSize = 18f
                    isFakeBoldText = true
                }
                val sectionPaint = Paint().apply {
                    textSize = 13f
                    isFakeBoldText = true
                }
                val bodyPaint = Paint().apply { textSize = 10.5f }
                var pageNumber = 0
                var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, ++pageNumber).create())
                var y = 42f
                fun newPage() {
                    pdf.finishPage(page)
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, ++pageNumber).create())
                    y = 42f
                    page.canvas.drawText("VISTA CONSTRUCTIONS", 40f, y, titlePaint)
                    y += 22f
                    page.canvas.drawText("SiteCalendar Report | $reportStart to $reportEnd", 40f, y, bodyPaint)
                    y += 25f
                }
                fun line(text: String, paint: Paint = bodyPaint) {
                    if (y > 800f) newPage()
                    page.canvas.drawText(text.take(105), 48f, y, paint)
                    y += if (paint === sectionPaint) 20f else 15f
                }
                page.canvas.drawText("VISTA CONSTRUCTIONS", 40f, y, titlePaint)
                y += 24f
                page.canvas.drawText("SITE REPORT", 40f, y, titlePaint)
                y += 22f
                line("Reporting period: $reportStart to $reportEnd")
                line("Generated: ${LocalDate.now()}")
                y += 8f

                val groups = listOf(
                    "Planned activities" to forRange("tasks"),
                    "Worker attendance" to forRange("workers"),
                    "Materials" to forRange("materials"),
                    "Equipment" to forRange("machines"),
                    "Daily site diary" to forRange("diary")
                )
                groups.forEach { (label, entries) ->
                    line(label, sectionPaint)
                    if (entries.isEmpty()) line("No entries for this period")
                    entries.forEach { e ->
                        val date = e.optString("date")
                        val detail = when (label) {
                            "Planned activities" -> "${e.optString("title")} - ${e.optString("note")}"
                            "Worker attendance" -> "${e.optString("name")} | ${if (e.optBoolean("present")) "Present" else "Absent"} | ${e.optString("hours")} hours"
                            "Materials" -> "${e.optString("name")} | ${e.optString("qty")}"
                            "Equipment" -> "${e.optString("name")} | ${e.optString("hours")}"
                            else -> e.optString("note")
                        }
                        line("$date | $detail")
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
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("SiteCalendar", fontWeight = FontWeight.Bold)
                            Text("VISTA CONSTRUCTIONS", fontSize = 11.sp)
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Text(
                        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy")),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            selectedDate = selectedDate.minusDays(1)
                            visibleMonth = YearMonth.from(selectedDate)
                        }) { Text("‹ Day") }
                        OutlinedButton(onClick = {
                            selectedDate = LocalDate.now()
                            visibleMonth = YearMonth.now()
                        }) { Text("Today") }
                        OutlinedButton(onClick = {
                            selectedDate = selectedDate.plusDays(1)
                            visibleMonth = YearMonth.from(selectedDate)
                        }) { Text("Day ›") }
                    }
                }

                if (tab == "Home") {
                    item {
                        Text("Site management", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Choose a section", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(sections.chunked(2)) { rowSections ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowSections.forEach { section ->
                                val symbol = when (section) {
                                    "Calendar" -> "📅"
                                    "Workers" -> "👷"
                                    "Materials" -> "🧱"
                                    "Equipment" -> "🚜"
                                    "Diary" -> "📸"
                                    else -> "📄"
                                }
                                ElevatedCard(
                                    modifier = Modifier.weight(1f).height(126.dp).clickable { tab = section },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(12.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(symbol, fontSize = 30.sp)
                                        Spacer(Modifier.height(8.dp))
                                        Text(section, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    }
                                }
                            }
                            if (rowSections.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Monthly calendar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Row {
                                TextButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) { Text("‹") }
                                TextButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) { Text("›") }
                            }
                        }
                        Text(visibleMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                                Text(it, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            }
                        }
                        val firstOffset = visibleMonth.atDay(1).dayOfWeek.value - 1
                        val days = visibleMonth.lengthOfMonth()
                        val cells = ((firstOffset + days + 6) / 7) * 7
                        for (week in 0 until cells / 7) {
                            Row(Modifier.fillMaxWidth()) {
                                for (col in 0..6) {
                                    val day = week * 7 + col - firstOffset + 1
                                    if (day in 1..days) {
                                        val date = visibleMonth.atDay(day)
                                        val chosen = date == selectedDate
                                        Box(
                                            Modifier.weight(1f).padding(2.dp).height(42.dp)
                                                .background(
                                                    if (chosen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedDate = date; tab = "Calendar" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                day.toString(),
                                                color = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f).height(42.dp))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Button(onClick = { tab = "Calendar" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Open selected day's activities")
                        }
                    }
                } else {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { tab = "Home" }) { Text("‹ Home") }
                            Text(tab, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    when (tab) {
                        "Calendar" -> {
                            item { Text("Planned activities", style = MaterialTheme.typography.titleMedium) }
                            item { OutlinedTextField(taskTitle, { taskTitle = it }, label = { Text("Work activity") }, modifier = Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(taskNote, { taskNote = it }, label = { Text("Details / location") }, modifier = Modifier.fillMaxWidth()) }
                            item {
                                Button(onClick = {
                                    if (taskTitle.isNotBlank()) {
                                        add("tasks", JSONObject().put("date", selectedDate.toString()).put("title", taskTitle).put("note", taskNote))
                                        taskTitle = ""; taskNote = ""
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Add activity") }
                            }
                            items(forDate("tasks")) { e -> SiteEntry(e.optString("title"), e.optString("note")) }
                        }
                        "Workers" -> {
                            item { Text("Worker archive", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                            item { OutlinedTextField(workerName, { workerName = it }, label = { Text("New worker name") }, modifier = Modifier.fillMaxWidth()) }
                            item {
                                Button(onClick = {
                                    if (workerName.isNotBlank()) {
                                        val archive = readList("worker_archive")
                                        if (archive.none { it.optString("name").equals(workerName.trim(), true) }) {
                                            archive.add(JSONObject().put("name", workerName.trim()))
                                            saveList("worker_archive", archive)
                                        }
                                        workerName = ""
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Save worker to archive") }
                            }
                            items(readList("worker_archive")) { worker ->
                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(worker.optString("name"), Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                        TextButton(onClick = {
                                            add("workers", JSONObject().put("date", selectedDate.toString()).put("name", worker.optString("name")).put("hours", workerHours).put("present", true))
                                        }) { Text("Add today") }
                                    }
                                }
                            }
                            item { Divider(); Text("Today's attendance", style = MaterialTheme.typography.titleMedium) }
                            item { OutlinedTextField(workerHours, { workerHours = it }, label = { Text("Hours worked for manual entry") }, modifier = Modifier.fillMaxWidth()) }
                            item { Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(workerPresent, { workerPresent = it }); Text("Present")
                            } }
                            item { Text("Use the archive above to add saved workers to today's attendance.") }
                            items(forDate("workers")) { e ->
                                SiteEntry(e.optString("name"), "${if (e.optBoolean("present")) "Present" else "Absent"} • ${e.optString("hours")} hours")
                            }
                        }
                        "Materials" -> {
                            item { OutlinedTextField(materialName, { materialName = it }, label = { Text("Material") }, modifier = Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(materialQty, { materialQty = it }, label = { Text("Quantity / unit") }, modifier = Modifier.fillMaxWidth()) }
                            item { Button(onClick = {
                                if (materialName.isNotBlank()) {
                                    add("materials", JSONObject().put("date", selectedDate.toString()).put("name", materialName).put("qty", materialQty))
                                    materialName = ""; materialQty = ""
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Add material") } }
                            items(forDate("materials")) { e -> SiteEntry(e.optString("name"), e.optString("qty")) }
                        }
                        "Equipment" -> {
                            item { OutlinedTextField(machineName, { machineName = it }, label = { Text("Machine / equipment") }, modifier = Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(machineHours, { machineHours = it }, label = { Text("Hours used / status") }, modifier = Modifier.fillMaxWidth()) }
                            item { Button(onClick = {
                                if (machineName.isNotBlank()) {
                                    add("machines", JSONObject().put("date", selectedDate.toString()).put("name", machineName).put("hours", machineHours))
                                    machineName = ""; machineHours = ""
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Add equipment") } }
                            items(forDate("machines")) { e -> SiteEntry(e.optString("name"), e.optString("hours")) }
                        }
                        "Diary" -> {
                            item { OutlinedTextField(diaryText, { diaryText = it }, label = { Text("Weather, progress, incidents, notes…") }, modifier = Modifier.fillMaxWidth(), minLines = 4) }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = { photoPicker.launch(arrayOf("image/*")) }) { Text("Choose photo") }
                                    if (photoUri.isNotBlank()) Text("Photo selected")
                                }
                            }
                            item { Button(onClick = {
                                if (diaryText.isNotBlank() || photoUri.isNotBlank()) {
                                    add("diary", JSONObject().put("date", selectedDate.toString()).put("title", "Site diary").put("note", diaryText).put("photo", photoUri))
                                    diaryText = ""; photoUri = ""
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Save diary entry") } }
                            items(forDate("diary")) { e -> SiteEntry("Site diary", e.optString("note") + if (e.optString("photo").isNotBlank()) "\nPhoto reference saved" else "") }
                        }
                        "PDF" -> {
                            item { Text("Choose the reporting period", style = MaterialTheme.typography.titleMedium) }
                            item { OutlinedButton(onClick = { chooseDate(reportStart) { reportStart = it } }, modifier = Modifier.fillMaxWidth()) { Text("Start date: $reportStart") } }
                            item { OutlinedButton(onClick = { chooseDate(reportEnd) { reportEnd = it } }, modifier = Modifier.fillMaxWidth()) { Text("End date: $reportEnd") } }
                            item {
                                if (reportEnd.isBefore(reportStart)) {
                                    Text("End date must be on or after start date.", color = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    enabled = !reportEnd.isBefore(reportStart),
                                    onClick = { pdfLauncher.launch("Vista-Constructions-$reportStart-to-$reportEnd.pdf") },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Generate PDF report") }
                            }
                            item { Text("The report includes activities, worker attendance, materials, equipment and diary entries for the selected dates.") }
                        }
                    }
                }
                item { if (refresh == Int.MIN_VALUE) Text("") }
            }
        }
    }
}

@Composable
fun SiteEntry(title: String, detail: String) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (detail.isNotBlank()) Text(detail)
        }
    }
}
