package com.gongshui.timerrootassistant.glassmenu
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderNode
import android.os.Build
import android.view.MotionEvent
import android.view.View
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
 internal var onSelect:((GlassMenuItemRecord,Int)->Unit)?=null
 internal var onOpenChange:((Boolean)->Unit)?=null
 private var rendererInstance:GlassRenderer?=null
 private var menuExpanded=false
 private val density get()=resources.displayMetrics.density
 private val iconPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
   color=Color.WHITE; style=Paint.Style.STROKE; strokeWidth=1.8f*density; strokeCap=Paint.Cap.ROUND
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
   if(event.actionMasked==MotionEvent.ACTION_UP) {
     performClick()
     if(menuExpanded) close() else open()
   }
   return true
 }
 override fun performClick():Boolean { super.performClick(); return true }
 fun configure(dark:Boolean,select:(GlassMenuItemRecord,Int)->Unit,openChange:(Boolean)->Unit) {
   colorScheme=if(dark) "dark" else "light"; onSelect=select; onOpenChange=openChange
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
   val node=RenderNode("GsRoot.GlassMenu.trigger")
   node.setPosition(0,0,width,height)
   val c=node.beginRecording(width.coerceAtLeast(1),height.coerceAtLeast(1))
   val cx=width/2f; val left=width*.24f; val right=width*.76f
   for(i in 0..2) { val y=height*(.28f+i*.22f); c.drawLine(left,y,right,y,iconPaint) }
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
