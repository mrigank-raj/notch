package com.mrigank.notch

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * One frame of the eyes, in the spec's 80×44 viewBox units (spec §3). Lids: 0 = open, 1 = closed (scaleY from the
 * lid's top edge). Rotations in degrees. Brow/pupil offsets are translations.
 */
data class EyePose(
    val pupilX: Float = 0f, val pupilY: Float = 0f, val pupilScale: Float = 1f,
    val lidL: Float = 0f, val lidR: Float = 0f, val lidRotL: Float = 0f, val lidRotR: Float = 0f,
    val browLY: Float = 0f, val browLRot: Float = 0f, val browRY: Float = 0f, val browRRot: Float = 0f,
    val browFlat: Float = 1f, // vertical scale of both brow curves around their centre: < 1 = flatter
    val closedLines: Boolean = false, // sleeping: the closed-eye curves drawn over shut lids (stats "Notch is asleep")
) {
    companion object {
        /** Stats "Notch is asleep" (Stats.dc.html, 2nd phone): lids shut, closed-eye curves, relaxed brows dropped 3. */
        /** Onboarding 3/3 "looking around" (P77): lids almost open, brows up, pupils up; animated by MoodMotion.lookAround. */
        val LOOK = EyePose(pupilY = -6f, lidL = .05f, lidR = .05f, browLY = -3f, browRY = -3f)
        /** Stats "Notch might be confused" (M7, P73): glancing up to one side, left brow raised, right brow lowered. */
        val CONFUSED = EyePose(pupilX = -5f, pupilY = -3f, lidL = .1f, lidR = .35f, browLY = -2.5f, browLRot = -8f, browRY = 2f, browRRot = 12f) // left brow stays inside the 80x44 box
        val SLEEP = EyePose(lidL = 1f, lidR = 1f, browLY = 5.5f, browRY = 5.5f, browFlat = .69f, closedLines = true)
        /**
         * Stats "before your data starts" (3rd phone): Unbothered's drift and slow double blink with the design's
         * relaxed brows (path "M13 9 Q24 5 35 8" = the normal brow ~2.5 lower and ~0.69 as tall).
         */
        fun relaxed(base: EyePose) = base.copy(browLY = 2.5f, browRY = 2.5f, browFlat = .69f)

        /** Static pose = each mood's most expressive moment (P61). Also the reduced-motion pose. */
        fun static(m: Mood) = when (m) {
            Mood.UNBOTHERED -> EyePose(lidL = .4f, lidR = .4f, browLY = 2.5f, browRY = 2.5f, browFlat = .45f) // lazy, sleepy
            Mood.SIDE_EYE -> EyePose(pupilX = 6.5f, pupilY = 1f, lidL = .45f, lidR = .45f, browRY = -5f, browRRot = -12f)
            Mood.REALLY -> EyePose(lidL = .55f, lidR = .05f, browLY = 3f, browLRot = 10f)
            Mood.EYE_ROLL -> EyePose(pupilX = 1f, pupilY = -11f, lidL = .44f, lidR = .44f, browLY = 3f, browRY = 3f)
            Mood.ANGRY -> EyePose(pupilY = 1f, pupilScale = .72f, lidL = .5f, lidR = .5f, lidRotL = 16f, lidRotR = -16f,
                browLY = 4f, browLRot = 22f, browRY = 4f, browRRot = -22f)
        }
    }
}

