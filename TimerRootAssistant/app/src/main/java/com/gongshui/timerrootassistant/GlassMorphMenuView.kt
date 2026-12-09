package com.gongshui.timerrootassistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import kotlin.math.max
import kotlin.math.min

/**
 * Native AGSL liquid-glass menu adapted for GsRoot's Compose toolbar.
 * The backdrop is sampled from the live window, then refracted and rim-lit
 * inside a continuously blended trigger/menu SDF.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class GlassMorphMenuView(context: Context) : View(context), Choreographer.FrameCallback {
    private val density = resources.displayMetrics.density
    private val trigger = RectF()
    private val menu = RectF()
    private val live = RectF()
    private val clipPath = Path()
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 15f * density
        color = Color.WHITE
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.7f * density
        strokeCap = Paint.Cap.ROUND
    }
    private var backdrop: Bitmap? = null
    private var shader: RuntimeShader? = null
    private var bitmapShader: BitmapShader? = null
    private var expanded = false
    private var capturingBackdrop = false
    private var dark = true
    private var progress = 0f
    private var velocity = 0f
    private var lastFrame = 0L
    private var onSelect: ((Int) -> Unit)? = null
    private var onDismiss: (() -> Unit)? = null
    private var labels = listOf("无线调试与 Shizuku", "检测设备信息", "检查 Root 通道", "分享诊断报告")
    private val rowHeight get() = 48f * density
    private val menuWidth get() = 264f * density
    private val menuHeight get() = rowHeight * labels.size + 18f * density

    init {
        setWillNotDraw(false)
        isClickable = true
        if (Build.VERSION.SDK_INT >= 33) {
            shader = RuntimeShader(GLASS_SHADER)
            glassPaint.shader = shader
        }
    }

    fun configure(anchor: RectF, open: Boolean, isDark: Boolean, dismiss: () -> Unit, select: (Int) -> Unit) {
        trigger.set(anchor)
        dark = isDark
        textPaint.color = if (dark) Color.WHITE else Color.rgb(28, 28, 30)
        iconPaint.color = textPaint.color
        onSelect = select
        onDismiss = dismiss
        val left = (trigger.right - menuWidth).coerceIn(12f * density, max(width - menuWidth - 12f * density, 12f * density))
        val top = trigger.top
        menu.set(left, top, left + menuWidth, top + trigger.height() + menuHeight)
        if (open != expanded) {
            expanded = open
            if (open) {
                progress = 0f
                velocity = 0f
                lastFrame = 0L
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        invalidate()
    }

    override fun doFrame(frameTimeNanos: Long) {
        val dt = if (lastFrame == 0L) 1f / 60f else ((frameTimeNanos - lastFrame) / 1e9f).coerceIn(0f, .032f)
        lastFrame = frameTimeNanos
        val target = if (expanded) 1f else 0f
        val acceleration = (target - progress) * 190f - velocity * 24f
        velocity += acceleration * dt
        progress = (progress + velocity * dt).coerceIn(0f, 1f)
        invalidate()
        if (kotlin.math.abs(target - progress) > .002f || kotlin.math.abs(velocity) > .01f) {
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            progress = target
            velocity = 0f
            invalidate()
        }
    }

    override fun draw(canvas: Canvas) {
        if (capturingBackdrop) return
        super.draw(canvas)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0 || progress <= .001f) return
        captureBackdrop()
        val p = shader ?: return
        val source = bitmapShader ?: return
        val t = progress
        val left = trigger.right - menuWidth
        val target = RectF(left, trigger.top, left + menuWidth, trigger.top + trigger.height() + menuHeight)
        live.set(
            trigger.left + (target.left - trigger.left) * t,
            trigger.top + (target.top - trigger.top) * t,
            trigger.right + (target.right - trigger.right) * t,
            trigger.bottom + (target.bottom - trigger.bottom) * t
        )
        val triggerCx = trigger.centerX()
        val triggerCy = trigger.centerY()
        p.setInputShader("content", source)
        p.setFloatUniform("triggerRect", trigger.left, trigger.top, trigger.right, trigger.bottom)
        p.setFloatUniform("menuRect", live.left, live.top, live.right, live.bottom)
        p.setFloatUniform("triggerRadius", trigger.height() / 2f)
        p.setFloatUniform("menuRadius", min(28f * density, live.height() / 2f))
        p.setFloatUniform("blend", 14f * density * (1f - t) + 5f * density)
        p.setFloatUniform("refractionAmount", 13f * density)
        p.setFloatUniform("density", density)
        p.setFloatUniform("sampleStep", 2.6f * density)
        p.setFloatUniform("darkMode", if (dark) 1f else 0f)
        p.setFloatUniform("opacity", t)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glassPaint)

        if (t > .35f) {
            val alpha = ((t - .35f) / .65f * 255f).toInt().coerceIn(0, 255)
            val save = canvas.save()
            clipPath.reset()
            clipPath.addRoundRect(live, min(28f * density, live.height() / 2f), min(28f * density, live.height() / 2f), Path.Direction.CW)
            canvas.clipPath(clipPath)
            textPaint.alpha = alpha
            iconPaint.alpha = alpha
            labels.forEachIndexed { index, label ->
                val cy = live.top + trigger.height() + 9f * density + rowHeight * (index + .5f)
                canvas.drawText(label, live.left + 56f * density, cy + 5f * density, textPaint)
                drawMenuIcon(canvas, index, live.left + 29f * density, cy)
                if (index < labels.lastIndex) {
                    val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (dark) 0x26FFFFFF else 0x26000000
                        strokeWidth = density
                    }
                    canvas.drawLine(live.left + 54f * density, cy + rowHeight / 2f,
                        live.right - 15f * density, cy + rowHeight / 2f, divider)
                }
            }
            canvas.restoreToCount(save)
        }
    }

    private fun drawMenuIcon(canvas: Canvas, index: Int, cx: Float, cy: Float) {
        val s = 7f * density
        when (index) {
            0 -> { canvas.drawRoundRect(cx-s,cy-s,cx+s,cy+s,2f*density,2f*density,iconPaint); canvas.drawLine(cx-s,cy,cx+s,cy,iconPaint) }
            1 -> { canvas.drawCircle(cx,cy,s,iconPaint); canvas.drawLine(cx,cy-s*.55f,cx,cy+s*.55f,iconPaint) }
            2 -> { canvas.drawCircle(cx,cy,s,iconPaint); canvas.drawLine(cx-s*.5f,cy,cx+s*.5f,cy,iconPaint) }
            else -> { canvas.drawCircle(cx,cy,s,iconPaint); canvas.drawLine(cx-s*.5f,cy,cx+s*.5f,cy,iconPaint) }
        }
    }

    private fun captureBackdrop() {
        val root = rootView as? ViewGroup ?: return
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        if (backdrop == null || backdrop?.width != w || backdrop?.height != h) {
            backdrop?.recycle()
            backdrop = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bitmapShader = BitmapShader(backdrop!!, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        capturingBackdrop = true
        try {
            val c = Canvas(backdrop!!)
            val rootLocation = IntArray(2)
            val overlayLocation = IntArray(2)
            root.getLocationInWindow(rootLocation)
            getLocationInWindow(overlayLocation)
            c.translate(
                (rootLocation[0] - overlayLocation[0]).toFloat(),
                (rootLocation[1] - overlayLocation[1]).toFloat()
            )
            root.draw(c)
        } finally {
            capturingBackdrop = false
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!expanded || progress < .92f) return false
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            if (trigger.contains(event.x, event.y)) {
                expanded = false
                onDismiss?.invoke()
                Choreographer.getInstance().postFrameCallback(this)
            } else if (menu.contains(event.x, event.y)) {
                val row = ((event.y - menu.top - trigger.height() - 9f * density) / rowHeight).toInt()
                if (row in labels.indices) onSelect?.invoke(row)
            } else {
                expanded = false
                onDismiss?.invoke()
                Choreographer.getInstance().postFrameCallback(this)
            }
            return true
        }
        return true
    }

    fun dispose() {
        Choreographer.getInstance().removeFrameCallback(this)
        backdrop?.recycle()
        backdrop = null
        bitmapShader = null
    }

    private companion object {
        const val GLASS_SHADER = """
            uniform shader content;
            uniform float4 triggerRect;
            uniform float4 menuRect;
            uniform float triggerRadius;
            uniform float menuRadius;
            uniform float blend;
            uniform float refractionAmount;
            uniform float density;
            uniform float sampleStep;
            uniform float darkMode;
            uniform float opacity;

            float sdRoundRect(float2 p, float4 r, float radius) {
                float2 c = (r.xy + r.zw) * 0.5;
                float2 h = (r.zw - r.xy) * 0.5;
                float2 q = abs(p - c) - h + radius;
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
            }
            float smoothMin(float a, float b, float k) {
                float h = clamp(0.5 + 0.5 * (b-a) / k, 0.0, 1.0);
                return mix(b, a, h) - k*h*(1.0-h);
            }
            float field(float2 p) {
                float a = sdRoundRect(p, triggerRect, triggerRadius);
                float b = sdRoundRect(p, menuRect, menuRadius);
                return smoothMin(a, b, blend);
            }
            half4 main(float2 p) {
                float d = field(p);
                float2 n = normalize(float2(field(p+float2(1,0))-field(p-float2(1,0)),
                                            field(p+float2(0,1))-field(p-float2(0,1))) + 0.00001);
                float edge = 1.0-smoothstep(-1.5*density, 1.5*density, d);
                float inner = 1.0-smoothstep(-12.0*density, -2.0*density, d);
                float2 samplePoint = p + n * (refractionAmount * exp(-abs(d)/max(refractionAmount,1.0)));
                float2 px = float2(sampleStep,0.0);
                float2 py = float2(0.0,sampleStep);
                float3 c = content.eval(samplePoint).rgb * 0.28;
                c += content.eval(samplePoint+px).rgb * 0.12;
                c += content.eval(samplePoint-px).rgb * 0.12;
                c += content.eval(samplePoint+py).rgb * 0.12;
                c += content.eval(samplePoint-py).rgb * 0.12;
                c += content.eval(samplePoint+px+py).rgb * 0.06;
                c += content.eval(samplePoint-px-py).rgb * 0.06;
                c += content.eval(samplePoint+px-py).rgb * 0.06;
                c += content.eval(samplePoint-px+py).rgb * 0.06;
                float3 tint = darkMode > 0.5 ? float3(0.12,0.13,0.15) : float3(0.92,0.94,0.97);
                c = mix(c, tint, darkMode > 0.5 ? 0.48 : 0.36);
                c = mix(c, c*1.13+0.035, 0.20);
                float rim = exp(-abs(d+1.0*density)/(2.2*density));
                float3 highlight = float3(1.0,0.98,0.96) * rim * 0.48;
                float3 lowlight = float3(0.34,0.38,0.46) * exp(-abs(d-2.8*density)/(3.5*density)) * 0.22;
                c += highlight + lowlight;
                c += (1.0-inner) * 0.0;
                return half4(c, edge * opacity);
            }
        """
    }
}
