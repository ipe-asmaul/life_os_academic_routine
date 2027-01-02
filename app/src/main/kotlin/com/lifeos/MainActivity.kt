@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lifeos

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lifeos.domain.Entry
import com.lifeos.domain.Routine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val colors = darkColorScheme(
    primary = Color(0xFF3B82F6), onPrimary = Color.White, background = Color(0xFF0B1020),
    surface = Color(0xFF0B1020), surfaceVariant = Color(0xFF111A2E), onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val week = (0L..6L).map { DayOfWeek.SATURDAY.plus(it) }
private fun DayOfWeek.short() = name.take(3).lowercase().replaceFirstChar { it.uppercase() }
private fun parse(text: String): LocalTime? = runCatching { LocalTime.parse(text.trim().padStart(5, '0')) }.getOrNull()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannel(this)
        SyncWorker.enqueue(this)
        setContent { MaterialTheme(colorScheme = colors) { Surface(Modifier.fillMaxSize()) { RoutineScreen() } } }
    }
}

@Composable
private fun RoutineScreen() {
    val context = LocalContext.current.applicationContext
    val store = remember { Store(context) }
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(store.entries()) }
    var day by remember { mutableStateOf(LocalDate.now(Sync.zone).dayOfWeek) }
    var auto by remember { mutableStateOf(store.autoWallpaper) }
    var editing by remember { mutableStateOf<Entry?>(null) }

    fun refresh() = scope.launch {
        val error = withContext(Dispatchers.IO) { Sync.run(context) }
        if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
    }

    fun save(updated: List<Entry>) {
        entries = updated
        store.save(updated)
        refresh()
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else refresh()
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("LifeOS", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            Text("Auto wallpaper  ")
            Switch(auto, { auto = it; store.autoWallpaper = it; store.applied = null; refresh() })
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            week.forEach { d -> FilterChip(d == day, { day = d }, label = { Text(d.short()) }) }
        }
        Button(
            { editing = Entry(0, "", "", LocalTime.of(14, 0), LocalTime.of(15, 0), setOf(day), true, 10) }
        ) { Text("Add") }
        LazyColumn(Modifier.fillMaxSize()) {
            items(entries.filter { day in it.days }.sortedBy { it.start }, key = { it.id }) { e ->
                Column(Modifier.fillMaxWidth().clickable { editing = e }.padding(vertical = 10.dp)) {
                    Text(e.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${e.start} – ${e.end}" + (if (e.detail.isBlank()) "" else " · ${e.detail}") +
                            if (e.notify) "" else " · muted",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
            }
        }
    }

    editing?.let { entry ->
        EditDialog(
            entry, entries,
            onDismiss = { editing = null },
            onDelete = { save(entries.filter { it.id != entry.id }); editing = null },
            onSave = { changed ->
                val id = if (changed.id == 0L) (entries.maxOfOrNull { it.id } ?: 0L) + 1 else changed.id
                save(entries.filter { it.id != changed.id } + changed.copy(id = id))
                editing = null
            }
        )
    }
}

@Composable
private fun EditDialog(
    initial: Entry, all: List<Entry>, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Entry) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var detail by remember { mutableStateOf(initial.detail) }
    var from by remember { mutableStateOf(initial.start.toString()) }
    var to by remember { mutableStateOf(initial.end.toString()) }
    var days by remember { mutableStateOf(initial.days) }
    var notify by remember { mutableStateOf(initial.notify) }
    var before by remember { mutableStateOf(initial.remindBefore.toString()) }
    var confirm by remember { mutableStateOf(false) }

    val start = parse(from)
    val end = parse(to)
    val minutes = before.toIntOrNull()?.takeIf { it in 0..180 }
    val result = if (title.isNotBlank() && days.isNotEmpty() && start != null && end != null && start < end && minutes != null)
        initial.copy(title = title.trim(), detail = detail.trim(), start = start, end = end, days = days, notify = notify, remindBefore = minutes)
    else null
    val clash = result?.let { Routine.overlapping(all, it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Add activity" else "Edit activity") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(detail, { detail = it }, label = { Text("Detail (optional)") }, singleLine = true)
                OutlinedTextField(from, { from = it }, label = { Text("Start (24-hour, 14:30)") }, singleLine = true, isError = start == null)
                OutlinedTextField(to, { to = it }, label = { Text("End (24-hour)") }, singleLine = true,
                    isError = end == null || (start != null && end <= start))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { d -> FilterChip(d in days, { days = if (d in days) days - d else days + d }, label = { Text(d.short()) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(notify, { notify = it })
                    Text("  Notifications")
                }
                OutlinedTextField(before, { before = it }, label = { Text("Also remind minutes before (0 = off)") },
                    singleLine = true, isError = minutes == null)
                if (clash != null) Text("Overlaps ${clash.title} (${clash.start} – ${clash.end})", color = MaterialTheme.colorScheme.error)
                if (initial.id != 0L) TextButton({ if (confirm) onDelete(); confirm = true }) {
                    Text(if (confirm) "Tap again to delete" else "Delete")
                }
            }
        },
        confirmButton = { TextButton({ result?.let(onSave) }, enabled = result != null) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}
