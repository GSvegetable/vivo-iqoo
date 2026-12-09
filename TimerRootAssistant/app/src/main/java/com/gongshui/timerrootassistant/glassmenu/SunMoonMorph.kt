package com.gongshui.timerrootassistant.glassmenu

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Port of the supplied sun-moon SVG morph.
 * Progress 0 = sun, progress 1 = crescent moon.
 */
internal object SunMoonMorph {
  private const val D = 0.017453292519943295f
  private data class Star(val x: Float, val y: Float, val arm: Float, val base: Float)

  private val stars = listOf(
    Star(36f, 13f, 2.4f, 45f),
    Star(40f, 22.5f, 1.6f, 0f),
    Star(31f, 7.5f, 1.5f, 0f),
  )

  fun draw(canvas: Canvas, width: Float, height: Float, rawProgress: Float, color: Int) {
    val s = rawProgress.coerceIn(0f, 1f)
    val scale = min(width, height) / 48f
    val left = (width - 48f * scale) / 2f
    val top = (height - 48f * scale) / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.color = color
      style = Paint.Style.STROKE
      strokeWidth = 1.72f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    val save = canvas.save()
    canvas.translate(left, top)
    canvas.scale(scale, scale)
    // The crescent and its decorative stars are optically weighted to the upper-right
    // in the source coordinate space. Shift the complete morph group as it becomes a moon.
    canvas.translate(-4.5f * s, -1f * s)

    val radius = lerp(7f, 10.5f, seg(s, .25f, .75f))
    val moonShift = seg(s, .25f, .9f)
    val mx = lerp(24f, 28.5f, moonShift)
    val my = lerp(24f, 25f, moonShift)
    val k = seg(s, .3f, .95f)
    val distance = lerp(30f, 7f, k)
    val angle = lerp(-100f, -45f, k) * D

    canvas.drawPath(makeBody(mx, my, radius, distance, 9f, angle), paint)

    val rayRotation = 90f * seg(s, 0f, .6f) * D
    val cr = cos(rayRotation)
    val sr = sin(rayRotation)
    for (i in 0 until 8) {
      val rayProgress = 1f - seg(s, i * .03f, .3f + i * .03f)
      if (rayProgress < .04f) continue
      val a = i * 45f * D
      val c = cos(a)
      val sn = sin(a)
      val r1 = radius + 4f
      val r2 = r1 + 4.5f * rayProgress
      val x1 = mx + c * r1
      val y1 = my + sn * r1
      val x2 = mx + c * r2
      val y2 = my + sn * r2
      paint.alpha = 255
      canvas.drawLine(
        mx + (x1 - mx) * cr - (y1 - my) * sr,
        my + (x1 - mx) * sr + (y1 - my) * cr,
        mx + (x2 - mx) * cr - (y2 - my) * sr,
        my + (x2 - mx) * sr + (y2 - my) * cr,
        paint,
      )
    }

    stars.forEachIndexed { index, star ->
      val t = seg(s, .72f + index * .07f, min(1f, .94f + index * .03f))
      if (t < .04f) return@forEachIndexed
      val arm = star.arm * t
      val rotation = (star.base + 90f * (1f - t)) * D
      val c = cos(rotation)
      val sn = sin(rotation)
      fun point(x: Float, y: Float): Pair<Float, Float> {
        val dx = x - star.x
        val dy = y - star.y
        return Pair(star.x + dx * c - dy * sn, star.y + dx * sn + dy * c)
      }
      val h1 = point(star.x - arm, star.y)
      val h2 = point(star.x + arm, star.y)
      val v1 = point(star.x, star.y - arm)
      val v2 = point(star.x, star.y + arm)
      canvas.drawLine(h1.first, h1.second, h2.first, h2.second, paint)
      canvas.drawLine(v1.first, v1.second, v2.first, v2.second, paint)
    }
    paint.alpha = 255
    canvas.restoreToCount(save)
  }

  private fun makeBody(mx: Float, my: Float, radius: Float, d: Float, r: Float, angle: Float): Path {
    val path = Path()
    if (d >= radius + r || d <= kotlin.math.abs(radius - r)) {
      path.addCircle(mx, my, radius, Path.Direction.CW)
      return path
    }

    val a = (radius * radius - r * r + d * d) / (2f * d)
    val h = sqrt(max(0f, radius * radius - a * a))
    val beta = atan2(h, a)
    val gamma = atan2(h, d - a)
    val cx = mx + d * cos(angle)
    val cy = my + d * sin(angle)
    val lenM = (2f * PI.toFloat() - 2f * beta) * radius
    val lenC = 2f * gamma * r
    val corner = min(2.6f, min(lenC * .4f, lenM * .4f))
    val dm = corner / radius
    val dc = corner / r

    fun pm(theta: Float) = Pair(mx + radius * cos(theta), my + radius * sin(theta))
    fun pc(theta: Float) = Pair(cx + r * cos(theta), cy + r * sin(theta))

    val th1 = angle + beta
    val th2 = angle - beta + 2f * PI.toFloat()
    val ph2 = angle + PI.toFloat() + gamma
    val ph1 = angle + PI.toFloat() - gamma
    val p1 = pm(th1)
    val p2 = pm(th2)
    val mStart = pm(th1 + dm)
    val mEnd = pm(th2 - dm)
    val cStart = pc(ph2 - dc)
    val cEnd = pc(ph1 + dc)

    path.moveTo(mStart.first, mStart.second)
    path.arcTo(
      RectF(mx - radius, my - radius, mx + radius, my + radius),
      (th1 + dm) / D,
      (2f * PI.toFloat() - 2f * beta - 2f * dm) / D,
      false,
    )
    path.quadTo(p2.first, p2.second, cStart.first, cStart.second)
    path.arcTo(
      RectF(cx - r, cy - r, cx + r, cy + r),
      (ph2 - dc) / D,
      -(2f * gamma - 2f * dc) / D,
      false,
    )
    path.quadTo(p1.first, p1.second, mStart.first, mStart.second)
    path.close()
    return path
  }

  private fun ease(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return if (t < .5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f
  }

  private fun seg(value: Float, start: Float, end: Float): Float =
    ease(((value - start) / (end - start)).coerceIn(0f, 1f))

  private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
}
