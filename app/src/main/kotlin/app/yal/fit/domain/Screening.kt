package app.yal.fit.domain

import app.yal.fit.data.Experience
import app.yal.fit.data.Screening
import app.yal.fit.data.ScreeningAnswer
import app.yal.fit.data.UserProfile

/**
 * Outcome of the short pre-exercise health questionnaire.
 *
 * The design follows the established pre-participation screening pathway
 * (general health questions first; any "yes" leads to professional advice
 * before vigorous exercise — see eparmedx.com). The app's own questions are
 * written for this app and are not copied from any published questionnaire.
 * Answers are self-reported only: READY is not medical clearance, and
 * SEEK_ADVICE is not a diagnosis — it simply means a doctor or
 * physiotherapist should be consulted before training hard, and the app
 * meanwhile generates the gentlest starting prescription.
 */
enum class ScreeningOutcome { READY, SEEK_ADVICE, NOT_COMPLETED }

object ScreeningLogic {

    /** Stable question keys, in display order. Wording lives in i18n. */
    val questionIds: List<String> = listOf(
        "heart",
        "chest",
        "dizziness",
        "joints",
        "medication",
        "other",
    )

    fun isComplete(screening: Screening?): Boolean =
        screening != null && questionIds.all { screening.answers[it] != null }

    fun outcome(screening: Screening?): ScreeningOutcome {
        if (!isComplete(screening)) return ScreeningOutcome.NOT_COMPLETED
        val needsAdvice = questionIds.any { id ->
            val answer = screening!!.answers[id]
            answer == ScreeningAnswer.YES || answer == ScreeningAnswer.NOT_SURE
        }
        return if (needsAdvice) ScreeningOutcome.SEEK_ADVICE else ScreeningOutcome.READY
    }

    /**
     * Capping rule for suggested loads while the questionnaire advises
     * professional input first: never suggest more than the last logged top
     * weight for that exercise. A gentler starting prescription (see
     * [forPlanning]) is a harm-reduction on-ramp — compare PAR-Q+'s
     * low-intensity activity pending professional review — not medical
     * clearance to progress like a healthy beginner.
     */
    fun cappedWeight(
        outcome: ScreeningOutcome,
        suggestedKg: Float,
        lastTopKg: Float?,
        estimateKg: Float,
    ): Float =
        if (outcome == ScreeningOutcome.SEEK_ADVICE) {
            // Ceiling: the last logged top weight when history exists,
            // otherwise the gentlest starting estimate — so even a
            // first-ever suggestion (e.g. from a calibration locked in
            // before the questionnaire flagged advice) cannot exceed it.
            minOf(suggestedKg, lastTopKg ?: estimateKg)
        } else {
            suggestedKg
        }
}

/**
 * The profile the planner should build from. When the questionnaire advises
 * professional input first, generation starts from the gentlest
 * prescription (beginner level) instead of the self-described experience.
 * Beginner is the floor of the prescription scale, not a safety judgement:
 * for a true beginner the dose is unchanged, which is why progression is
 * additionally held in the session screen (see
 * [ScreeningLogic.cappedWeight]) and the copy never implies clearance.
 * The stored profile keeps the person's real answers and experience.
 * Profiles created before screening existed (null) are left untouched —
 * they are prompted to complete the questionnaire, never silently
 * re-prescribed.
 */
fun UserProfile.forPlanning(): UserProfile =
    if (
        ScreeningLogic.outcome(screening) == ScreeningOutcome.SEEK_ADVICE &&
        experience != Experience.BEGINNER
    ) {
        copy(experience = Experience.BEGINNER)
    } else {
        this
    }
