package com.bicloglish.core.backup

import com.bicloglish.core.confusion.ConfusedPair
import com.bicloglish.core.confusion.ConfusionCodec
import com.bicloglish.core.confusion.ConfusionLog
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.PlayerProfileCodec
import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.progress.ActivityCodec
import com.bicloglish.core.progress.ActivityLog
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.MemoryHookCodec
import com.bicloglish.core.study.ReviewStateCodec
import com.bicloglish.core.study.StudyChoices
import com.bicloglish.core.study.StudyChoicesCodec

/** Everything personal: what a backup file holds. */
data class BackupData(
    val favoriteIds: Set<String>,
    val userEntries: List<Entry>,
    val reviews: Map<String, ReviewState>,
    val activity: ActivityLog = ActivityLog.EMPTY,
    /** XP, achievements and the rest of the game layer; null in backups made before it existed. */
    val game: PlayerProfile? = null,
    /** Memory hooks keyed like review states; empty in backups made before they existed. */
    val hooks: Map<String, String> = emptyMap(),
    /** Confused word pairs; empty in backups made before they existed. */
    val confusions: Map<String, ConfusedPair> = emptyMap(),
    /** Words you chose to study or skip. */
    val choices: StudyChoices = StudyChoices.EMPTY,
) {
    val isEmpty: Boolean get() =
        favoriteIds.isEmpty() && userEntries.isEmpty() && reviews.isEmpty() && activity.isEmpty && hooks.isEmpty() && confusions.isEmpty() && choices.byKey.isEmpty()

    /** Combines two backups. Incoming wins for the same user word; the most recently reviewed state wins. */
    fun mergedWith(incoming: BackupData): BackupData = BackupData(
        favoriteIds = favoriteIds + incoming.favoriteIds,
        userEntries = (userEntries.associateBy { it.id } + incoming.userEntries.associateBy { it.id }).values.toList(),
        reviews = (reviews.keys + incoming.reviews.keys).associateWith { id ->
            val mine = reviews[id]
            val theirs = incoming.reviews[id]
            when {
                mine == null -> theirs!!
                theirs == null -> mine
                theirs.lastReviewedDay >= mine.lastReviewedDay -> theirs
                else -> mine
            }
        },
        activity = activity.mergedWith(incoming.activity),
        game = when {
            game == null -> incoming.game
            incoming.game == null -> game
            else -> PlayerProfileCodec.merge(game, incoming.game)
        },
        hooks = hooks + incoming.hooks,
        confusions = ConfusionLog.merge(confusions, incoming.confusions),
        choices = StudyChoices(choices.byKey + incoming.choices.byKey),
    )

    companion object {
        val EMPTY = BackupData(emptySet(), emptyList(), emptyMap())
    }
}

/**
 * Plain-text backup format: a magic line, then [sections]. Sections reuse the app's TSV formats,
 * so a backup can be opened and read in any text editor.
 */
object BackupCodec {
    private const val MAGIC = "BICLOGLISH-BACKUP"
    private const val VERSION = 3
    private const val FAVORITES = "[favorites]"
    private const val USER_ENTRIES = "[user_entries]"
    private const val REVIEWS = "[reviews]"
    private const val ACTIVITY = "[activity]"
    private const val GAME = "[game]"
    private const val HOOKS = "[hooks]"
    private const val CONFUSIONS = "[confusions]"
    private const val CHOICES = "[study_choices]"

    fun encode(data: BackupData): String = buildString {
        appendLine("$MAGIC $VERSION")
        appendLine(FAVORITES)
        data.favoriteIds.sorted().forEach { appendLine(it) }
        appendLine(USER_ENTRIES)
        append(TsvDictionaryCodec.encode(data.userEntries))
        appendLine(REVIEWS)
        append(ReviewStateCodec.encode(data.reviews.values))
        appendLine(ACTIVITY)
        append(ActivityCodec.encode(data.activity))
        data.game?.let {
            appendLine(GAME)
            append(PlayerProfileCodec.encode(it))
        }
        if (data.hooks.isNotEmpty()) {
            appendLine(HOOKS)
            append(MemoryHookCodec.encode(data.hooks))
        }
        if (data.confusions.isNotEmpty()) {
            appendLine(CONFUSIONS)
            append(ConfusionCodec.encode(data.confusions))
        }
        if (data.choices.byKey.isNotEmpty()) {
            appendLine(CHOICES)
            append(StudyChoicesCodec.encode(data.choices))
        }
    }

    /** @throws IllegalArgumentException if the text is not a BicLogLish backup. */
    fun decode(text: String): BackupData {
        val lines = text.lines().map { it.trimEnd('\r') }
        require(lines.firstOrNull()?.startsWith(MAGIC) == true) { "Not a BicLogLish backup file" }

        val sections = mutableMapOf<String, MutableList<String>>()
        var current: MutableList<String>? = null
        for (line in lines.drop(1)) {
            if (line in setOf(FAVORITES, USER_ENTRIES, REVIEWS, ACTIVITY, GAME, HOOKS, CONFUSIONS, CHOICES)) {
                current = sections.getOrPut(line) { mutableListOf() }
            } else {
                current?.add(line)
            }
        }
        return BackupData(
            favoriteIds = sections[FAVORITES].orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            userEntries = sections[USER_ENTRIES]?.joinToString("\n")
                ?.let { TsvDictionaryCodec.decode(it, EntrySource.USER) }.orEmpty(),
            reviews = sections[REVIEWS]?.joinToString("\n")?.let { ReviewStateCodec.decode(it) }.orEmpty(),
            activity = sections[ACTIVITY]?.joinToString("\n")?.let { ActivityCodec.decode(it) } ?: ActivityLog.EMPTY,
            game = sections[GAME]?.joinToString("\n")?.let { PlayerProfileCodec.decode(it) },
            hooks = sections[HOOKS]?.joinToString("\n")?.let { MemoryHookCodec.decode(it) }.orEmpty(),
            confusions = sections[CONFUSIONS]?.joinToString("\n")?.let { ConfusionCodec.decode(it) }.orEmpty(),
            choices = sections[CHOICES]?.joinToString("\n")?.let { StudyChoicesCodec.decode(it) } ?: StudyChoices.EMPTY,
        )
    }
}
