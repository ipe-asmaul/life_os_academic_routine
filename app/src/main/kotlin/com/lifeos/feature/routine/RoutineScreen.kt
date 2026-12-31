@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lifeos.feature.routine

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.domain.*
import com.lifeos.feature.common.*
import com.lifeos.feature.planner.PlanViewModel
import java.time.DayOfWeek
import java.time.LocalTime

private val newRoutine = Routine(
    0, "", Category.STUDY, Priority.FLEXIBLE, DayOfWeek.entries.toSet(),
    Anchor.Clock(LocalTime.of(14, 0)), Anchor.Clock(LocalTime.of(23, 0)), 60, 30
)
private val newClass = ClassSlot(0, "", "", "Class", DayOfWeek.SATURDAY, LocalTime.of(9, 0), LocalTime.of(9, 50))

private fun describe(a: Anchor) = when (a) {
    is Anchor.Clock -> a.time.toString()
    is Anchor.Relative -> "${a.prayer.name.lowercase()} ${if (a.offsetMinutes >= 0) "+" else ""}${a.offsetMinutes} min"
}

@Composable
fun RoutineScreen(viewModel: PlanViewModel = hiltViewModel()) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val plan = data ?: return
    var tab by remember { mutableIntStateOf(0) }
    var routine by remember { mutableStateOf<Routine?>(null) }
    var slot by remember { mutableStateOf<ClassSlot?>(null) }
    var removingRoutine by remember { mutableStateOf<Routine?>(null) }
    var removingSlot by remember { mutableStateOf<ClassSlot?>(null) }

    Column(Modifier.fillMaxSize()) {
        TabRow(tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Routines") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Timetable") })
        }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tab == 0) {
                item { Button({ routine = newRoutine }) { Text("Add activity") } }
                items(plan.routines, key = { "r-${it.id}" }) { r ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleMedium)
                                Text("${describe(r.windowStart)} · ${r.minutes} min")
                                Text(weekDays.filter { it in r.days }.joinToString { it.short() })
                            }
                            Switch(r.enabled, { on -> viewModel.edit { saveRoutine(r.copy(enabled = on)) } })
                        }
                        Row {
                            TextButton({ routine = r }) { Text("Edit") }
                            TextButton({ viewModel.edit { saveRoutine(r.copy(id = 0, title = "${r.title} (copy)", enabled = false)) } }) { Text("Duplicate") }
                            TextButton({ removingRoutine = r }) { Text("Delete") }
                        }
                        HorizontalDivider()
                    }
                }
            } else {
                item { Button({ slot = newClass }) { Text("Add class") } }
                weekDays.forEach { day ->
                    val classes = plan.classes.filter { it.day == day }.sortedBy { it.start }
                    if (classes.isNotEmpty()) item { Text(day.short(), style = MaterialTheme.typography.titleMedium) }
                    items(classes, key = { "c-${it.id}" }) { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${c.courseCode} · ${c.detail}")
                                Text("${c.start} – ${c.end}")
                            }
                            TextButton({ slot = c }) { Text("Edit") }
                            TextButton({ removingSlot = c }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }

    routine?.let { r -> RoutineDialog(r, { routine = null }) { viewModel.edit { saveRoutine(it) }; routine = null } }
    slot?.let { c -> ClassDialog(c, plan.classes, { slot = null }) { viewModel.edit { saveClass(it) }; slot = null } }
    removingRoutine?.let { r -> ConfirmDelete(r.title, { viewModel.edit { deleteRoutine(r.id) } }) { removingRoutine = null } }
    removingSlot?.let { c -> ConfirmDelete("${c.courseCode} on ${c.day.short()}", { viewModel.edit { deleteClass(c.id) } }) { removingSlot = null } }
}

/** Prayer-linked anchors are edited as an offset in minutes, clock anchors as a time. */
private fun anchorText(a: Anchor) = when (a) {
    is Anchor.Clock -> a.time.toString()
    is Anchor.Relative -> a.offsetMinutes.toString()
}

private fun parseAnchor(old: Anchor, text: String): Anchor? = when (old) {
    is Anchor.Clock -> parseTime(text)?.let { Anchor.Clock(it) }
    is Anchor.Relative -> text.trim().toIntOrNull()?.takeIf { it in -240..240 }?.let { old.copy(offsetMinutes = it) }
}

private fun anchorLabel(name: String, a: Anchor) = when (a) {
    is Anchor.Clock -> "$name (HH:MM)"
    is Anchor.Relative -> "$name: minutes from ${a.prayer.name.lowercase()}"
}

@Composable
private fun RoutineDialog(initial: Routine, onDismiss: () -> Unit, onSave: (Routine) -> Unit) {
    var title by remember { mutableStateOf(initial.title) }
    var days by remember { mutableStateOf(initial.days) }
    var from by remember { mutableStateOf(anchorText(initial.windowStart)) }
    var to by remember { mutableStateOf(anchorText(initial.windowEnd)) }
    var minutes by remember { mutableStateOf(initial.minutes.toString()) }
    var fixed by remember { mutableStateOf(initial.priority == Priority.FIXED) }
    var category by remember { mutableStateOf(initial.category) }
    var priority by remember { mutableStateOf(if (initial.priority == Priority.FIXED) Priority.MANDATORY else initial.priority) }
    var categoryMenu by remember { mutableStateOf(false) }
    var priorityMenu by remember { mutableStateOf(false) }

    val start = parseAnchor(initial.windowStart, from)
    val end = if (fixed) start else parseAnchor(initial.windowEnd, to)
    val length = minutes.toIntOrNull()?.takeIf { it in 5..300 }
    val valid = title.isNotBlank() && days.isNotEmpty() && start != null && end != null && length != null

    FormDialog(if (initial.id == 0L) "Add activity" else "Edit activity", valid, {
        onSave(
            initial.copy(
                title = title.trim(), days = days, windowStart = start!!, windowEnd = end!!,
                minutes = length!!, minMinutes = minOf(initial.minMinutes, length),
                priority = if (fixed) Priority.FIXED else priority, category = category
            )
        )
    }, onDismiss) {
        Field("Name (list several subjects if needed)", title, { title = it })
        DayChips(days) { days = if (it in days) days - it else days + it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(fixed, { fixed = it })
            Text("  Fixed start time")
        }
        Field(anchorLabel("Start", initial.windowStart), from, { from = it }, start == null)
        if (!fixed) Field(anchorLabel("Latest end", initial.windowEnd), to, { to = it }, end == null)
        Field("Minutes (5–300)", minutes, { minutes = it }, length == null)
        Box {
            TextButton({ categoryMenu = true }) { Text("Category: ${category.name.lowercase().replace('_', ' ')}") }
            DropdownMenu(categoryMenu, { categoryMenu = false }) {
                Category.entries.forEach {
                    DropdownMenuItem({ Text(it.name.lowercase().replace('_', ' ')) }, { category = it; categoryMenu = false })
                }
            }
        }
        if (!fixed) Box {
            TextButton({ priorityMenu = true }) { Text("Priority: ${priority.name.lowercase()}") }
            DropdownMenu(priorityMenu, { priorityMenu = false }) {
                listOf(Priority.MANDATORY, Priority.FLEXIBLE, Priority.OPTIONAL).forEach {
                    DropdownMenuItem({ Text(it.name.lowercase()) }, { priority = it; priorityMenu = false })
                }
            }
        }
    }
}

@Composable
private fun ClassDialog(initial: ClassSlot, all: List<ClassSlot>, onDismiss: () -> Unit, onSave: (ClassSlot) -> Unit) {
    var code by remember { mutableStateOf(initial.courseCode) }
    var detail by remember { mutableStateOf(initial.detail) }
    var day by remember { mutableStateOf(initial.day) }
    var from by remember { mutableStateOf(initial.start.toString()) }
    var to by remember { mutableStateOf(initial.end.toString()) }
    val start = parseTime(from)
    val end = parseTime(to)
    val clash = if (start == null || end == null) null else
        all.firstOrNull { it.id != initial.id && it.day == day && it.start < end && start < it.end }
    val valid = code.isNotBlank() && start != null && end != null && start < end && clash == null

    FormDialog(if (initial.id == 0L) "Add class" else "Edit class", valid, {
        onSave(initial.copy(courseCode = code.trim(), detail = detail.trim(), day = day, start = start!!, end = end!!))
    }, onDismiss) {
        Field("Course code", code, { code = it })
        Field("Type, instructor or room", detail, { detail = it })
        DayChips(setOf(day)) { day = it }
        Field("Start (HH:MM, 24-hour)", from, { from = it }, start == null)
        Field("End (HH:MM, 24-hour)", to, { to = it }, end == null)
        if (clash != null) Text("Overlaps ${clash.courseCode} ${clash.start}–${clash.end}", color = MaterialTheme.colorScheme.error)
    }
}
