package com.bicloglish.app.data

import com.bicloglish.core.family.WordFamilies
import com.bicloglish.core.learn.SentenceBank
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.StudyChoices
import com.bicloglish.core.morphology.WordBreakdowns
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.search.SearchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** Immutable view of the whole dictionary (built-in + user words) with a ready search index. */
data class DictionarySnapshot(
    val entries: List<Entry>,
    val isLoaded: Boolean,
    val sentences: SentenceBank = SentenceBank.EMPTY,
) {
    val searchEngine: SearchEngine by lazy { SearchEngine(entries) }
    val families: WordFamilies by lazy { WordFamilies(entries) }
    val breakdowns: WordBreakdowns by lazy { WordBreakdowns(entries) }
    private val byId: Map<String, Entry> by lazy { entries.associateBy { it.id } }

    fun entry(id: String): Entry? = byId[id]

    /** The words [deck] studies, by id: everything but what the deck dropped or you skipped. */
    fun studied(deck: Deck, choices: StudyChoices?): Map<String, Entry> =
        byId.filterValues { (choices ?: StudyChoices.EMPTY).studies(deck, it) }

    companion object {
        val EMPTY = DictionarySnapshot(emptyList(), isLoaded = false)
    }
}

interface DictionaryRepository {
    val snapshot: StateFlow<DictionarySnapshot>
    val favoriteIds: Flow<Set<String>>

    suspend fun toggleFavorite(id: String)

    /** Creates a new user word when [entry] has a blank id, otherwise updates it. Returns the saved entry. */
    suspend fun saveUserEntry(entry: Entry): Entry
    suspend fun deleteUserEntry(id: String)

    /** Replaces saved words and own words wholesale (used by restore). */
    suspend fun replacePersonalData(favoriteIds: Set<String>, userEntries: List<Entry>)
}

class DefaultDictionaryRepository(
    private val builtInSource: AssetDictionaryDataSource,
    private val userEntryStore: UserEntryStore,
    private val favoritesStore: FavoritesStore,
    scope: CoroutineScope,
) : DictionaryRepository {

    private val builtIn = MutableStateFlow<List<Entry>?>(null)
    private val userEntries = MutableStateFlow<List<Entry>>(emptyList())
    private val sentences = MutableStateFlow(SentenceBank.EMPTY)

    override val snapshot: StateFlow<DictionarySnapshot> =
        combine(builtIn, userEntries, sentences) { base, user, bank ->
            if (base == null) DictionarySnapshot.EMPTY else DictionarySnapshot(base + user, isLoaded = true, sentences = bank)
        }.stateIn(scope, SharingStarted.Eagerly, DictionarySnapshot.EMPTY)

    override val favoriteIds: Flow<Set<String>> = favoritesStore.favoriteIds

    init {
        scope.launch {
            userEntries.value = userEntryStore.load()
            sentences.value = builtInSource.sentences()
            builtIn.value = builtInSource.load()
        }
    }

    override suspend fun toggleFavorite(id: String) = favoritesStore.toggle(id)

    override suspend fun saveUserEntry(entry: Entry): Entry {
        val saved = entry.copy(
            id = entry.id.ifBlank { "u-${UUID.randomUUID()}" },
            source = EntrySource.USER,
        )
        userEntries.update { list ->
            if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else list + saved
        }
        userEntryStore.save(userEntries.value)
        return saved
    }

    override suspend fun replacePersonalData(favoriteIds: Set<String>, userEntries: List<Entry>) {
        val users = userEntries.map { it.copy(source = EntrySource.USER) }
        this.userEntries.value = users
        userEntryStore.save(users)
        favoritesStore.setAll(favoriteIds)
    }

    override suspend fun deleteUserEntry(id: String) {
        userEntries.update { list -> list.filterNot { it.id == id } }
        userEntryStore.save(userEntries.value)
        favoritesStore.remove(id)
    }
}
