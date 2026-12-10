package com.gongshui.timerrootassistant.glassmenu.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import com.gongshui.timerrootassistant.glassmenu.GlassMenuAndroidView
import com.gongshui.timerrootassistant.glassmenu.content.GlassMenuContent
import com.gongshui.timerrootassistant.glassmenu.content.GlassRow
import com.gongshui.timerrootassistant.glassmenu.motion.GlassJelly
import com.gongshui.timerrootassistant.glassmenu.motion.GlassMorphTuning
import com.gongshui.timerrootassistant.glassmenu.motion.GlassMotion
import com.gongshui.timerrootassistant.glassmenu.motion.GlassSpring
import com.gongshui.timerrootassistant.glassmenu.motion.GlassSpringSpec
import com.gongshui.timerrootassistant.glassmenu.render.GlassSurfaceState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal class GlassMenuSession(
  private val overlay: GlassMenuOverlay,
  val anchor: GlassMenuAndroidView,
  private val density: Float,
  private val supportsGlass: Boolean,
  through: RectF?,
  windowWidth: Int,
  windowHeight: Int,
  insets: Rect,
) {
  private val motion = GlassMotion()
  private val content = GlassMenuContent(overlay.context, density) { slot -> anchor.iconView(slot) }
  private val target = RectF()
  private val source = RectF()
  private val throughRect = RectF()
  private val state = GlassSurfaceState()
  private val rowsNode: RenderNode? = if (supportsGlass) RenderNode("GlassMenu.rows") else null
  private var rowsDirty = true
  private val shown = RectF()
  private val captureBounds = RectF()
  private var lockedFieldStep = 0f

  private val plateTop = GlassSpring(.25f, 8f)
  private val plateHeight = GlassSpring(.25f, 8f)
  private val plateAlpha = GlassSpring(.004f, .05f)
  private val jelly = GlassJelly()
  private val plateRect = RectF()
  private val plateNode: RenderNode? = if (supportsGlass) RenderNode("GlassMenu.plate") else null
  private var plateVisible = false
  private var activeRow: GlassRow? = null

  private var scroll = 0f
  private var maximumScroll = 0f
  private var touchStartX = 0f
  private var touchStartY = 0f
  private var touchStartScroll = 0f
  private var scrolling = false
  private var touchInside = false
  private var animating = true
  private var dismissOnUp = false
  private var touchMoved = false
  private var scrubSelectionMode = false
  private val availableWidth: Float
  private val maximumHeight: Float
  private val opensAbove: Boolean
  private val opensFromRight: Boolean

  var expanded = true
    private set
  val needsFrame: Boolean
    get() = animating || !plateAlpha.isSettled || !plateTop.isSettled || !plateHeight.isSettled ||
      !jelly.isSettled

  init {
    val margin = 16f * density
    availableWidth = windowWidth - margin * 2f
    content.dark = anchor.isDark()
    content.setItems(anchor.items, anchor.menuWidth, availableWidth, anchor.fontFamily)
    overlay.anchorRect(anchor, source)
    throughRect.set(through ?: source)

    val top = insets.top.toFloat()
    val bottom = windowHeight - insets.bottom.toFloat()
    maximumHeight = if (anchor.openDirection == "down") {
      (bottom - source.top - margin).coerceAtLeast(1f * density)
    } else {
      bottom - top - margin
    }
    val height = min(content.height, maximumHeight)
    maximumScroll = max(content.height - height, 0f)
    val width = content.width
    val alignment = anchor.alignment
    opensFromRight = alignment == "end" || alignment == "auto" && throughRect.centerX() > windowWidth / 2f
    val left = when {
      alignment == "center" -> throughRect.centerX() - width / 2f
      opensFromRight -> source.right - width
      else -> source.left
    }.coerceIn(margin, max(windowWidth - width - margin, margin))
    val roomBelow = bottom - source.top
    val roomAbove = source.bottom - top
    opensAbove = anchor.openDirection != "down" && roomBelow < height && roomAbove > roomBelow
    val menuTop = (if (opensAbove) source.bottom - height else source.top)
      .coerceIn(top, max(bottom - height, top))
    target.set(left, menuTop, left + width, menuTop + height)
    updateCaptureBounds()

    motion.initialize(
      source, target, CornerRadius * density, density, throughRect, anchor.followsPress,
      GlassMorphTuning(anchor.triggerConfig.shrink, anchor.triggerConfig.absorb))
    motion.retarget(true)
    plateAlpha.reset(0f)
    plateTop.reset(0f)
    plateHeight.reset(0f)
  }

  fun refreshItems() {
    if (!expanded) return
    content.setItems(anchor.items, anchor.menuWidth, availableWidth, anchor.fontFamily)
    val height = min(content.height, maximumHeight)
    maximumScroll = max(content.height - height, 0f)
    scroll = min(scroll, maximumScroll)
    activeRow = null
    plateVisible = false
    plateAlpha.reset(0f)
    rowsDirty = true
    if (height != target.height() || content.width != target.width()) {
      val left = if (opensFromRight) target.right - content.width else target.left
      val top = if (opensAbove) target.bottom - height else target.top
      target.set(left, top, left + content.width, top + height)
      updateCaptureBounds()
      motion.updateTarget(target, CornerRadius * density)
      animating = true
    }
    overlay.requestFrame()
    overlay.invalidate()
  }

  fun reopen() {
    // A rapid close/open reverses the morph on the same session. Re-record the
    // text RenderNode so stale/evicted GPU content cannot leave an empty menu.
    rowsDirty = true
    plateVisible = false
    activeRow = null
    expanded = true
    animating = true
    motion.retarget(true)
    overlay.invalidate()
    overlay.requestFrame()
  }

  fun close() {
    expanded = false
    animating = true
    plateVisible = false
    plateAlpha.target(0f, PlateFade)
    jelly.release()
    overlay.anchorRect(anchor, source)
    motion.updateSource(source, if (throughRect.isEmpty) source else throughRect)
    motion.retarget(false)
  }

  fun tick(seconds: Float): Boolean {
    val settled = if (animating) motion.advanceBy(seconds) else true
    if (settled) animating = false
    plateTop.advance(seconds)
    plateHeight.advance(seconds)
    plateAlpha.advance(seconds)
    jelly.advance(seconds)
    return settled && !expanded
  }

  private fun updateCaptureBounds() {
    captureBounds.set(source)
    captureBounds.union(target)
    captureBounds.inset(-CaptureMargin * density, -CaptureMargin * density)
    lockedFieldStep = max(
      NeckSigma * density / FieldCellsPerSigma,
      max(captureBounds.width(), captureBounds.height()) / FieldCells,
    )
  }

  private fun liveBounds(out: RectF) {
    out.set(motion.frame.bounds)
    jelly.deformMenu(out, if (opensFromRight) -1f else 1f, if (opensAbove) -1f else 1f, density, anchor.config.jelly)
  }

  fun draw(canvas: Canvas, backdrop: RenderNode, limits: Rect) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val frame = motion.frame
    liveBounds(shown)
    state.incoming.set(shown)
    state.captureBounds.set(captureBounds)
    state.lockedFieldStep = lockedFieldStep
    state.radiusX = frame.radiusX
    state.radiusY = frame.radiusY
    state.hasSource = anchor.glass
    state.source.set(frame.sourceLobe)
    val swell = anchor.jelly.swell(anchor.height.toFloat(), density, anchor.triggerConfig.jelly) - 1f
    state.source.inset(-state.source.width() * swell / 2f, -state.source.height() * swell / 2f)
    state.sourceRadius = min(state.source.width(), state.source.height()) / 2f
    state.smoothing = frame.smoothing
    state.lensHeight = frame.lensHeight
    state.lensAmount = frame.lensAmount
    state.materialProgress = frame.contentProgress
    state.surfaceOpacity = if (anchor.glass) 1f else frame.contentProgress
    state.dark = content.dark
    state.config = anchor.config
    state.trigger = anchor.triggerConfig
    applyLight(frame.contentProgress)
    val renderer = anchor.renderer(density)
    renderer.prepare(state)
    renderer.drawGlass(canvas, backdrop, state, limits)

    // The text RenderNode is cached, so explicitly refresh it while the morph
    // is moving; this lets the four row icons animate independently in sync
    // with the glass expansion without introducing another frame scheduler.
    content.iconAnimationProgress = frame.contentProgress.coerceIn(0f, 1f)
    if (animating) rowsDirty = true
    val rows = recordRows() ?: return
    val width = target.width()
    val height = target.height()
    val zoom = frame.contentZoom
    rows.setPivotX(0f)
    rows.setPivotY(0f)
    // Keep glyphs proportional throughout the morph: independent X/Y scaling
    // visibly squashes menu typography when a round trigger becomes a tall plate.
    val uniformScale = min(shown.width() / width, shown.height() / height) * zoom
    rows.setScaleX(uniformScale)
    rows.setScaleY(uniformScale)
    rows.setTranslationX(shown.centerX() - width * uniformScale * .5f)
    rows.setTranslationY(shown.centerY() - height * uniformScale * .5f)
    rows.setAlpha(frame.rowsOpacity)
    // Keep menu typography crisp on OEM GPU pipelines. The glass plate and
    // liquid morph remain animated; blurring the text RenderNode caused sporadic
    // glyph disappearance on some devices while the animation itself continued.
    rows.setRenderEffect(null)

    val trigger = anchor.recordContent()
    val lobe = state.source
    val sourceZoom = frame.sourceZoom
    val triggerWidth = max(anchor.width, 1)
    val triggerHeight = max(anchor.height, 1)
    trigger.setPivotX(triggerWidth / 2f)
    trigger.setPivotY(triggerHeight / 2f)
    trigger.setScaleX(lobe.width() / triggerWidth * sourceZoom)
    trigger.setScaleY(lobe.height() / triggerHeight * sourceZoom)
    trigger.setTranslationX(lobe.centerX() - triggerWidth / 2f)
    trigger.setTranslationY(lobe.centerY() - triggerHeight / 2f)
    trigger.setAlpha(frame.sourceOpacity)
    trigger.setRenderEffect(blur(frame.sourceBlur))

    val plate = recordPlate()
    if (plate != null) {
      plate.setPivotX(0f)
      plate.setPivotY(0f)
      plate.setScaleX(rows.scaleX)
      plate.setScaleY(rows.scaleY)
      plate.setTranslationX(rows.translationX)
      plate.setTranslationY(rows.translationY)
      plate.setAlpha(frame.rowsOpacity)
    }
    val morphBlur = anchor.config.morphBlur
    renderer.drawForeground(canvas, state, animating, frame.portalBlur * morphBlur) { recording ->
      if (anchor.glass && frame.sourceOpacity > .001f) recording.drawRenderNode(trigger)
      if (frame.rowsOpacity > .001f) {
        if (plate != null) recording.drawRenderNode(plate)
        recording.drawRenderNode(rows)
      }
    }
    if (!anchor.glass && frame.sourceOpacity > .001f) canvas.drawRenderNode(trigger)
  }

  private fun blur(radius: Float): RenderEffect? =
    if (radius > .01f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL) else null

  private fun applyLight(progress: Float) {
    val shine = anchor.config.shine
    val glow = jelly.glowValue * shine * progress
    if (glow > anchor.jelly.glowValue * (1f - progress)) {
      state.pressX = jelly.lightPositionX
      state.pressY = jelly.lightPositionY
      state.pressRadius = MenuLightRadius * density
      state.poolGain = MenuPool * glow
      state.pressLift = MenuLift * glow
      state.rimLift = MenuRimLift * glow
    } else {
      anchor.applyLight(state, source, 1f - progress)
    }
  }

  private fun recordRows(): RenderNode? {
    val node = rowsNode ?: return null
    val width = target.width().toInt()
    val height = target.height().toInt()
    if (rowsDirty || !node.hasDisplayList()) {
      node.setPosition(0, 0, width, height)
      val recording = node.beginRecording(width, height)
      try {
        content.draw(recording, scroll)
      } finally {
        node.endRecording()
      }
      rowsDirty = false
    }
    return node
  }

  private fun recordPlate(): RenderNode? {
    val node = plateNode ?: return null
    if (plateAlpha.value <= .001f) return null
    val width = target.width().toInt()
    val height = target.height().toInt()
    node.setPosition(0, 0, width, height)
    val recording = node.beginRecording(width, height)
    updatePlateRect()
    content.drawPlate(
      recording, plateRect, plateAlpha.value, jelly.lightPositionX - target.left,
      anchor.config.highlightOpacity, anchor.config.shine,
    )
    node.endRecording()
    return node
  }

  private fun updatePlateRect() {
    val top = plateTop.value - scroll
    plateRect.set(PlateInset * density, top, target.width() - PlateInset * density, top + plateHeight.value)
  }

  fun drawFallback(canvas: Canvas) {
    val frame = motion.frame
    liveBounds(shown)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (content.dark) Color.rgb(30, 30, 32) else Color.rgb(245, 245, 247)
      alpha = (255 * frame.contentProgress).toInt()
    }
    val radius = min(frame.radiusX, frame.radiusY)
    canvas.drawRoundRect(shown, radius, radius, paint)
    val save = canvas.saveLayerAlpha(shown, (255 * frame.contentProgress).toInt())
    canvas.clipRect(shown)
    val uniformScale = min(shown.width() / target.width(), shown.height() / target.height())
    canvas.translate(
      shown.centerX() - target.width() * uniformScale * .5f,
      shown.centerY() - target.height() * uniformScale * .5f,
    )
    canvas.scale(uniformScale, uniformScale)
    updatePlateRect()
    content.iconAnimationProgress = frame.contentProgress.coerceIn(0f, 1f)
    content.drawPlate(canvas, plateRect, plateAlpha.value, plateRect.centerX(), anchor.config.highlightOpacity, 0f)
    content.draw(canvas, scroll)
    canvas.restoreToCount(save)
  }

  fun beginScrub(x: Float, y: Float) {
    touchInside = true
    dismissOnUp = false
    touchMoved = false
    scrubSelectionMode = true
    touchStartX = x
    touchStartY = y
    touchStartScroll = scroll
    scrolling = false
    highlight(rowFor(x, y), immediate = true)
  }

  fun onTouch(event: MotionEvent) {
    val x = event.x
    val y = event.y
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        touchInside = target.contains(x, y)
        dismissOnUp = !touchInside
        touchMoved = false
        scrubSelectionMode = false
        touchStartX = x
        touchStartY = y
        touchStartScroll = scroll
        scrolling = false
        if (touchInside) {
          jelly.down(x, y)
          highlight(rowFor(x, y), immediate = true)
        }
      }
      MotionEvent.ACTION_MOVE -> {
        val moved = abs(x - touchStartX) > 10f * density || abs(y - touchStartY) > 10f * density
        if (moved) {
          touchMoved = true
          dismissOnUp = false
        }
        if (!touchInside) return
        dismissOnUp = false
        val dy = y - touchStartY
        if (!scrubSelectionMode && maximumScroll > 0f && (scrolling || abs(dy) > 10f * density)) {
          if (!scrolling) {
            highlight(null, immediate = false)
            jelly.releaseDrag()
          }
          scrolling = true
          scroll = (touchStartScroll - dy).coerceIn(0f, maximumScroll)
          rowsDirty = true
          overlay.invalidate()
          return
        }
        jelly.move(x, y)
        highlight(rowFor(x, y), immediate = false)
      }
      MotionEvent.ACTION_UP -> {
        jelly.release()
        val row = if (scrubSelectionMode) rowFor(x, y)
          else content.rowAt(x - target.left, y - target.top + scroll)
        val wasScrubbing = scrubSelectionMode
        scrubSelectionMode = false
        when {
          dismissOnUp && !touchMoved -> overlay.requestClose()
          row != null && !scrolling && (wasScrubbing && touchMoved || !wasScrubbing && touchInside) -> select(row.index)
          else -> highlight(null, immediate = false)
        }
      }
      MotionEvent.ACTION_CANCEL -> {
        jelly.release()
        scrubSelectionMode = false
        highlight(null, immediate = false)
      }
    }
  }

  private fun rowFor(x: Float, y: Float): GlassRow? =
    content.nearestRow(x - target.left, y - target.top + scroll, ScrubSlack * density)

  private fun highlight(row: GlassRow?, immediate: Boolean) {
    if (row === activeRow) return
    val hadRow = activeRow != null
    activeRow = row
    if (row == null) {
      plateVisible = false
      plateAlpha.target(0f, PlateFade)
    } else {
      if (!plateVisible && !hadRow) {
        plateTop.reset(row.rect.top)
        plateHeight.reset(row.rect.height())
      } else {
        plateTop.target(row.rect.top, PlateSlide)
        plateHeight.target(row.rect.height(), PlateSlide)
        overlay.hapticTick()
      }
      plateVisible = true
      if (immediate) plateAlpha.reset(1f) else plateAlpha.target(1f, PlateFade)
    }
  }

  fun select(index: Int) {
    val row = content.rows.firstOrNull { it.index == index }?.takeIf { it.selectable } ?: return
    anchor.notifySelect(row.item, row.index)
    if (row.item.keepOpen) {
      highlight(null, immediate = false)
    } else {
      overlay.requestClose()
    }
  }

  fun rowIndexAt(x: Float, y: Float): Int = content.rowAt(x - target.left, y - target.top + scroll)?.index ?: -1

  fun accessibleRows(): List<GlassRow> = if (expanded) content.rows.filter { !it.isSeparator } else emptyList()

  fun screenRect(row: GlassRow?): Rect {
    val rect = row?.rect ?: return Rect(0, 0, 1, 1)
    return Rect(
      (target.left + rect.left).toInt(), (target.top + rect.top - scroll).toInt(),
      (target.left + rect.right).toInt(), (target.top + rect.bottom - scroll).toInt(),
    )
  }

  fun release() {
    rowsNode?.discardDisplayList()
    plateNode?.discardDisplayList()
  }

  private companion object {
    const val CornerRadius = 34f
    const val PlateInset = 8f
    const val ScrubSlack = 24f
    const val CaptureMargin = 48f
    const val MinimumRowsScale = .25f
    const val NeckSigma = 20f
    const val FieldCellsPerSigma = 4f
    const val FieldCells = 64f
    const val MenuLightRadius = 80f
    const val MenuLift = .018f
    const val MenuPool = .03f
    const val MenuRimLift = .12f
    val PlateSlide = GlassSpringSpec(.85f, .13f)
    val PlateFade = GlassSpringSpec(1f, .14f)
  }
}
