package com.gongshui.timerrootassistant.glassmenu
import android.content.Context
import android.graphics.RectF
import android.widget.FrameLayout
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuItemRecord

internal class GlassMenuHostView(context:Context):FrameLayout(context) {
 private val theme=GlassMenuAndroidView(context)
 private val device=GlassMenuAndroidView(context)
 private val menu=GlassMenuAndroidView(context)
 private var latestOpen=false
 private var latestDeviceOpen=false
 private var themeBounds=RectF()
 private var deviceBounds=RectF()
 private var menuBounds=RectF()
 private var configured=false
 init {
   clipChildren=false; clipToPadding=false
   menu.items=listOf(
     GlassMenuItemRecord(id="shizuku",title="无线调试与 Shizuku",icon="share"),
     GlassMenuItemRecord(id="diagnostics",title="检测设备信息",icon="grid"),
     GlassMenuItemRecord(id="root",title="检查 Root 通道",icon="check"),
     GlassMenuItemRecord(id="report",title="分享诊断报告",icon="share")
   )
   addView(theme,LayoutParams(dp(46),dp(46)))
   addView(device,LayoutParams(dp(120),dp(46)))
   addView(menu,LayoutParams(dp(46),dp(46)))
 }
 fun configure(themeBounds:RectF,deviceBounds:RectF,menuBounds:RectF,deviceName:String,deviceType:String,androidVersion:String,manufacturer:String,open:Boolean,deviceOpen:Boolean,dark:Boolean,
   onToggleTheme:()->Unit,onOpenChange:(Boolean)->Unit,onDeviceOpenChange:(Boolean)->Unit,onSelect:(Int)->Unit) {
   this.themeBounds.set(themeBounds); this.deviceBounds.set(deviceBounds); this.menuBounds.set(menuBounds)
   configured=true
   applyPositions()
   theme.configure(dark,"theme","",false,{_,_->},{},{onToggleTheme()})
   device.items=listOf(
     GlassMenuItemRecord(id="device-heading",title="设备信息",heading=true),
     GlassMenuItemRecord(id="device-name",title="设备名称",subtitle=deviceName,icon="device"),
     GlassMenuItemRecord(id="device-type",title="设备类型",subtitle=deviceType,icon="grid"),
     GlassMenuItemRecord(id="android-version",title="Android 版本",subtitle=androidVersion,icon="clock"),
     GlassMenuItemRecord(id="manufacturer",title="制造商",subtitle=manufacturer,icon="share")
   )
   device.configure(dark,"device",deviceName,true,{_,_->},{ open -> onDeviceOpenChange(open) })
   menu.configure(dark,"menu","",true,{_,index->onSelect(index)},onOpenChange)
   if(open!=latestOpen){latestOpen=open;menu.setMenuOpen(open)}
   if(deviceOpen!=latestDeviceOpen){latestDeviceOpen=deviceOpen;device.setMenuOpen(deviceOpen)}
 }
 private fun applyPositions() {
   if(width<=0 || height<=0 || !configured) return
   position(theme,themeBounds); position(device,deviceBounds); position(menu,menuBounds)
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
   for(child in listOf(theme,device,menu)) {
     val lp=child.layoutParams
     child.measure(MeasureSpec.makeMeasureSpec(lp.width.coerceAtLeast(1),MeasureSpec.EXACTLY),
       MeasureSpec.makeMeasureSpec(lp.height.coerceAtLeast(1),MeasureSpec.EXACTLY))
   }
 }
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
}
