package com.lifeos.feature.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.core.designsystem.LifeColors
import com.lifeos.domain.Category
import com.lifeos.domain.ExamPlanner
import com.lifeos.domain.ScheduledItem
import com.lifeos.domain.repository.Status
import java.time.Duration
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("h:mm a")
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

private fun range(i: ScheduledItem) = "${i.start.format(timeFormat)} – ${i.end.format(timeFormat)}"

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val time = s.now.toLocalTime()
    val current = s.schedule.current(time)
    val next = s.schedule.next(time)
    val greeting = when (s.now.hour) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(greeting, style = MaterialTheme.typography.headlineMedium)
            Muted(s.now.format(dateFormat))
            Muted(
                when {
                    s.nextPrayer != null ->
                        "Next: ${s.nextPrayer.first.name.lowercase().replaceFirstChar { it.uppercase() }} at ${s.nextPrayer.second.format(timeFormat)}"
                    !s.hasLocation -> "Set your location in Settings for prayer times. Using fallback times."
                    else -> "No more prayers today"
                }
            )
        }
        item {
            Panel {
                Label("TODAY")
                Text("${s.done} of ${s.trackable.size} completed", style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(
                    progress = { if (s.trackable.isEmpty()) 0f else s.done.toFloat() / s.trackable.size },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                if (s.courses.isNotEmpty()) {
                    Muted("Lectures: ${s.courses.count(s::lectureDone)} of ${s.courses.size}")
                }
            }
        }
        item {
            Panel {
                Label("NOW")
                if (current == null) Text("Free time", style = MaterialTheme.typography.titleLarge)
                else {
                    Text(current.title, style = MaterialTheme.typography.titleLarge)
                    if (current.subtitle.isNotBlank()) Muted(current.subtitle)
                    Muted("${range(current)} · ${Duration.between(time, current.end).toMinutes()} min left")
                    s.statusOf(current)?.let { Muted("Status: ${it.name.lowercase()}") }
                    Row {
                        TextButton({ viewModel.setStatus(current, Status.DONE) }) { Text("Done") }
                        TextButton({ viewModel.setStatus(current, Status.STARTED) }) { Text("Start") }
                        TextButton({ viewModel.setStatus(current, Status.SKIPPED) }) { Text("Skip") }
                        if (current.category != Category.UNIVERSITY) {
                            TextButton({ viewModel.snooze(current) }) { Text("+10 min") }
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Label("UP NEXT")
                Text(next?.title ?: "Nothing else today", style = MaterialTheme.typography.titleMedium)
                next?.let { Muted(range(it)) }
            }
        }
        if (s.schedule.unplaced.isNotEmpty() || s.schedule.conflicts.isNotEmpty()) {
            item {
                Panel {
                    Label("NEEDS ATTENTION")
                    s.schedule.unplaced.forEach {
                        Text("No room for ${it.title} (${it.minutes} min)", color = LifeColors.Warning)
                        if (it.suggestions.isNotEmpty()) {
                            Muted("Free from " + it.suggestions.joinToString { t -> t.format(timeFormat) })
                        }
                    }
                    s.schedule.conflicts.forEach {
                        Text("${it.first.title} overlaps ${it.second.title}", color = LifeColors.Warning)
                    }
                }
            }
        }
        if (s.courses.isNotEmpty()) {
            item { Label("LECTURES TO COMPLETE") }
            items(s.courses, key = { "lecture-$it" }) { code ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(s.lectureDone(code), { viewModel.setLecture(code, it) })
                    Text(code)
                }
            }
        }
        item { Label("TODAY'S PLAN") }
        items(s.schedule.items, key = { "plan-${it.key}" }) { item ->
            val status = s.statusOf(item)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(status == Status.DONE, { viewModel.setStatus(item, if (it) Status.DONE else null) })
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        textDecoration = if (status == Status.SKIPPED) TextDecoration.LineThrough else null
                    )
                    Muted(listOf(range(item), item.subtitle).filter { it.isNotBlank() }.joinToString(" · "))
                    if (status == null && item.end <= time) {
                        Text("Missed", color = LifeColors.Warning, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item { Label("UPCOMING CTs") }
        if (s.exams.isEmpty()) item { Muted("No upcoming CTs added.") }
        items(s.exams.take(3), key = { "exam-${it.id}" }) { exam ->
            Panel {
                Text("${exam.subject} · ${exam.title}", style = MaterialTheme.typography.titleMedium)
                Muted(
                    "${ExamPlanner.daysLeft(s.now.toLocalDate(), exam)} days remaining · " +
                        "${ExamPlanner.progressPercent(exam)}% prepared · ${exam.topics.count { !it.done }} topics left"
                )
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) { Column(Modifier.padding(18.dp), content = content) }
}

@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Muted(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
