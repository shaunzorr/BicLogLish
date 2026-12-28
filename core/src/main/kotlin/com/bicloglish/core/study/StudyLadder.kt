package com.bicloglish.core.study

/**
 * The kinds of exercise a card can be, from most support to least.
 *
 * The order follows the learning research the app is built on:
 * - New words are studied before they are tested (encoding first: meaning, root, example, a memory hook).
 * - Recognition (pick from four) comes before recall, so the first retrievals succeed; retrieval that
 *   fails over and over teaches little (desirable difficulty only helps when the answer can be reached).
 * - Recall (type the word) is the real test and the only step that moves the spaced-repetition schedule
 *   (the testing effect, spaced across days).
 * - Words already known well are tested harder: produced inside a real sentence, closer to speaking.
 */
enum class StudyStep {
    /** First sight of a new word: everything about it, nothing to answer. */
    MEET,
    /** A word you keep forgetting: studied again with your memory hook before it is tested. */
    RESCUE,
    /** Pick the answer from four. */
    CHOOSE,
    /** Type (or flip) the answer: graded on the schedule. */
    RECALL,
    /** Type the word into a sentence it belongs in: graded on the schedule. */
    CONTEXT;

    /** Steps whose answer is recorded on the review schedule. */
    val isGraded: Boolean get() = this == RECALL || this == CONTEXT
}

enum class StepOutcome { SEEN, CORRECT, WRONG }

/** When a word counts as one you are struggling with, and when it counts as well known. */
object StrugglePolicy {
    /** Misses before a word gets the rescue treatment. */
    const val MISSES = 4
    /** Correct answers in a row that count as recovered. */
    const val RECOVERED_STREAK = 3
    /** Interval (days) from which a word counts as well known and gets harder tests. */
    const val MATURE_DAYS = 21

    fun isStruggling(state: ReviewState?): Boolean =
        state != null && state.misses >= MISSES && state.streak < RECOVERED_STREAK

    fun isMature(state: ReviewState?): Boolean = state != null && state.intervalDays >= MATURE_DAYS
}

/**
 * Which step a card starts on, and what comes next. Within a sitting a card climbs
 * MEET/RESCUE -> CHOOSE -> RECALL and is done once recalled correctly (successive relearning: retrieve to a
 * correct answer each sitting, then again on later days). A miss sends it back a rung, a few cards later.
 */
object StudyLadder {
    /** Cards between a step and the card's next step: short gaps, so it is retrieved again while fresh. */
    const val GAP_AFTER_STUDY = 2
    const val GAP_AFTER_CHOICE = 3
    const val GAP_AFTER_MISS = 3

    fun firstStep(state: ReviewState?, isNew: Boolean, canUseContext: Boolean): StudyStep = when {
        isNew || state == null -> StudyStep.MEET
        StrugglePolicy.isStruggling(state) -> StudyStep.RESCUE
        // Forgotten last time (reps reset): recognise it again before recalling it.
        state.reps == 0 -> StudyStep.CHOOSE
        // Well-known words alternate between plain recall and the harder sentence test.
        StrugglePolicy.isMature(state) && canUseContext && state.reps % 2 == 0 -> StudyStep.CONTEXT
        else -> StudyStep.RECALL
    }

    /** The next step after [step] ended with [outcome], and the gap before it; null when the card is done. */
    fun next(step: StudyStep, outcome: StepOutcome): Pair<StudyStep, Int>? = when (step) {
        StudyStep.MEET, StudyStep.RESCUE -> StudyStep.CHOOSE to GAP_AFTER_STUDY
        StudyStep.CHOOSE ->
            if (outcome == StepOutcome.WRONG) StudyStep.CHOOSE to GAP_AFTER_MISS else StudyStep.RECALL to GAP_AFTER_CHOICE
        StudyStep.RECALL, StudyStep.CONTEXT ->
            if (outcome == StepOutcome.WRONG) StudyStep.CHOOSE to GAP_AFTER_MISS else null
    }
}

/**
 * Free practice uses the same ladder, but starts each word from how much trouble it has given you rather
 * than from the review schedule: practice never changes the schedule, so "due" means nothing here.
 */
object PracticeLadder {
    /** Misses from which a word counts as troubling: recognised first, then recalled. */
    const val TROUBLING_MISSES = 2

    fun isTroubling(state: ReviewState?): Boolean = state != null && state.misses >= TROUBLING_MISSES

    fun firstStep(state: ReviewState?, @Suppress("UNUSED_PARAMETER") isNew: Boolean, canUseContext: Boolean): StudyStep = when {
        // A word you have never studied (practising a topic or saved words): study it first.
        state == null -> StudyStep.MEET
        StrugglePolicy.isStruggling(state) -> StudyStep.RESCUE
        isTroubling(state) || state.reps == 0 -> StudyStep.CHOOSE
        StrugglePolicy.isMature(state) && canUseContext -> StudyStep.CONTEXT
        else -> StudyStep.RECALL
    }
}
