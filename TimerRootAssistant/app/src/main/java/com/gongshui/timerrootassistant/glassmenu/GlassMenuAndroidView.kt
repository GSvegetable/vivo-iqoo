package com.gongshui.timerrootassistant.glassmenu
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.text.TextPaint
import android.text.TextUtils
import android.graphics.Typeface
import android.graphics.RectF
import android.graphics.RenderNode
import android.os.Build
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import android.view.View
import android.os.Handler
import android.os.Looper
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import com.gongshui.timerrootassistant.glassmenu.motion.GlassJelly
import com.gongshui.timerrootassistant.glassmenu.overlay.GlassMenuOverlay
import com.gongshui.timerrootassistant.glassmenu.records.*
import com.gongshui.timerrootassistant.glassmenu.render.GlassRenderer
import com.gongshui.timerrootassistant.glassmenu.render.GlassSurfaceState
import kotlin.math.min

internal class GlassMenuAndroidView(context:Context):View(context) {
 internal var overlay:GlassMenuOverlay?=null
 internal val jelly=GlassJelly()
 internal val placement=RectF()
 internal var placementAlpha=-1f
 internal var triggerConfig=GlassTriggerConfigRecord()
 internal var config=GlassMenuConfigRecord()
 internal val surfaceState=GlassSurfaceState()
 internal var items:List<GlassMenuItemRecord> = emptyList()
 internal var glass=true
 internal var cornerRadius:Float?=null
 internal var colorScheme="auto"
 internal var menuWidth:Float?=null
 internal var fontFamily:String?=null
 internal var alignment="auto"
 internal var openDirection="auto"
 internal var supportsLongPressScrub=false
 internal var onSelect:((GlassMenuItemRecord,Int)->Unit)?=null
 internal var onOpenChange:((Boolean)->Unit)?=null
 internal var onTap:(()->Unit)?=null
 private var contentKind="menu"
 private var contentLabel=""
 private var isMenuTrigger=true
 private val labelPaint=TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { textSize=87f*density; typeface=Typeface.create("sans-serif",Typeface.BOLD) }
 private var rendererInstance:GlassRenderer?=null
 private var menuExpanded=false
 private var lastThemeDark:Boolean?=null
 private var themeMorphProgress=0f
 private var themeAnimator:ValueAnimator?=null
 private val gestureHandler=Handler(Looper.getMainLooper())
 private var longPressTriggered=false
 private var scrubbing=false
 private var downX=0f
 private var downY=0f
 private val touchSlop=ViewConfiguration.get(context).scaledTouchSlop
 private val longPressTimeout=650L
 private val longPressRunnable=Runnable {
   if(supportsLongPressScrub && isMenuTrigger && isPressed && !menuExpanded) {
     longPressTriggered=true
     scrubbing=true
     performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
     open()
     val now=android.os.SystemClock.uptimeMillis()
     val down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,downX,downY,0)
     overlay?.scrubTouch(this,down)
     down.recycle()
   }
 }
 private val density get()=resources.displayMetrics.density
 private val iconPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
   color=Color.WHITE; style=Paint.Style.STROKE; strokeWidth=1.65f*density; strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND
 }
 internal val drawsGlass get()=glass && Build.VERSION.SDK_INT>=33
 init { isClickable=true; setWillNotDraw(false) }
 override fun onAttachedToWindow() {
   super.onAttachedToWindow()
   val root=rootView as? ViewGroup ?: return
   overlay=GlassMenuOverlay.obtain(root).also { it.register(this) }
 }
 override fun onDetachedFromWindow() {
   overlay?.unregister(this); overlay=null
   if(Build.VERSION.SDK_INT>=33) rendererInstance?.release()
   rendererInstance=null
   super.onDetachedFromWindow()
 }
 override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int) {
   setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec),MeasureSpec.getSize(heightMeasureSpec))
 }
 override fun onDraw(canvas:Canvas) { super.onDraw(canvas) }
 override fun dispatchDraw(canvas:Canvas) { /* Content is composited by the shared glass overlay. */ }
 override fun dispatchTouchEvent(event:MotionEvent):Boolean {
   when(event.actionMasked) {
     MotionEvent.ACTION_DOWN -> { jelly.down(event.x,event.y); overlay?.requestFrame() }
     MotionEvent.ACTION_MOVE -> { jelly.move(event.x,event.y); overlay?.requestFrame() }
     MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> { jelly.release(); overlay?.requestFrame() }
   }
   return super.dispatchTouchEvent(event)
 }
 override fun onTouchEvent(event:MotionEvent):Boolean {
   when(event.actionMasked) {
     MotionEvent.ACTION_DOWN -> {
       downX=event.x; downY=event.y
       longPressTriggered=false; scrubbing=false
       if(supportsLongPressScrub && isMenuTrigger && !menuExpanded) {
         isPressed=true
         gestureHandler.postDelayed(longPressRunnable, longPressTimeout)
       }
     }
     MotionEvent.ACTION_MOVE -> {
       if(supportsLongPressScrub && !longPressTriggered && (kotlin.math.abs(event.x-downX)>touchSlop || kotlin.math.abs(event.y-downY)>touchSlop)) {
         gestureHandler.removeCallbacks(longPressRunnable)
       }
       if(scrubbing) overlay?.scrubTouch(this,event)
     }
     MotionEvent.ACTION_UP -> {
       gestureHandler.removeCallbacks(longPressRunnable)
       isPressed=false
       performClick()
       if(scrubbing) {
         overlay?.scrubTouch(this,event)
         scrubbing=false
       } else if(!longPressTriggered) {
         if(isMenuTrigger) { if(menuExpanded) close() else open() } else onTap?.invoke()
       }
     }
     MotionEvent.ACTION_CANCEL -> {
       gestureHandler.removeCallbacks(longPressRunnable)
       isPressed=false
       if(scrubbing) overlay?.scrubTouch(this,event)
       scrubbing=false
     }
   }
   return isMenuTrigger || onTap != null
 }
 override fun performClick():Boolean { super.performClick(); return true }
 fun configure(dark:Boolean,kind:String,label:String,isMenu:Boolean,select:(GlassMenuItemRecord,Int)->Unit,openChange:(Boolean)->Unit,tap:(()->Unit)?=null) {
   val previousThemeDark=lastThemeDark
   colorScheme=if(dark) "dark" else "light"; contentKind=kind; contentLabel=label
   if(kind=="theme") {
     val target=if(dark) 1f else 0f
     if(previousThemeDark==null) themeMorphProgress=target
     else if(previousThemeDark!=dark) {
       themeAnimator?.cancel()
       themeAnimator=ValueAnimator.ofFloat(themeMorphProgress,target).apply {
         duration=(1300L * kotlin.math.abs(target-themeMorphProgress)).toLong().coerceAtLeast(1L)
         interpolator=android.animation.TimeInterpolator { input -> if(input<.5f) 4f*input*input*input else { val x=-2f*input+2f; 1f-x*x*x/2f } }
         addUpdateListener {
           themeMorphProgress=it.animatedValue as Float
           invalidate(); overlay?.invalidate()
         }
         start()
       }
     }
     lastThemeDark=dark
   }
   isMenuTrigger=isMenu; onSelect=select; onOpenChange=openChange; onTap=tap
   isClickable=isMenu || tap!=null
   invalidate(); overlay?.invalidate()
 }
 fun setMenuOpen(open:Boolean) { if(open && !menuExpanded) open() else if(!open && menuExpanded) close() }
 internal fun iconView(slot:Int):View? = null
 internal val followsPress get()=triggerConfig.morphOrigin=="press"
 internal fun isDark():Boolean=when(colorScheme) {
   "dark"->true; "light"->false
   else->resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK==Configuration.UI_MODE_NIGHT_YES
 }
 internal fun effectiveAlpha():Float {
   var result=1f; var current:View?=this
   while(current!=null){result*=current.alpha;current=current.parent as? View}
   return result
 }
 internal fun cornerRadiusPx(bounds:RectF):Float {
   val capsule=min(bounds.width(),bounds.height())/2f
   return min(cornerRadius?.times(density)?:capsule,capsule)
 }
 internal fun applyLight(state:GlassSurfaceState,origin:RectF,opacity:Float) {
   val glow=jelly.glowValue*opacity*triggerConfig.shine
   state.pressX=origin.left+jelly.lightPositionX; state.pressY=origin.top+jelly.lightPositionY
   state.pressRadius=38f*density; state.poolGain=.055f*glow; state.pressLift=.055f*glow; state.rimLift=.055f*glow
 }
 @RequiresApi(33) internal fun renderer(pixelDensity:Float):GlassRenderer =
   rendererInstance?:GlassRenderer(pixelDensity,pixelDensity*4f).also { rendererInstance=it }
 @RequiresApi(33) internal fun recordContent():RenderNode {
   val node=RenderNode("GsRoot.GlassMenu."+contentKind)
   node.setPosition(0,0,width,height)
   val c=node.beginRecording(width.coerceAtLeast(1),height.coerceAtLeast(1))
   val foreground=if(isDark()) Color.WHITE else Color.rgb(28,28,30)
   iconPaint.color=foreground; labelPaint.color=foreground
   val cx=width/2f; val cy=height/2f
   iconPaint.strokeWidth=1.65f*density
   iconPaint.strokeCap=Paint.Cap.ROUND
   iconPaint.strokeJoin=Paint.Join.ROUND
   when(contentKind) {
     "theme" -> {
       SunMoonMorph.draw(c, width.toFloat(), height.toFloat(), themeMorphProgress, foreground)
     }
     "device" -> {
       val available=(width-24f*density).coerceAtLeast(1f)
       // Keep the requested 3x type height while fitting long device names
       // into the narrow capsule; only horizontal advance is condensed.
       val naturalScale=labelPaint.textScaleX
       val naturalWidth=labelPaint.measureText(contentLabel)
       labelPaint.textScaleX=if(naturalWidth>available) available/naturalWidth else 1f
       val text=TextUtils.ellipsize(contentLabel,labelPaint,available,TextUtils.TruncateAt.END).toString()
       c.drawText(text,0,text.length,(width-labelPaint.measureText(text))/2f,cy-(labelPaint.ascent()+labelPaint.descent())/2f,labelPaint)
       labelPaint.textScaleX=naturalScale
     }
     else -> {
       // Three small, evenly spaced circular dots.
       iconPaint.style=Paint.Style.FILL
       val centerX=width*.5f
       val centerY=height*.5f
       val radius=.98f*density
       val gap=6.8f*density
       iconPaint.color=foreground
       for(i in -1..1) c.drawCircle(centerX+i*gap,centerY,radius*1.45f,iconPaint)
       iconPaint.style=Paint.Style.STROKE
     }
   }
   node.endRecording()
   return node
 }
 fun open() {
   if(items.isEmpty()||width==0||height==0) return
   menuExpanded=true; overlay?.open(this,null); invalidate()
 }
 fun close() { overlay?.takeIf { it.menuSession?.anchor===this }?.requestClose(); menuExpanded=false }
 internal fun notifySelect(item:GlassMenuItemRecord,index:Int){onSelect?.invoke(item,index)}
 internal fun notifyOpenChange(open:Boolean){menuExpanded=open;onOpenChange?.invoke(open)}
 internal fun onSessionFinished(){menuExpanded=false;invalidate()}
}
