package com.gongshui.timerrootassistant.glassmenu.content

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.view.animation.PathInterpolator
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.core.graphics.PathParser
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuItemRecord
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private object Metrics {
  const val MinimumWidth = 250f
  const val ContentInsetY = 10f
  const val PlateInsetX = 8f
  const val RowHeight = 42f
  const val SubtitleExtra = 16f
  const val SeparatorBlock = 21f
  const val SeparatorInset = 24f
  const val HeadingHeight = 30f
  const val CheckCenter = 28f
  const val LeadingWithCheck = 44f
  const val IconCenterWithCheck = 55f
  const val TextAfterIconWithCheck = 80f
  const val LeadingPlain = 28f
  const val IconCenterPlain = 40f
  const val TextAfterIconPlain = 64f
  const val TrailingInset = 24f
  const val TitleSize = 17f
  const val SubtitleSize = 13f
  const val IconSize = 19.5f
}
internal class GlassMenuContent(
  private val context: Context,
  private val density: Float,
  private val iconView: (Int) -> View?,
) {
  private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val iconMatrix = Matrix()
  private val iconPath = Path()
  private var reservesCheck = false
  private var iconElapsed = 0f
  private val iconStartTimes = HashMap<Int, Float>()
  private val iconEasing = PathInterpolator(.25f, .8f, .25f, 1f)

  fun advanceIconAnimation(seconds: Float): Boolean {
    iconElapsed += seconds
    return rows.any { row -> GlassIcons.isAnimated(row.item.icon) && iconElapsed < (iconStartTimes[row.index] ?: row.index * .08f) + .8f }
  }

  fun replayIcon(rowIndex: Int) {
    iconStartTimes[rowIndex] = iconElapsed
  }

  var rows: List<GlassRow> = emptyList()
    private set
  var width = 0f
    private set
  var height = 0f
    private set
  var dark = true

  fun setItems(items: List<GlassMenuItemRecord>, requestedWidth: Float?, maximumWidth: Float, fontFamily: String?) {
    val typeface = resolveTypeface(fontFamily)
    val fontScale = min(context.resources.configuration.fontScale, 1.35f)
    titlePaint.typeface = typeface
    subtitlePaint.typeface = typeface
    titlePaint.textSize = Metrics.TitleSize * density * fontScale * FontFit
    subtitlePaint.textSize = Metrics.SubtitleSize * density * fontScale * FontFit
    titlePaint.letterSpacing = TitleTracking
    subtitlePaint.letterSpacing = 0f
    reservesCheck = items.any { it.checked != null }
    val built = items.mapIndexed { index, item -> GlassRow(item, index) }

    var widest = Metrics.MinimumWidth * density
    for (row in built) {
      if (row.isSeparator) continue
      val paint = titlePaint
      val text = paint.measureText(row.item.title)
      val needed = leading(row.item) * density + text + Metrics.TrailingInset * density
      widest = max(widest, needed)
    }
    width = min(requestedWidth?.times(density) ?: ceil(widest), maximumWidth)

    var y = Metrics.ContentInsetY * density
    val rowScale = max(fontScale, 1f)
    for (row in built) {
      val rowHeight = when {
        row.isSeparator -> Metrics.SeparatorBlock
        row.isHeading -> Metrics.HeadingHeight * rowScale
        row.item.subtitle != null -> (Metrics.RowHeight + Metrics.SubtitleExtra) * rowScale
        else -> Metrics.RowHeight * rowScale
      } * density
      row.rect.set(Metrics.PlateInsetX * density, y, width - Metrics.PlateInsetX * density, y + rowHeight)
      y += rowHeight
      if (!row.isSeparator) {
        val available = width - leading(row.item) * density - Metrics.TrailingInset * density
        row.title = TextUtils.ellipsize(row.item.title, titlePaint, available, TextUtils.TruncateAt.END)
        row.subtitle = row.item.subtitle?.let { TextUtils.ellipsize(it, subtitlePaint, available, TextUtils.TruncateAt.END) }
      }
    }
    height = y + Metrics.ContentInsetY * density
    rows = built
  }

  private fun leading(item: GlassMenuItemRecord): Float = when {
    item.heading -> if (reservesCheck) Metrics.LeadingWithCheck else Metrics.LeadingPlain
    reservesCheck -> if (hasIcon(item)) Metrics.TextAfterIconWithCheck else Metrics.LeadingWithCheck
    else -> if (hasIcon(item)) Metrics.TextAfterIconPlain else Metrics.LeadingPlain
  }

  private fun hasIcon(item: GlassMenuItemRecord) = item.icon != null || item.iconPath != null || item.iconSlot != null

  private fun resolveTypeface(family: String?): Typeface {
    if (!family.isNullOrBlank()) return Typeface.create(family, Typeface.NORMAL)
    return runCatching { Typeface.createFromAsset(context.assets, "fonts/Inter-Regular.ttf") }
      .getOrDefault(Typeface.DEFAULT)
  }

  fun rowAt(x: Float, y: Float): GlassRow? =
    rows.firstOrNull { it.selectable && y >= it.rect.top && y < it.rect.bottom && x >= 0f && x <= width }

  fun nearestRow(x: Float, y: Float, slack: Float): GlassRow? {
    if (x < -slack || x > width + slack || y < -slack || y > height + slack) return null
    var best: GlassRow? = null
    var distance = Float.MAX_VALUE
    for (row in rows) {
      if (!row.selectable) continue
      val gap = when {
        y < row.rect.top -> row.rect.top - y
        y > row.rect.bottom -> y - row.rect.bottom
        else -> 0f
      }
      if (gap < distance) {
        distance = gap
        best = row
      }
    }
    return best
  }

  fun drawPlate(canvas: Canvas, plate: RectF, alpha: Float, lightX: Float, strength: Float, shine: Float) {
    if (alpha <= .001f) return
    val base = if (dark) PlateDark else PlateLight
    val edge = (base * alpha * strength).coerceIn(0f, 1f)
    val center = ((base + (if (dark) PlateShine else 0f) * shine) * alpha * strength).coerceIn(0f, 1f)
    val tone = if (dark) 235 else 60
    fun shade(opacity: Float) = Color.argb((opacity * 255f).toInt(), tone, tone, if (dark) 245 else 67)
    val radius = plate.height() / 2f
    fillPaint.color = Color.BLACK
    fillPaint.shader = RadialGradient(
      lightX.coerceIn(plate.left, plate.right), plate.centerY(), plate.width() * .62f,
      shade(center), shade(edge), Shader.TileMode.CLAMP,
    )
    canvas.drawRoundRect(plate, radius, radius, fillPaint)
    fillPaint.shader = null
  }

  fun draw(canvas: Canvas, scroll: Float) {
    val foreground = if (dark) Color.argb(245, 255, 255, 255) else Color.argb(235, 0, 0, 0)
    val muted = if (dark) Color.argb(153, 235, 235, 245) else Color.argb(153, 60, 60, 67)
    val destructive = if (dark) Color.rgb(255, 82, 84) else Color.rgb(220, 30, 48)
    canvas.save()
    canvas.translate(0f, -scroll)
    for (row in rows) {
      if (row.isSeparator) {
        fillPaint.color = if (dark) Color.argb(17, 255, 255, 255) else Color.argb(26, 0, 0, 0)
        val y = row.rect.centerY()
        val half = density / 2f
        canvas.drawRect(Metrics.SeparatorInset * density, y - half, width - Metrics.SeparatorInset * density, y + half, fillPaint)
        continue
      }
      val alpha = if (row.item.disabled) .38f else 1f
      val base = if (row.item.destructive) destructive else foreground
      val color = withAlpha(base, alpha)
      val left = leading(row.item) * density
      if (row.isHeading) {
        subtitlePaint.color = muted
        val baseline = row.rect.bottom - 8f * density
        canvas.drawText(row.title, 0, row.title.length, left, baseline, subtitlePaint)
        continue
      }
      val centerY = row.rect.centerY()
      if (row.item.checked == true) {
        drawIcon(canvas, "check", null, Metrics.CheckCenter * density, centerY, 13.5f, color, IconStrokeWidth)
      }
      if (hasIcon(row.item)) {
        val center = (if (reservesCheck) Metrics.IconCenterWithCheck else Metrics.IconCenterPlain) * density
        val slot = row.item.iconSlot
        if (slot != null) {
          drawIconView(canvas, slot, center, centerY, alpha)
        } else {
          if (GlassIcons.isAnimated(row.item.icon)) {
            drawAnimatedIcon(canvas, row.item.icon!!, center, centerY, Metrics.IconSize, color, row.index)
          } else {
            drawIcon(canvas, row.item.icon, row.item.iconPath, center, centerY, Metrics.IconSize, color, IconStrokeWidth)
          }
        }
      }
      titlePaint.color = color
      val metrics = titlePaint.fontMetrics
      val subtitle = row.subtitle
      if (subtitle == null) {
        val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(row.title, 0, row.title.length, left, baseline, titlePaint)
      } else {
        canvas.drawText(row.title, 0, row.title.length, left, centerY - 2f * density, titlePaint)
        subtitlePaint.color = withAlpha(muted, alpha)
        canvas.drawText(subtitle, 0, subtitle.length, left, centerY + 16f * density, subtitlePaint)
      }
    }
    canvas.restore()
  }

  private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb((Color.alpha(color) * alpha).toInt(), Color.red(color), Color.green(color), Color.blue(color))

  private fun drawIconView(canvas: Canvas, slot: Int, centerX: Float, centerY: Float, alpha: Float) {
    val view = iconView(slot) ?: return
    if (view.width == 0 || view.height == 0) return
    val save = if (alpha < 1f) {
      canvas.saveLayerAlpha(
        centerX - view.width / 2f, centerY - view.height / 2f,
        centerX + view.width / 2f, centerY + view.height / 2f, (alpha * 255f).toInt(),
      )
    } else canvas.save()
    canvas.translate(centerX - view.width / 2f, centerY - view.height / 2f)
    view.draw(canvas)
    canvas.restoreToCount(save)
  }

  private fun drawAnimatedIcon(
    canvas: Canvas, name: String, centerX: Float, centerY: Float,
    size: Float, color: Int, rowIndex: Int,
  ) {
    val start = iconStartTimes[rowIndex] ?: rowIndex * .08f
    val age = iconElapsed - start
    val pixels = size * density
    val scale = pixels / 24f
    iconMatrix.setScale(scale, scale)
    iconMatrix.postTranslate(centerX - pixels / 2f, centerY - pixels / 2f)
    for (element in GlassIcons.animatedStrokes(name)) {
      if (element.dot) {
        val dotAge = age - .3f
        if (dotAge < 0f) continue
        val alpha = ((dotAge / .35f).coerceIn(0f, 1f) * 255f).toInt()
        if (alpha == 0) continue
        element.path.transform(iconMatrix, iconPath)
        strokePaint.color = color
        strokePaint.alpha = alpha
        strokePaint.strokeWidth = IconStrokeWidth * density
        canvas.drawPath(iconPath, strokePaint)
        strokePaint.alpha = 255
      } else {
        val raw = ((age - .032f) / (.8f - .032f)).coerceIn(0f, 1f)
        if (raw <= 0f) continue
        val progress = iconEasing.getInterpolation(raw)
        val transformed = Path()
        element.path.transform(iconMatrix, transformed)
        val measure = PathMeasure(transformed, false)
        val total = measure.length
        if (total <= 0f) continue
        val visible = total * progress
        val segment = Path()
        measure.getSegment(0f, visible.coerceAtMost(total), segment, true)
        strokePaint.color = color
        strokePaint.strokeWidth = 1.4f * density
        canvas.drawPath(segment, strokePaint)
      }
    }
  }

  private fun drawIcon(
    canvas: Canvas, name: String?, customPath: String?, centerX: Float, centerY: Float,
    size: Float, color: Int, weight: Float,
  ) {
    val pixels = size * density
    val scale = pixels / 24f
    iconMatrix.setScale(scale, scale)
    iconMatrix.postTranslate(centerX - pixels / 2f, centerY - pixels / 2f)
    iconPath.reset()
    if (customPath != null) {
      val parsed = runCatching { PathParser.createPathFromPathData(customPath) }.getOrNull() ?: return
      parsed.transform(iconMatrix, iconPath)
      fillPaint.color = color
      canvas.drawPath(iconPath, fillPaint)
      return
    }
    val shape = GlassIcons.path(name ?: return) ?: return
    shape.transform(iconMatrix, iconPath)
    strokePaint.color = color
    strokePaint.strokeWidth = IconStrokeWidth * density
    canvas.drawPath(iconPath, strokePaint)
  }

  private companion object {
    const val IconStrokeWidth = 1.65f
    const val FontFit = .978f
    const val TitleTracking = -.012f
    const val PlateDark = .155f
    const val PlateShine = .03f
    const val PlateLight = .09f
  }
}
