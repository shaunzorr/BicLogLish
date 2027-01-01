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

/**
 * Tags words that give you trouble and lets them go again. Each miss adds a point of trouble; each time you
 * recall the word on a later day takes one off (two after a gap of a week or more). Answers on the same day
 * as a miss, and "Hard" ones, take nothing off: they don't show the word has stuck.
 */
object TroublePolicy {
    const val MAX = 6
    /** Trouble from which a word gets the rescue card after a miss. */
    const val STRUGGLING = 4
    /** Misses ever before a word can be tagged at all: one slip is not a problem word. */
    const val MIN_MISSES = 2
    const val LONG_GAP_DAYS = 7
    /** Interval (days) from which a word counts as well known and gets harder tests. */
    const val MATURE_DAYS = 21

    fun next(trouble: Int, grade: Grade, gapDays: Long): Int = when {
        grade == Grade.AGAIN -> trouble + 1
        grade == Grade.HARD || gapDays < 1 -> trouble
        gapDays >= LONG_GAP_DAYS -> trouble - 2
        else -> trouble - 1
    }.coerceIn(0, MAX)

    /** For words reviewed before trouble was tracked. */
    fun fromHistory(misses: Int, streak: Int): Int = (misses.coerceAtMost(MAX) - streak).coerceAtLeast(0)

    /** On the problem-words list: until its trouble is back to zero. */
    fun isTroubling(state: ReviewState?): Boolean = state != null && state.misses >= MIN_MISSES && state.trouble > 0

    fun isStruggling(state: ReviewState?): Boolean = state != null && state.trouble >= STRUGGLING

    fun isMature(state: ReviewState?): Boolean = state != null && state.intervalDays >= MATURE_DAYS
}

/**
 * Which step a card starts on, and what comes next. A word you have seen before is always tried cold first:
 * an honest attempt strengthens memory even when it fails, and it is the only answer that can tell the
 * schedule whether you still know the word. Help comes straight after a miss: pick from four, or for a word
 * that keeps failing, study it again with a memory hook first.
 */
object StudyLadder {
    /** Cards between a step and the card's next one. Recall waits longer, so it isn't just short-term memory. */
    const val GAP_AFTER_STUDY = 2
    const val GAP_AFTER_CHOICE = 5
    const val GAP_AFTER_MISS = 3
    const val GAP_BEFORE_SECOND_RECALL = 8
    /** Misses in one sitting after which a word gets the rescue card even if it isn't tagged yet. */
    const val SITTING_MISSES = 2

    fun firstStep(state: ReviewState?, isNew: Boolean, canUseContext: Boolean): StudyStep = when {
        isNew || state == null -> StudyStep.MEET
        // Well-known words alternate between plain recall and the harder sentence test.
        TroublePolicy.isMature(state) && canUseContext && state.reps % 2 == 0 -> StudyStep.CONTEXT
        else -> StudyStep.RECALL
    }

    /**
     * The next step after [step] ended with [outcome], and the gap before it; null when the card is done.
     * @param needsRescue the word keeps failing: study it again rather than going straight to the choices
     * @param needsSecondRecall a new or missed word must be recalled twice, spaced out, before it is done
     */
    fun next(step: StudyStep, outcome: StepOutcome, needsRescue: Boolean, needsSecondRecall: Boolean): Pair<StudyStep, Int>? = when {
        step == StudyStep.MEET || step == StudyStep.RESCUE -> StudyStep.CHOOSE to GAP_AFTER_STUDY
        outcome == StepOutcome.WRONG -> (if (needsRescue) StudyStep.RESCUE else StudyStep.CHOOSE) to GAP_AFTER_MISS
        step == StudyStep.CHOOSE -> StudyStep.RECALL to GAP_AFTER_CHOICE
        needsSecondRecall -> StudyStep.RECALL to GAP_BEFORE_SECOND_RECALL
        else -> null
    }
}

/**
 * Free practice uses the same ladder but may start a word with help, because nothing in practice is used
 * to judge whether you know it: practice never changes the schedule or the trouble tags.
 */
object PracticeLadder {
    fun firstStep(state: ReviewState?, @Suppress("UNUSED_PARAMETER") isNew: Boolean, canUseContext: Boolean): StudyStep = when {
        // A word you have never studied (practising a topic or saved words): study it first.
        state == null -> StudyStep.MEET
        TroublePolicy.isStruggling(state) -> StudyStep.RESCUE
        TroublePolicy.isTroubling(state) || state.reps == 0 -> StudyStep.CHOOSE
        TroublePolicy.isMature(state) && canUseContext -> StudyStep.CONTEXT
        else -> StudyStep.RECALL
    }
}
