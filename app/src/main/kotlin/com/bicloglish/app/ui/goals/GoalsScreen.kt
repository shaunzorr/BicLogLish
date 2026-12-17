package com.bicloglish.app.ui.goals

import android.Manifest
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.BorderStroke
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.AppCards
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.reminders.ReminderNotifier
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.progress.DayCell
import com.bicloglish.core.progress.DayStatus
import com.bicloglish.core.reminders.Reminder
import com.bicloglish.core.study.Deck
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val weekOrder = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY,
)

private fun DayOfWeek.short(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())

@Composable
fun GoalsScreen(
    onBack: () -> Unit,
    viewModel: GoalsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val decks by viewModel.decks.collectAsStateWithLifecycle()
    val reminders by viewModel.reminderList.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Re-check notification permission whenever the screen comes back (e.g. from system settings).
    var canNotify by remember { mutableStateOf(ReminderNotifier.canNotify(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            canNotify = ReminderNotifier.canNotify(context)
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = ReminderNotifier.canNotify(context)
    }
    fun ensurePermission() {
        if (!canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun pickTime(initialHour: Int, initialMinute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(context, { _, h, m -> onPicked(h, m) }, initialHour, initialMinute, DateFormat.is24HourFormat(context)).show()
    }

    ScreenScaffold(title = "Goals & reminders", onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            decks.forEach { progress ->
                DeckGoalCard(
                    progress = progress,
                    onTargetChange = { t -> viewModel.updateGoal(progress.deck) { it.copy(dailyTarget = t) } },
                    onToggleRestDay = { day ->
                        viewModel.updateGoal(progress.deck) {
                            it.copy(restDays = if (day in it.restDays) it.restDays - day else it.restDays + day)
                        }
                    },
                )
            }

            Text("Reminders", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (!canNotify) {
                Card(colors = AppCards.colors(MaterialTheme.colorScheme.errorContainer), border = AppCards.border) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Notifications are off for BicLogLish, so reminders can't show.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(onClick = { ensurePermission() }) { Text("Allow") }
                            }
                            OutlinedButton(onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                )
                            }) { Text("Open settings") }
                        }
                    }
                }
            }
            if (reminders.isEmpty()) {
                Text(
                    "No reminders yet. Add one for a time you're usually free: after work, on the commute, before bed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            reminders.forEach { reminder ->
                ReminderCard(
                    reminder = reminder,
                    onChange = { updated ->
                        if (updated.enabled) ensurePermission()
                        viewModel.updateReminder(updated)
                    },
                    onPickTime = {
                        pickTime(reminder.hour, reminder.minute) { h, m ->
                            viewModel.updateReminder(reminder.copy(hour = h, minute = m))
                        }
                    },
                    onDelete = { viewModel.deleteReminder(reminder.id) },
                )
            }
            Button(
                onClick = {
                    ensurePermission()
                    pickTime(19, 0) { h, m -> viewModel.addReminder(h, m) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add reminder")
            }
            Text(
                "Android may deliver reminders a few minutes late to save battery. If they never arrive, " +
                    "turn off battery optimisation for BicLogLish in your phone's settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeckGoalCard(
    progress: DeckProgress,
    onTargetChange: (Int) -> Unit,
    onToggleRestDay: (DayOfWeek) -> Unit,
) {
    val color = languageColor(progress.deck.language)
    val stats = progress.stats
    // Local slider value so dragging is smooth; saved when released.
    var sliderValue by remember(progress.goal.dailyTarget) { mutableStateOf(progress.goal.dailyTarget.toFloat()) }

    Card(colors = AppCards.colors(), border = BorderStroke(1.dp, color.copy(alpha = 0.7f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(progress.deck.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("${if (stats.current > 0) "🔥 " else ""}${stats.current}", "current streak")
                Stat("${stats.best}", "best streak")
                Stat("${stats.todayCount}/${stats.target}", "today")
            }
            StreakCalendar(stats.history, color)

            Text("Daily goal: ${sliderValue.roundToInt()} cards", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { onTargetChange(sliderValue.roundToInt()) },
                valueRange = 5f..100f,
                steps = 18,
            )
            Text("Rest days (won't break your streak)", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                weekOrder.forEach { day ->
                    FilterChip(
                        selected = day in progress.goal.restDays,
                        onClick = { onToggleRestDay(day) },
                        label = { Text(day.short()) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
    }
}

/** Last five weeks, Monday-first, one square per day. */
@Composable
private fun StreakCalendar(history: List<DayCell>, color: Color) {
    if (history.isEmpty()) return
    val firstDay = LocalDate.ofEpochDay(history.first().day)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val cells: List<DayCell?> = List(leadingBlanks) { null } + history
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            weekOrder.forEach { day ->
                Text(
                    day.short().take(2),
                    style = MaterialTheme.typography.labelSmall,
                    color = Arcade.TextDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val cell = week.getOrNull(i)
                    val fill = when (cell?.status) {
                        null -> Color.Transparent
                        DayStatus.MET -> color
                        DayStatus.PARTIAL -> lerp(Arcade.SurfaceHigh, color, 0.4f)
                        DayStatus.TODAY_PENDING -> if (cell.count > 0) lerp(Arcade.SurfaceHigh, color, 0.4f) else Arcade.SurfaceHigh
                        DayStatus.REST -> Arcade.Outline
                        DayStatus.SHIELDED -> Arcade.Shield
                        DayStatus.MISSED -> Arcade.SurfaceHigh
                    }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).background(fill, RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (cell?.status == DayStatus.TODAY_PENDING || (cell != null && cell.day == history.last().day)) {
                            Text("•", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Text(
            "Full = goal met · light = some practice · grey = rest day · blue = saved by a shield",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    onChange: (Reminder) -> Unit,
    onPickTime: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), colors = AppCards.colors(), border = AppCards.border) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPickTime) {
                    Text(reminder.timeLabel, style = MaterialTheme.typography.headlineMedium, color = Arcade.Text)
                }
                Spacer(Modifier.weight(1f))
                Switch(checked = reminder.enabled, onCheckedChange = { onChange(reminder.copy(enabled = it)) })
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete reminder") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                weekOrder.forEach { day ->
                    FilterChip(
                        selected = day in reminder.days,
                        onClick = {
                            onChange(reminder.copy(days = if (day in reminder.days) reminder.days - day else reminder.days + day))
                        },
                        label = { Text(day.short()) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("For:", style = MaterialTheme.typography.bodyMedium)
                Deck.entries.forEach { deck ->
                    FilterChip(
                        selected = deck in reminder.decks,
                        onClick = {
                            val decks = if (deck in reminder.decks) reminder.decks - deck else reminder.decks + deck
                            if (decks.isNotEmpty()) onChange(reminder.copy(decks = decks))
                        },
                        label = { Text(deck.label) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = reminder.onlyIfGoalNotMet, onCheckedChange = { onChange(reminder.copy(onlyIfGoalNotMet = it)) })
                Text("Skip if today's goal is already done", style = MaterialTheme.typography.bodyMedium)
            }
            if (reminder.days.isEmpty()) {
                Text("Pick at least one day.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