/** Draws the cartoon eyes from the spec's geometry (viewBox 0 0 80 44) with Canvas (E62). */
class EyesView(context: Context) : View(context) {
    var pose = EyePose.static(Mood.UNBOTHERED)
        set(value) { field = value; invalidate() }

    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val brow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 4f; strokeCap = Paint.Cap.ROUND
    }
    private val eyeL = RectF(24f - 13f, 25f - 15f, 24f + 13f, 25f + 15f)
    private val eyeR = RectF(56f - 13f, 25f - 15f, 56f + 13f, 25f + 15f)
    private val clipL = Path().apply { addOval(eyeL, Path.Direction.CW) }
    private val clipR = Path().apply { addOval(eyeR, Path.Direction.CW) }
    private val browLPath = Path().apply { moveTo(13f, 7f); quadTo(24f, 1f, 35f, 6f) }
    private val browRPath = Path().apply { moveTo(45f, 6f); quadTo(56f, 1f, 67f, 7f) }
    private val closedPath = Path().apply { moveTo(12f, 30f); quadTo(24f, 36f, 36f, 30f); moveTo(44f, 30f); quadTo(56f, 36f, 68f, 30f) }
    private val closed = Paint(brow).apply { strokeWidth = 3f }

    override fun onDraw(c: Canvas) {
        val p = pose
        c.save()
        c.scale(width / VB_W, height / VB_H)
        c.drawOval(eyeL, white); c.drawOval(eyeR, white)
        pupil(c, 24f, p); pupil(c, 56f, p)
        lid(c, clipL, 24f, 8f, p.lidL, p.lidRotL); lid(c, clipR, 56f, 40f, p.lidR, p.lidRotR)
        browStroke(c, browLPath, 24f, p.browLY, p.browLRot, p.browFlat); browStroke(c, browRPath, 56f, p.browRY, p.browRRot, p.browFlat)
        if (p.closedLines) c.drawPath(closedPath, closed)
        c.restore()
    }

    /** Pupil group with its shine, moved and scaled around the pupil centre. */
    private fun pupil(c: Canvas, cx: Float, p: EyePose) {
        c.save()
        c.translate(cx + p.pupilX, 26f + p.pupilY); c.scale(p.pupilScale, p.pupilScale)
        c.drawCircle(0f, 0f, 7.5f, black); c.drawCircle(3f, -3f, 2.4f, white)
        c.restore()
    }

    /** Lid: rect x..x+32 from y 9, closed by scaleY from its top edge, rotated around its top centre, clipped to the eye. */
    private fun lid(c: Canvas, clip: Path, cx: Float, x: Float, closed: Float, rot: Float) {
        if (closed <= 0f) return
        c.save()
        c.clipPath(clip)
        c.rotate(rot, cx, 9f)
        c.drawRect(x, 9f, x + 32f, 9f + 32f * closed, black)
        c.restore()
    }

    /** Brow: translated, then rotated around the centre of its curve's bounding box (≈ (cx, 5.36)). */
    private fun browStroke(c: Canvas, path: Path, cx: Float, dy: Float, rot: Float, flat: Float) {
        c.save()
        c.translate(0f, dy); c.rotate(rot, cx, BROW_CY); c.scale(1f, flat, cx, BROW_CY)
        c.drawPath(path, brow)
        c.restore()
    }

    private companion object {
        const val VB_W = 80f; const val VB_H = 44f
        const val BROW_CY = 5.36f // y-centre of the brow curve's bounding box (3.73..7)
    }
}

/**
 * The collapsed pill (spec §3): black, 40dp tall, radius 20dp; padding 12dp left / 16dp right; eyes 66×36dp,
 * 10dp gap, count white 18sp weight 900 with tabular numbers. Animates via [tick] (E62); [show] = static pose (P61).
 */
class PillView(context: Context) : LinearLayout(context) {
    private val dp = resources.displayMetrics.density
    val eyes = EyesView(context)
    val count = TextView(context).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 900, false) else Typeface.DEFAULT_BOLD
        fontFeatureSettings = "tnum"
        maxLines = 1
        includeFontPadding = false
    }
    var mood = Mood.UNBOTHERED
        private set
    private var moodStart = 0L
    private var glow = 0f
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GLOW_RED }
    private val glowRect = RectF()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding((12 * dp).toInt(), 0, (16 * dp).toInt(), 0)
        background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = 20 * dp }
        addView(eyes, LayoutParams((66 * dp).toInt(), (36 * dp).toInt()))
        addView(count, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = (10 * dp).toInt() })
    }

    /** Static pose (preview, reduced motion): the mood's most expressive moment, no island motion (P61, P67). */
    fun show(n: Int, m: Mood) {
        count.text = n.toString(); mood = m
        showStatic()
    }

    /** No motion: static eyes, island at rest, Angry keeps a steady red ring so the mood still reads (P67). */
    fun showStatic() {
        eyes.pose = EyePose.static(mood)
        setIsland(IslandPose(glow = if (mood == Mood.ANGRY) STEADY_GLOW else 0f))
    }

    /** Set the mood for animation; loops restart from 0 when it changes (like a CSS class change). */
    fun setMood(m: Mood, nowMs: Long) { if (m != mood) { mood = m; moodStart = nowMs } }

    /** One animation frame (spec §4). */
    fun tick(nowMs: Long) {
        val t = nowMs - moodStart
        eyes.pose = MoodMotion.eyes(mood, t)
        setIsland(MoodMotion.island(mood, t))
    }

    private fun setIsland(i: IslandPose) {
        translationX = i.tx * dp; translationY = i.ty * dp
        scaleX = i.scaleX; scaleY = i.scaleY; rotation = i.rotation
        if (i.glow != glow) { glow = i.glow; invalidate() }
    }

    /** The Angry red ring (spec §4: 4dp, #FF3B30, 0 to 90% opacity), drawn just outside the pill, under it. */
    override fun draw(canvas: Canvas) {
        if (glow > 0f) {
            val r = 4 * dp
            glowRect.set(-r, -r, width + r, height + r)
            glowPaint.alpha = (glow * 255).toInt()
            canvas.drawRoundRect(glowRect, height / 2f + r, height / 2f + r, glowPaint)
        }
        super.draw(canvas)
    }

    companion object {
        const val HEIGHT_DP = 40
        /** Angry ring opacity when nothing may move (spec §4 peak is 0.9). */
        const val STEADY_GLOW = .9f
        private val GLOW_RED = Color.parseColor("#FF3B30")
    }
}

