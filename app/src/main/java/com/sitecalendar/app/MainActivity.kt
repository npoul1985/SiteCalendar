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
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Blue = Color(0xFF174A78)
private val PaleBlue = Color(0xFFEAF3FA)
private val DateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.UK)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SiteCalendarV4() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteCalendarV4() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sitecalendar_v4", Activity.MODE_PRIVATE) }
    var refresh by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf("Projects") }
    var projectId by remember { mutableStateOf("") }
    var projectName by remember { mutableStateOf("") }
    var investor by remember { mutableStateOf("") }
    var projectAddress by remember { mutableStateOf("") }
    var newProjectName by remember { mutableStateOf("") }
    var newInvestor by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var recordDate by remember { mutableStateOf(LocalDate.now()) }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var extra by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Income") }
    var weather by remember { mutableStateOf("") }
    var temperature by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("07:00") }
    var endTime by remember { mutableStateOf("17:00") }

    fun projects(): List<JSONObject> {
        val a = try { JSONArray(prefs.getString("projects", "[]")) } catch (_: Exception) { JSONArray() }
        return List(a.length()) { a.optJSONObject(it) ?: JSONObject() }
    }
    fun saveProjects(list: List<JSONObject>) {
        val a = JSONArray(); list.forEach { a.put(it) }
        prefs.edit().putString("projects", a.toString()).apply(); refresh++
    }
    fun records(key: String): List<JSONObject> {
        if (projectId.isBlank()) return emptyList()
        val a = try { JSONArray(prefs.getString("p_${projectId}_$key", "[]")) } catch (_: Exception) { JSONArray() }
        return List(a.length()) { a.optJSONObject(it) ?: JSONObject() }
    }
    fun saveRecord(key: String, item: JSONObject) {
        val list = records(key).toMutableList()
        list.add(item)
        val a = JSONArray(); list.forEach { a.put(it) }
        prefs.edit().putString("p_${projectId}_$key", a.toString()).apply()
        refresh++
    }
    fun datePicker(initial: LocalDate, chosen: (LocalDate) -> Unit) {
        DatePickerDialog(context, { _, y, m, d -> chosen(LocalDate.of(y, m + 1, d)) },
            initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val root = JSONObject().put("projects", JSONArray(prefs.getString("projects", "[]")))
            projects().forEach { p ->
                val id = p.optString("id")
                listOf("diary", "tasks", "workers", "machines", "transactions").forEach { k ->
                    root.put("${id}_$k", JSONArray(prefs.getString("p_${id}_$k", "[]")))
                }
            }
            context.contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val root = JSONObject(text)
                prefs.edit().putString("projects", root.optJSONArray("projects")?.toString() ?: "[]").apply()
                val a = root.optJSONArray("projects") ?: JSONArray()
                for (i in 0 until a.length()) {
                    val id = a.optJSONObject(i)?.optString("id") ?: continue
                    listOf("diary", "tasks", "workers", "machines", "transactions").forEach { k ->
                        root.optJSONArray("${id}_$k")?.let { prefs.edit().putString("p_${id}_$k", it.toString()).apply() }
                    }
                }
                refresh++
            } catch (_: Exception) { }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) {
            val pdf = PdfDocument()
            val w = 595; val h = 842
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
            val canvas = page.canvas
            val head = Paint().apply { textSize = 20f; isFakeBoldText = true; color = android.graphics.Color.rgb(23,74,120) }
            val bold = Paint().apply { textSize = 13f; isFakeBoldText = true }
            val body = Paint().apply { textSize = 10f }
            var y = 42f
            fun line(s: String, p: Paint = body) { canvas.drawText(s.take(95), 42f, y, p); y += 17f }
            line("VISTA CONSTRUCTIONS", head); y += 5f
            line(projectName, bold)
            line("Investor: $investor")
            line("Address: $projectAddress")
            line("Construction diary | ${recordDate.format(DateFmt)}", bold); y += 8f
            line("DAILY DIARY", bold)
            line("Weather: $weather    Temperature: $temperature")
            line("Working time: $startTime - $endTime")
            records("diary").filter { it.optString("date") == recordDate.toString() }.forEach { line(it.optString("text")) }
            y += 8f; line("TASKS", bold)
            records("tasks").filter { it.optString("date") == recordDate.toString() }.forEach { line("• ${it.optString("name")} - ${it.optString("detail")}") }
            y += 8f; line("WORKERS", bold)
            records("workers").filter { it.optString("date") == recordDate.toString() }.forEach { line("${it.optString("name")} | ${it.optString("hours")} hours") }
            y += 8f; line("MACHINES", bold)
            records("machines").filter { it.optString("date") == recordDate.toString() }.forEach { line("${it.optString("name")} | ${it.optString("hours")} hours") }
            y += 8f; line("TRANSACTIONS", bold)
            records("transactions").filter { it.optString("date") == recordDate.toString() }.forEach { line("${it.optString("type")} | ${it.optString("description")} | ${it.optString("amount")}") }
            pdf.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { pdf.writeTo(it) }
            pdf.close()
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Color(0xFF4F86B5), surface = Color.White)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Column { Text("SiteCalendar V4", fontWeight = FontWeight.Bold); Text("VISTA CONSTRUCTIONS", fontSize = 11.sp) } },
                    navigationIcon = {
                        if (screen != "Projects") TextButton(onClick = { screen = if (projectId.isBlank()) "Projects" else "Project" }) { Text("‹") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PaleBlue, titleContentColor = Blue)
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (screen) {
                    "Projects" -> {
                        item { Text("CONSTRUCTION PROJECTS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Blue) }
                        item { OutlinedTextField(newProjectName, { newProjectName = it }, label = { Text("Project / site name") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(newInvestor, { newInvestor = it }, label = { Text("Client / investor") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(newAddress, { newAddress = it }, label = { Text("Project address") }, modifier = Modifier.fillMaxWidth()) }
                        item {
                            Button(
                                enabled = newProjectName.isNotBlank(),
                                onClick = {
                                    val id = System.currentTimeMillis().toString()
                                    val p = JSONObject().put("id", id).put("name", newProjectName.trim())
                                        .put("investor", newInvestor.trim()).put("address", newAddress.trim())
                                    saveProjects(projects() + p)
                                    newProjectName = ""; newInvestor = ""; newAddress = ""
                                }, modifier = Modifier.fillMaxWidth()
                            ) { Text("＋ CREATE PROJECT") }
                        }
                        items(projects(), key = { it.optString("id") }) { p ->
                            Card(Modifier.fillMaxWidth().clickable {
                                projectId = p.optString("id"); projectName = p.optString("name")
                                investor = p.optString("investor"); projectAddress = p.optString("address")
                                screen = "Project"
                            }, colors = CardDefaults.cardColors(containerColor = PaleBlue)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(p.optString("name"), fontWeight = FontWeight.Bold, color = Blue, fontSize = 18.sp)
                                    Text(p.optString("investor"))
                                    Text(p.optString("address"), style = MaterialTheme.typography.bodySmall)
                                    Text("OPEN PROJECT  ›", color = Blue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        item { OutlinedButton(onClick = { backupLauncher.launch("SiteCalendar-V4-Backup.json") }, modifier = Modifier.fillMaxWidth()) { Text("BACK UP ALL PROJECTS") } }
                        item { OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) { Text("RESTORE BACKUP") } }
                    }
                    "Project" -> {
                        item { Text(projectName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Blue) }
                        item { Text("Investor: $investor\n$projectAddress") }
                        item {
                            OutlinedButton(onClick = { datePicker(recordDate) { recordDate = it } }, modifier = Modifier.fillMaxWidth()) {
                                Text("REPORT DATE: ${recordDate.format(DateFmt)}")
                            }
                        }
                        val modules = listOf("Daily Diary", "Tasks", "Workers", "Machines", "Transactions", "PDF Report")
                        items(modules.chunked(2)) { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { label ->
                                    Card(Modifier.weight(1f).height(104.dp).clickable { screen = label }, colors = CardDefaults.cardColors(containerColor = PaleBlue)) {
                                        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                                            Text(label, color = Blue, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    "Daily Diary" -> {
                        item { Text("DAILY CONSTRUCTION DIARY", color = Blue, fontWeight = FontWeight.Bold) }
                        item { OutlinedButton(onClick = { datePicker(recordDate) { recordDate = it } }, modifier = Modifier.fillMaxWidth()) { Text("Date: ${recordDate.format(DateFmt)}") } }
                        item { OutlinedTextField(weather, { weather = it }, label = { Text("Weather") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(temperature, { temperature = it }, label = { Text("Temperature") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(startTime, { startTime = it }, label = { Text("Start time") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(endTime, { endTime = it }, label = { Text("Finish time") }, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(detail, { detail = it }, label = { Text("Daily notes / progress") }, modifier = Modifier.fillMaxWidth(), minLines = 4) }
                        item { Button(onClick = { saveRecord("diary", JSONObject().put("date", recordDate.toString()).put("weather", weather).put("temperature", temperature).put("start", startTime).put("end", endTime).put("text", detail)); detail = "" }, modifier = Modifier.fillMaxWidth()) { Text("SAVE DAILY RECORD") } }
                        items(records("diary").filter { it.optString("date") == recordDate.toString() }) { Text("• ${it.optString("text")}  (${it.optString("weather")})") }
                    }
                    "Tasks", "Workers", "Machines", "Transactions" -> {
                        val key = when (screen) { "Tasks" -> "tasks"; "Workers" -> "workers"; "Machines" -> "machines"; else -> "transactions" }
                        item { Text(screen.uppercase(), color = Blue, fontWeight = FontWeight.Bold) }
                        item { OutlinedButton(onClick = { datePicker(recordDate) { recordDate = it } }, modifier = Modifier.fillMaxWidth()) { Text("Date: ${recordDate.format(DateFmt)}") } }
                        if (screen == "Transactions") {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = category == "Income", onClick = { category = "Income" }, label = { Text("Income") })
                                    FilterChip(selected = category == "Expense", onClick = { category = "Expense" }, label = { Text("Expense") })
                                }
                            }
                        }
                        item { OutlinedTextField(title, { title = it }, label = { Text(if (screen == "Workers") "Worker name" else if (screen == "Machines") "Machine / equipment" else if (screen == "Tasks") "Task / work activity" else "Description") }, modifier = Modifier.fillMaxWidth()) }
                        if (screen != "Workers") item { OutlinedTextField(detail, { detail = it }, label = { Text("Details / notes") }, modifier = Modifier.fillMaxWidth()) }
                        if (screen == "Workers" || screen == "Machines") item { OutlinedTextField(extra, { extra = it }, label = { Text(if (screen == "Workers") "Hours worked" else "Hours used") }, modifier = Modifier.fillMaxWidth()) }
                        if (screen == "Transactions") item { OutlinedTextField(amount, { amount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth()) }
                        item {
                            Button(onClick = {
                                if (title.isNotBlank()) {
                                    val obj = JSONObject().put("date", recordDate.toString()).put("name", title.trim())
                                        .put("detail", detail).put("hours", extra).put("description", title.trim())
                                        .put("type", category).put("amount", amount)
                                    saveRecord(key, obj)
                                    title = ""; detail = ""; extra = ""; amount = ""
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("SAVE $screen".uppercase()) }
                        }
                        items(records(key).filter { it.optString("date") == recordDate.toString() }) { e ->
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = PaleBlue)) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(e.optString("name", e.optString("description")), fontWeight = FontWeight.Bold, color = Blue)
                                    Text(listOf(e.optString("detail"), e.optString("hours").let { if (it.isNotBlank()) "$it hours" else "" }, e.optString("amount"), e.optString("type")).filter { it.isNotBlank() }.joinToString(" • "))
                                }
                            }
                        }
                        if (screen == "Transactions") {
                            val all = records("transactions")
                            val income = all.filter { it.optString("type") == "Income" }.sumOf { it.optString("amount").toDoubleOrNull() ?: 0.0 }
                            val expenses = all.filter { it.optString("type") == "Expense" }.sumOf { it.optString("amount").toDoubleOrNull() ?: 0.0 }
                            item { Text("Total income: %.2f   Expenses: %.2f   Balance: %.2f".format(income, expenses, income - expenses), fontWeight = FontWeight.Bold, color = Blue) }
                        }
                    }
                    "PDF Report" -> {
                        item { Text("DAILY PDF REPORT", color = Blue, fontWeight = FontWeight.Bold) }
                        item { Text("The report uses the selected date and includes the diary, tasks, workers, machines and transactions.") }
                        item { Button(onClick = { pdfLauncher.launch("VISTA-CONSTRUCTIONS-${recordDate.format(DateFmt)}.pdf") }, modifier = Modifier.fillMaxWidth()) { Text("CREATE PDF REPORT") } }
                    }
                }
                item { if (refresh == Int.MIN_VALUE) Text("") }
            }
        }
    }
}
