package com.gongshui.timerrootassistant.glassmenu
import android.content.Context
import android.graphics.RectF
import android.widget.FrameLayout
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuItemRecord

internal class GlassMenuHostView(context:Context):FrameLayout(context) {
 private val device=GlassMenuAndroidView(context)
 private val menu=GlassMenuAndroidView(context)
 private var latestOpen=false
 private var latestDeviceOpen=false
 private var deviceBounds=RectF()
 private var menuBounds=RectF()
 private var configured=false
 init {
   clipChildren=false; clipToPadding=false
   menu.items=listOf(
     GlassMenuItemRecord(id="shizuku",title="无线调试与 Shizuku",icon="share"),
     GlassMenuItemRecord(id="diagnostics",title="检测设备信息",icon="grid"),
     GlassMenuItemRecord(id="root",title="检查 Root 通道",icon="check"),
     GlassMenuItemRecord(id="report",title="分享诊断报告",icon="share"),
     GlassMenuItemRecord(id="settings",title="设置",icon="grid"),
     GlassMenuItemRecord(id="theme",title="切换昼夜模式",subtitle="平滑切换深色与浅色外观",icon="clock")
   )
   device.visibility = GONE
   addView(menu,LayoutParams(dp(44),dp(44)))
 }
 fun configure(deviceBounds:RectF,menuBounds:RectF,deviceName:String,kernelVersion:String,androidVersion:String,rootStatus:String,shizukuStatus:String,open:Boolean,deviceOpen:Boolean,dark:Boolean, onDeviceSelect:(Int)->Unit,
   onOpenChange:(Boolean)->Unit,onDeviceOpenChange:(Boolean)->Unit,onSelect:(Int)->Unit) {
   this.deviceBounds.set(deviceBounds); this.menuBounds.set(menuBounds)
   configured=true
   applyPositions()
   menu.supportsLongPressScrub=true
   menu.alignment="end"
   menu.openDirection="down"
   menu.menuWidth=224f
   menu.configure(dark,"menu","",true,{_,index->onSelect(index)},onOpenChange)
   if(open!=latestOpen){latestOpen=open;menu.setMenuOpen(open)}
   if(deviceOpen!=latestDeviceOpen){latestDeviceOpen=deviceOpen;device.setMenuOpen(deviceOpen)}
 }
 private fun applyPositions() {
   if(width<=0 || height<=0 || !configured) return
   position(menu,menuBounds)
 }
 override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int) {
   super.onSizeChanged(w,h,oldw,oldh)
   // Compose may create AndroidView before its first measured frame. Reapply the real
   // anchor coordinates after the host obtains its window-sized dimensions.
   applyPositions()
 }
 private fun position(view:GlassMenuAndroidView,bounds:RectF) {
   val w=bounds.width().toInt().coerceAtLeast(1); val h=bounds.height().toInt().coerceAtLeast(1)
   val left=bounds.left.toInt().coerceIn(0,(width-w).coerceAtLeast(0))
   val top=bounds.top.toInt().coerceIn(0,(height-h).coerceAtLeast(0))
   val lp=view.layoutParams as LayoutParams
   if(lp.width!=w||lp.height!=h||lp.leftMargin!=left||lp.topMargin!=top) {
     lp.width=w; lp.height=h; lp.leftMargin=left; lp.topMargin=top; view.layoutParams=lp
   }
 }
 override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int) {
   super.onMeasure(widthMeasureSpec,heightMeasureSpec)
   val w=MeasureSpec.getSize(widthMeasureSpec); val h=MeasureSpec.getSize(heightMeasureSpec)
   setMeasuredDimension(w,h)
   for(child in listOf(menu)) {
     val lp=child.layoutParams
     child.measure(MeasureSpec.makeMeasureSpec(lp.width.coerceAtLeast(1),MeasureSpec.EXACTLY),
       MeasureSpec.makeMeasureSpec(lp.height.coerceAtLeast(1),MeasureSpec.EXACTLY))
   }
 }
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
}
