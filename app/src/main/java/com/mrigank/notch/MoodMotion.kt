package com.mrigank.notch

import kotlin.math.abs

/** CSS cubic-bezier timing function, solved for x (pure Kotlin so the engine is unit-testable). */
class Bezier(private val x1: Float, private val y1: Float, private val x2: Float, private val y2: Float) {
    private fun cx(t: Float) = 3 * x1 * t * (1 - t) * (1 - t) + 3 * x2 * t * t * (1 - t) + t * t * t
    private fun cy(t: Float) = 3 * y1 * t * (1 - t) * (1 - t) + 3 * y2 * t * t * (1 - t) + t * t * t
    private fun dx(t: Float) = 3 * x1 * (1 - t) * (1 - t) + 6 * (x2 - x1) * t * (1 - t) + 3 * (1 - x2) * t * t

    fun at(x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        var t = x
        repeat(8) { val d = dx(t); if (abs(d) < 1e-5f) return@repeat; t = (t - (cx(t) - x) / d).coerceIn(0f, 1f) }
        return cy(t)
    }

    companion object {
        val EASE = Bezier(.25f, .1f, .25f, 1f)          // CSS default
        val EASE_IN_OUT = Bezier(.42f, 0f, .58f, 1f)
        val EASE_OUT = Bezier(0f, 0f, .58f, 1f)
        val LINEAR = Bezier(0f, 0f, 1f, 1f)
    }
}

/**
 * One looping keyframe track, like a CSS @keyframes property: stops at fractions of [durMs], eased per segment.
 * A CSS "25%,45%{…}" stop becomes two stops with the same value.
 */
class Track(private val durMs: Long, private val easing: Bezier, private vararg val stops: Pair<Float, Float>) {
    fun at(ms: Long): Float {
        val p = (ms % durMs).toFloat() / durMs
        for (i in 0 until stops.size - 1) {
            val (a, va) = stops[i]; val (b, vb) = stops[i + 1]
            if (p <= b) return if (b <= a) vb else va + (vb - va) * easing.at((p - a) / (b - a))
        }
        return stops.last().second
    }
}

private fun track(durMs: Long, e: Bezier, vararg stops: Pair<Number, Number>) =
    Track(durMs, e, *stops.map { it.first.toFloat() to it.second.toFloat() }.toTypedArray())

/** Whole-island motion, in dp and degrees; [glow] is the Angry ring's opacity 0..1 (spec §4). */
data class IslandPose(
    val tx: Float = 0f, val ty: Float = 0f, val scaleX: Float = 1f, val scaleY: Float = 1f,
    val rotation: Float = 0f, val glow: Float = 0f,
)

/**
 * The spec's §4 animations (values from Cartoon.dc.html). Eye values are viewBox units; island values are dp.
 * [eyes]/[island] take the time since the mood started, so loops restart when the mood changes (like CSS classes).
 */
object MoodMotion {
    private val E = Bezier.EASE; private val IO = Bezier.EASE_IN_OUT; private val OUT = Bezier.EASE_OUT; private val LIN = Bezier.LINEAR

    // Unbothered
    private val driftX = track(6000, IO, 0 to 0, .25 to -5, .45 to -5, .65 to 4, .85 to 4, 1 to 0)
    private val driftY = track(6000, IO, 0 to 0, .25 to 1, .45 to 1, .65 to -1, .85 to -1, 1 to 0)
    private val blinkCalm = track(5000, E, 0 to .4, .84 to .4, .88 to 1, .91 to .4, .94 to 1, .97 to .4, 1 to .4) // rest .4, not .22 (P62)
    private val breathe = track(3000, IO, 0 to 1, .5 to 1.04, 1 to 1)

    // Side-eye
    private val sideX = track(4500, IO, 0 to 6.5, .6 to 6.5, .66 to -1, .72 to 0, .82 to 0, .88 to 8.5, .93 to 6.5, 1 to 6.5)
    private val sideY = track(4500, IO, 0 to 1, .6 to 1, .66 to 0, .72 to 0, .82 to 0, .88 to 1, .93 to 1, 1 to 1)
    private val blinkSide = track(4500, E, 0 to .45, .48 to .45, .53 to .8, .58 to .45, 1 to .45)
    private val raiseY = track(4500, IO, 0 to 0, .15 to 0, .25 to -5, .7 to -5, 1 to 0)
    private val raiseRot = track(4500, IO, 0 to 0, .15 to 0, .25 to -12, .7 to -12, 1 to 0)
    private val tilt = track(4500, IO, 0 to 0, .15 to 0, .25 to -3, .7 to -3, 1 to 0)

    // Really?
    private val squint = track(2400, IO, 0 to .55, .25 to .72, .4 to .72, 1 to .55)
    private val popY = track(2400, IO, 0 to 0, .08 to -10, .14 to -6, .2 to -8, .42 to -8, .52 to -1, 1 to 0)
    private val popRot = track(2400, IO, 0 to 0, .08 to -16, .14 to -10, .2 to -13, .42 to -13, .52 to 0, 1 to 0)
    private val take = track(2400, OUT, 0 to 1, .08 to 1.09, .14 to .96, .2 to 1, 1 to 1)

