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
) {
    companion object {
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

    override fun onDraw(c: Canvas) {
        val p = pose
        c.save()
        c.scale(width / VB_W, height / VB_H)
        c.drawOval(eyeL, white); c.drawOval(eyeR, white)
        pupil(c, 24f, p); pupil(c, 56f, p)
        lid(c, clipL, 24f, 8f, p.lidL, p.lidRotL); lid(c, clipR, 56f, 40f, p.lidR, p.lidRotR)
        browStroke(c, browLPath, 24f, p.browLY, p.browLRot, p.browFlat); browStroke(c, browRPath, 56f, p.browRY, p.browRRot, p.browFlat)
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

    /** Static pose (preview, reduced motion): the mood's most expressive moment, no island motion (P61). */
    fun show(n: Int, m: Mood) {
        count.text = n.toString(); mood = m
        eyes.pose = EyePose.static(m)
        setIsland(IslandPose())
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
        private val GLOW_RED = Color.parseColor("#FF3B30")
    }
}
