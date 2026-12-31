@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lifeos.feature.planner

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
import java.time.LocalDate
import java.time.ZoneId

private data class FocusTarget(val date: LocalDate, val permanent: Boolean)

@Composable
fun PlannerScreen(viewModel: PlanViewModel = hiltViewModel()) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val plan = data ?: return
    val today = LocalDate.now(ZoneId.of("Asia/Dhaka"))
    var adding by remember { mutableStateOf(false) }
    var demo by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Exam?>(null) }
    var moving by remember { mutableStateOf<Exam?>(null) }
    var focus by remember { mutableStateOf<FocusTarget?>(null) }
    val upcoming = plan.exams.filter { it.date >= today }
    val prep = ExamPlanner.plan(today, upcoming)

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Planner", style = MaterialTheme.typography.headlineMedium)
            Row {
                Button({ adding = true }) { Text("Add CT") }
                TextButton({ demo = true }) { Text("Preview next-week alert") }
            }
        }
        item {
            val next = ExamPlanner.nextWeek(today, upcoming)
            Text("Next week", style = MaterialTheme.typography.titleMedium)
            if (next.isEmpty()) Text("No CT scheduled for next week. Keep progressing with your regular study plan.")
            else next.forEach { Text("${it.subject} ${it.title}: ${it.date}") }
        }
        if (upcoming.isEmpty()) item { Text("No upcoming CTs added.") }
        items(upcoming, key = { "exam-${it.id}" }) { exam ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${exam.subject} · ${exam.title}", style = MaterialTheme.typography.titleMedium)
                    Text("${exam.date} · ${ExamPlanner.daysLeft(today, exam)} days left · ${ExamPlanner.progressPercent(exam)}%")
                    val where = listOfNotNull(exam.start?.toString(), exam.durationMinutes?.let { "$it min" }, exam.location)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    if (where.isNotBlank()) Text(where)
                    if (exam.notes.isNotBlank()) Text(exam.notes)
                    exam.topics.forEach { topic ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(topic.done, { done -> viewModel.edit { setTopicDone(topic.id, done) } })
                            val planned = prep.sessions.firstOrNull { it.topicId == topic.id }?.date
                            Text(topic.name + if (!topic.done && planned != null) "  ($planned)" else "")
                        }
                    }
                    val missed = prep.unscheduled.count { it.examId == exam.id }
                    if (missed > 0) Text("$missed session(s) do not fit before the exam", color = MaterialTheme.colorScheme.error)
                    Row {
                        TextButton({ moving = exam }) { Text("Reschedule") }
                        TextButton({ deleting = exam }) { Text("Delete") }
                    }
                }
            }
        }
        item {
            HorizontalDivider()
            Text("Subject focus, next 7 days", style = MaterialTheme.typography.titleMedium)
        }
        items((0L..6L).map { today.plusDays(it) }, key = { "focus-$it" }) { date ->
            val subjects = WeeklyFocusResolver.subjectsFor(date, plan.focus, plan.overrides)
            val changed = plan.overrides.any { it.date == date }
            Column {
                Text("${date.dayOfWeek.short()} $date" + if (changed) " (this date only)" else "")
                Text(subjects.joinToString().ifBlank { "No focus" })
                Row {
                    TextButton({ focus = FocusTarget(date, false) }) { Text("This date") }
                    TextButton({ focus = FocusTarget(date, true) }) { Text("Every week") }
                    if (changed) TextButton({ viewModel.edit { deleteOverride(date) } }) { Text("Restore") }
                }
                if (date < today.plusDays(6)) {
                    TextButton({
                        val swapped = WeeklyFocusResolver.swap(date, date.plusDays(1), plan.focus, plan.overrides)
                        viewModel.edit { swapped.forEach { saveOverride(it) } }
                    }) { Text("Swap with next day") }
                }
            }
        }
    }

    if (adding) ExamDialog(today, { adding = false }) { viewModel.edit { addExam(it) }; adding = false }
    deleting?.let { e -> ConfirmDelete("${e.subject} ${e.title}", { viewModel.edit { deleteExam(e.id) } }) { deleting = null } }
    moving?.let { e ->
        var text by remember(e.id) { mutableStateOf(e.date.toString()) }
        val date = parseDate(text)?.takeIf { it >= today }
        FormDialog("Reschedule", date != null, {
            viewModel.edit { moveExam(e.id, date!!) }
            moving = null
        }, { moving = null }) { Field("Date (YYYY-MM-DD)", text, { text = it }, date == null) }
    }
    focus?.let { target ->
        var text by remember(target) {
            mutableStateOf(WeeklyFocusResolver.subjectsFor(target.date, plan.focus, plan.overrides).joinToString("\n"))
        }
        FormDialog(if (target.permanent) "Every ${target.date.dayOfWeek.short()}" else "Only ${target.date}", true, {
            val subjects = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            viewModel.edit {
                if (target.permanent) {
                    saveFocus(FocusDefault(target.date.dayOfWeek, subjects, subjects.isNotEmpty()))
                    deleteOverride(target.date)
                } else saveOverride(FocusOverride(target.date, subjects))
            }
            focus = null
        }, { focus = null }) { Field("One subject per line (empty = no focus)", text, { text = it }, lines = 3) }
    }
    if (demo) AlertDialog(
        onDismissRequest = { demo = false },
        title = { Text("DEMO · Next Week's CT Preparation") },
        text = { Text("Your next week's CTs are approaching.\n\n• Statistics CT (demo date)\n• Manufacturing Process CT (demo date)\n\nNothing is saved.") },
        confirmButton = { TextButton({ demo = false }) { Text("Close") } }
    )
}

@Composable
private fun ExamDialog(today: LocalDate, onDismiss: () -> Unit, onSave: (Exam) -> Unit) {
    var subject by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("CT 1") }
    var dateText by remember { mutableStateOf("") }
    var timeText by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var topics by remember { mutableStateOf("") }
    val date = parseDate(dateText)?.takeIf { it >= today }
    val time = parseTime(timeText)
    val valid = subject.isNotBlank() && date != null && (timeText.isBlank() || time != null)

    FormDialog("Add CT", valid, {
        onSave(
            Exam(0, subject.trim(), title.trim(), date!!,
                topics.lines().filter { it.isNotBlank() }.map { Topic(0, it.trim()) },
                time, duration.toIntOrNull(), location.trim(), notes.trim())
        )
    }, onDismiss) {
        Field("Subject", subject, { subject = it })
        Field("Title", title, { title = it })
        Field("Date (YYYY-MM-DD)", dateText, { dateText = it }, dateText.isNotBlank() && date == null)
        Field("Start time (HH:MM, optional)", timeText, { timeText = it }, timeText.isNotBlank() && time == null)
        Field("Duration in minutes (optional)", duration, { duration = it })
        Field("Location (optional)", location, { location = it })
        Field("Topics, one per line", topics, { topics = it }, lines = 3)
        Field("Notes", notes, { notes = it }, lines = 2)
    }
}