    // Eye-roll
    private val rollX = track(3200, IO, 0 to 0, .15 to -8, .3 to -6, .45 to 2, .55 to 7, .65 to 1, .85 to 1, 1 to 0)
    private val rollY = track(3200, IO, 0 to 0, .15 to 0, .3 to -8, .45 to -11, .55 to -7, .65 to -11, .85 to -11, 1 to 0)
    private val rollLid = track(3200, IO, 0 to .3, .55 to .3, .7 to .44, .85 to .44, 1 to .3)
    private val dip = track(3200, IO, 0 to 0, .45 to 0, .6 to 3, .85 to 3, 1 to 0)
    private val slumpY = track(3200, IO, 0 to 0, .55 to 0, .7 to 3, .85 to 3, 1 to 0)
    private val slumpSX = track(3200, IO, 0 to 1, .55 to 1, .7 to 1.04, .85 to 1.04, 1 to 1)
    private val slumpSY = track(3200, IO, 0 to 1, .55 to 1, .7 to .92, .85 to .92, 1 to 1)

    // Angry
    private val trembleX = track(220, LIN, 0 to 0, .25 to -1, .75 to 1, 1 to 0)
    private val browAY = track(1200, IO, 0 to 4, .5 to 6, 1 to 4)
    private val browARot = track(1200, IO, 0 to 22, .5 to 28, 1 to 22)
    private val shake = track(2000, IO, 0 to 0, .7 to 0, .74 to -5, .78 to 5, .82 to -4, .86 to 4, .9 to 0, 1 to 0)
    private val fume = track(1200, IO, 0 to 0, .5 to .9, 1 to 0)

    fun eyes(m: Mood, ms: Long): EyePose = when (m) {
        Mood.UNBOTHERED -> blinkCalm.at(ms).let { EyePose(pupilX = driftX.at(ms), pupilY = driftY.at(ms), lidL = it, lidR = it) }
        Mood.SIDE_EYE -> blinkSide.at(ms).let {
            EyePose(pupilX = sideX.at(ms), pupilY = sideY.at(ms), lidL = it, lidR = it, browRY = raiseY.at(ms), browRRot = raiseRot.at(ms))
        }
        Mood.REALLY -> EyePose(lidL = squint.at(ms), lidR = .05f, browLY = 3f, browLRot = 10f, browRY = popY.at(ms), browRRot = popRot.at(ms))
        Mood.EYE_ROLL -> rollLid.at(ms).let { lid -> dip.at(ms).let { d ->
            EyePose(pupilX = rollX.at(ms), pupilY = rollY.at(ms), lidL = lid, lidR = lid, browLY = d, browRY = d) } }
        Mood.ANGRY -> browAY.at(ms).let { by -> browARot.at(ms).let { br ->
            EyePose(pupilX = trembleX.at(ms), pupilY = 1f, pupilScale = .72f, lidL = .5f, lidR = .5f, lidRotL = 16f, lidRotR = -16f,
                browLY = by, browLRot = br, browRY = by, browRRot = -br) } }
    }

    // Looking around (onboarding 3/3, P77 s-look): eyes wide, pupils up, glancing left then right every 3 s
    private val lookX = track(3000, IO, 0 to 0, .3 to 0, .4 to -6, .6 to -6, .7 to 6, .9 to 6, 1 to 0)
    private val lookY = track(3000, IO, 0 to -6, .3 to -6, .4 to -5, .6 to -5, .7 to -5, .9 to -5, 1 to -6)
    fun lookAround(ms: Long) = EyePose.LOOK.copy(pupilX = lookX.at(ms), pupilY = lookY.at(ms))

    // Confused (stats screen, M7 alert; not a pill mood, P73): looks left, then right; one brow up, one down
    private val confusedX = track(3600, IO, 0 to -5, .3 to -5, .4 to 5, .7 to 5, .8 to -5, 1 to -5)
    fun confused(ms: Long) = EyePose.CONFUSED.copy(pupilX = confusedX.at(ms))

    fun island(m: Mood, ms: Long): IslandPose = when (m) {
        Mood.UNBOTHERED -> breathe.at(ms).let { IslandPose(scaleX = it, scaleY = it) }
        Mood.SIDE_EYE -> IslandPose(rotation = tilt.at(ms))
        Mood.REALLY -> take.at(ms).let { IslandPose(scaleX = it, scaleY = it) }
        Mood.EYE_ROLL -> IslandPose(ty = slumpY.at(ms), scaleX = slumpSX.at(ms), scaleY = slumpSY.at(ms))
        Mood.ANGRY -> IslandPose(tx = shake.at(ms), glow = fume.at(ms))
    }
}
