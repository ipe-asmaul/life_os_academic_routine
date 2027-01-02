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
import com.lifeos.domain.Kind
import com.lifeos.domain.Prayer
import com.lifeos.domain.Routine
import com.lifeos.domain.pretty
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
    var tab by remember { mutableIntStateOf(0) }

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
        TabRow(tab) {
            listOf("Routine", "Classes", "Prayer times").forEachIndexed { i, name ->
                Tab(tab == i, { tab = i }, text = { Text(name, maxLines = 1) })
            }
        }
        when (tab) {
            0 -> {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { d -> FilterChip(d == day, { day = d }, label = { Text(d.short()) }) }
                }
                Button({
                    editing = Entry(0, "", "", LocalTime.of(14, 0), LocalTime.of(15, 0), setOf(day), true, 10)
                }) { Text("Add activity") }
                LazyColumn(Modifier.fillMaxSize()) {
                    val date = generateSequence(LocalDate.now(Sync.zone)) { it.plusDays(1) }.first { it.dayOfWeek == day }
                    items(Routine.forDate(entries, date), key = { it.id }) { shown ->
                        val stored = entries.first { it.id == shown.id }
                        EntryRow(shown, if (shown.start != stored.start) " · moved from ${stored.start.pretty()}" else "") {
                            editing = stored
                        }
                    }
                }
            }
            1 -> {
                Button({
                    editing = Entry(0, "", "", LocalTime.of(9, 0), LocalTime.of(9, 50), setOf(day), true, 10, Kind.CLASS)
                }) { Text("Add class") }
                LazyColumn(Modifier.fillMaxSize()) {
                    week.forEach { d ->
                        val classes = entries.filter { it.kind == Kind.CLASS && d in it.days }.sortedBy { it.start }
                        item(key = "day-$d") {
                            Text(
                                d.name.lowercase().replaceFirstChar { it.uppercase() } + if (classes.isEmpty()) " · no classes" else "",
                                Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(classes, key = { "$d-${it.id}" }) { c -> EntryRow(c, "") { editing = c } }
                    }
                }
            }
            else -> PrayerTimes(store) {
                entries = store.entries()
                refresh()
                Toast.makeText(context, "Routine updated", Toast.LENGTH_SHORT).show()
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
private fun EntryRow(e: Entry, note: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(e.title, style = MaterialTheme.typography.titleMedium)
        Text(
            "${e.start.pretty()} – ${e.end.pretty()}" + (if (e.detail.isBlank()) "" else " · ${e.detail}") +
                (if (e.notify) "" else " · muted") + note,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider()
}

/** Shows a time as 12-hour text and opens an AM/PM picker when tapped. */
@Composable
private fun TimeField(label: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f))
        Text(time.pretty())
    }
    if (open) {
        val state = rememberTimePickerState(time.hour, time.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = { TimeInput(state) },
            confirmButton = { TextButton({ onChange(LocalTime.of(state.hour, state.minute)); open = false }) { Text("OK") } },
            dismissButton = { TextButton({ open = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PrayerTimes(store: Store, onSaved: () -> Unit) {
    var times by remember { mutableStateOf(store.prayerTimes()) }
    val ordered = Routine.inOrder(times)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        Text(
            "Tap a time to change it. Prayers and the activities linked to them move to match. Classes do not move.",
            Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Prayer.values().forEach { p ->
            TimeField(p.label, times.getValue(p)) { times = times + (p to it) }
        }
        if (!ordered) {
            Text("Each time must be later than the one above it.", color = MaterialTheme.colorScheme.error)
        }
        Button({ store.savePrayerTimes(times); onSaved() }, enabled = ordered) { Text("Save prayer times") }
    }
}

@Composable
private fun EditDialog(
    initial: Entry, all: List<Entry>, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Entry) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var detail by remember { mutableStateOf(initial.detail) }
    var start by remember { mutableStateOf(initial.start) }
    var end by remember { mutableStateOf(initial.end) }
    var days by remember { mutableStateOf(initial.days) }
    var notify by remember { mutableStateOf(initial.notify) }
    var before by remember { mutableStateOf(initial.remindBefore.toString()) }
    var confirm by remember { mutableStateOf(false) }
    var follows by remember { mutableStateOf(initial.follows) }

    val minutes = before.toIntOrNull()?.takeIf { it in 0..180 }
    val result = if (title.isNotBlank() && days.isNotEmpty() && start < end && minutes != null)
        initial.copy(title = title.trim(), detail = detail.trim(), start = start, end = end, days = days, notify = notify, remindBefore = minutes, follows = follows)
    else null
    val clash = result?.let { Routine.overlapping(all, it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val what = if (initial.kind == Kind.CLASS) "class" else "activity"
            Text(if (initial.id == 0L) "Add $what" else "Edit $what")
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(detail, { detail = it }, label = { Text("Detail (optional)") }, singleLine = true)
                TimeField("Start", start) { start = it }
                TimeField("End", end) { end = it }
                if (end <= start) Text("End must be after start.", color = MaterialTheme.colorScheme.error)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { d -> FilterChip(d in days, { days = if (d in days) days - d else days + d }, label = { Text(d.short()) }) }
                }
                if (initial.kind != Kind.CLASS) {
                    Text("Moves with prayer time")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(follows == null, { follows = null }, label = { Text("None") })
                        Prayer.values().forEach { p -> FilterChip(follows == p, { follows = p }, label = { Text(p.label) }) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(notify, { notify = it })
                    Text("  Notifications")
                }
                OutlinedTextField(before, { before = it }, label = { Text("Also remind minutes before (0 = off)") },
                    singleLine = true, isError = minutes == null)
                if (clash != null) Text(
                    "Overlaps ${clash.title} (${clash.start.pretty()} – ${clash.end.pretty()}). The day view adjusts around classes and prayers.",
                    color = MaterialTheme.colorScheme.error
                )
                if (initial.id != 0L) TextButton({ if (confirm) onDelete(); confirm = true }) {
                    Text(if (confirm) "Tap again to delete" else "Delete")
                }
            }
        },
        confirmButton = { TextButton({ result?.let(onSave) }, enabled = result != null) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}