/** Progress bar for the peek card (spec §5): 4dp, track #2A2A2A, fill white (red #FF453A in Angry). */
class PeekBar(context: Context) : View(context) {
    var fill = 0f
        set(v) { field = v; invalidate() }
    var fillColor = Color.WHITE
        set(v) { field = v; invalidate() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        val rad = height / 2f
        paint.color = TRACK; r.set(0f, 0f, width.toFloat(), height.toFloat()); c.drawRoundRect(r, rad, rad, paint)
        if (fill > 0f) { paint.color = fillColor; r.right = width * fill; c.drawRoundRect(r, rad, rad, paint) }
    }

    private companion object { val TRACK = Color.parseColor("#2A2A2A") }
}

/**
 * Tap-to-peek card (spec §5): black, radius 24dp, padding 14dp × 12dp. Row 1: animated eyes 60×33dp + mood line
 * (white 15sp weight 900); row 2: details (#A8A8A8 12sp weight 600); row 3: progress bar. Same mood motion as the pill.
 */
class PeekCard(context: Context) : LinearLayout(context) {
    private val dp = resources.displayMetrics.density
    val eyes = EyesView(context)
    private val line = TextView(context).apply {
        setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = weight(900); includeFontPadding = false
    }
    private val details = TextView(context).apply {
        setTextColor(Color.parseColor("#A8A8A8")); setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = weight(600); includeFontPadding = false
    }
    private val bar = PeekBar(context)
    var mood = Mood.UNBOTHERED
        private set
    private var moodStart = 0L
    private var glow = 0f
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF3B30") }
    private val glowRect = RectF()
    private val radius = 24 * dp
    private val bg = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = radius }

    init {
        orientation = VERTICAL
        setPadding((14 * dp).toInt(), (12 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
        background = bg
        addView(LinearLayout(context).apply {
            orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(eyes, LayoutParams((60 * dp).toInt(), (33 * dp).toInt()))
            addView(line, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = (10 * dp).toInt() })
        })
        addView(details, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = (8 * dp).toInt() })
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, (4 * dp).toInt()).apply { topMargin = (8 * dp).toInt() })
    }

    /** Tap-to-peek content (spec §5). [minutes] = today's tracked time. */
    fun bind(count: Int, limit: Int, minutes: Int) {
        val (l1, l2) = peekLines(count, limit, minutes)
        line.text = l1; details.text = l2
        bar.fill = peekFill(count, limit)
        bar.fillColor = if (moodFor(count, limit) == Mood.ANGRY) Color.parseColor("#FF453A") else Color.WHITE
        bg.setStroke(0, Color.TRANSPARENT)
    }

    /** Limit-crossed content (spec §6): 2dp white border, full white bar; the caller sets the Eye-roll mood. */
    fun bindLimitCrossed(count: Int, limit: Int, minutes: Int) {
        val (l1, l2) = limitCrossedLines(count, limit, minutes)
        line.text = l1; details.text = l2
        bar.fill = 1f; bar.fillColor = Color.WHITE
        bg.setStroke((2 * dp).toInt(), Color.WHITE)
    }

    fun setMood(m: Mood, nowMs: Long) { if (m != mood) { mood = m; moodStart = nowMs } }

    fun tick(nowMs: Long) {
        val t = nowMs - moodStart
        eyes.pose = MoodMotion.eyes(mood, t)
        applyIsland(MoodMotion.island(mood, t))
    }

    /** No motion (P67): static eyes, card at rest, steady ring in Angry. */
    fun showStatic() {
        eyes.pose = EyePose.static(mood)
        applyIsland(IslandPose(glow = if (mood == Mood.ANGRY) PillView.STEADY_GLOW else 0f))
    }

    private fun applyIsland(i: IslandPose) {
        translationX = i.tx * dp; translationY = i.ty * dp
        scaleX = i.scaleX; scaleY = i.scaleY; rotation = i.rotation
        if (i.glow != glow) { glow = i.glow; invalidate() }
    }

    override fun draw(canvas: Canvas) {
        if (glow > 0f) {
            val r = 4 * dp
            glowRect.set(-r, -r, width + r, height + r)
            glowPaint.alpha = (glow * 255).toInt()
            canvas.drawRoundRect(glowRect, radius + r, radius + r, glowPaint)
        }
        super.draw(canvas)
    }

    private fun weight(w: Int) =
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, w, false) else Typeface.DEFAULT_BOLD
}
