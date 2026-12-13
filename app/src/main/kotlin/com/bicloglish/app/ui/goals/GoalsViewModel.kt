package com.bicloglish.app.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.ProgressRepository
import com.bicloglish.app.reminders.ReminderRepository
import com.bicloglish.core.progress.StreakGoal
import com.bicloglish.core.progress.StreakStats
import com.bicloglish.core.reminders.Reminder
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeckProgress(val deck: Deck, val goal: StreakGoal, val stats: StreakStats)

class GoalsViewModel(
    private val progress: ProgressRepository,
    private val reminders: ReminderRepository,
) : ViewModel() {

    val decks: StateFlow<List<DeckProgress>> = combine(
        progress.goal(Deck.BIKOL), progress.stats(Deck.BIKOL),
        progress.goal(Deck.TAGALOG), progress.stats(Deck.TAGALOG),
    ) { bg, bs, tg, ts ->
        listOf(DeckProgress(Deck.BIKOL, bg, bs), DeckProgress(Deck.TAGALOG, tg, ts))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reminderList: StateFlow<List<Reminder>> =
        reminders.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateGoal(deck: Deck, transform: (StreakGoal) -> StreakGoal) {
        viewModelScope.launch { progress.updateGoal(deck, transform) }
    }

    fun addReminder(hour: Int, minute: Int) {
        viewModelScope.launch { reminders.add(hour, minute) }
    }

    fun updateReminder(reminder: Reminder) {
        viewModelScope.launch { reminders.update(reminder) }
    }

    fun deleteReminder(id: Int) {
        viewModelScope.launch { reminders.delete(id) }
    }
}
