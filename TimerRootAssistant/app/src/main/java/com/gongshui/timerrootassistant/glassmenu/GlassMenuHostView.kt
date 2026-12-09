package com.gongshui.timerrootassistant.glassmenu
import android.content.Context
import android.graphics.RectF
import android.widget.FrameLayout
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuItemRecord

internal class GlassMenuHostView(context:Context):FrameLayout(context) {
 private val anchor=GlassMenuAndroidView(context)
 private var latestOpen=false
 init {
   clipChildren=false; clipToPadding=false
   anchor.items=listOf(
     GlassMenuItemRecord(id="shizuku",title="无线调试与 Shizuku",icon="share"),
     GlassMenuItemRecord(id="diagnostics",title="检测设备信息",icon="grid"),
     GlassMenuItemRecord(id="root",title="检查 Root 通道",icon="check"),
     GlassMenuItemRecord(id="report",title="分享诊断报告",icon="share")
   )
   addView(anchor,LayoutParams(dp(46),dp(46)))
 }
 fun configure(bounds:RectF,open:Boolean,dark:Boolean,onOpenChange:(Boolean)->Unit,onSelect:(Int)->Unit) {
   val w=dp(46); val h=dp(46)
   val left=bounds.left.toInt().coerceIn(0,(width-w).coerceAtLeast(0))
   val top=bounds.top.toInt().coerceIn(0,(height-h).coerceAtLeast(0))
   val lp=anchor.layoutParams as LayoutParams
   if(lp.width!=w||lp.height!=h||lp.leftMargin!=left||lp.topMargin!=top) {
     lp.width=w; lp.height=h; lp.leftMargin=left; lp.topMargin=top; anchor.layoutParams=lp
   }
   anchor.configure(dark,{_,index->onSelect(index)},onOpenChange)
   if(open!=latestOpen){latestOpen=open;anchor.setMenuOpen(open)}
 }
 override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int) {
   super.onMeasure(widthMeasureSpec,heightMeasureSpec)
   val w=MeasureSpec.getSize(widthMeasureSpec); val h=MeasureSpec.getSize(heightMeasureSpec)
   setMeasuredDimension(w,h)
   measureChild(anchor,MeasureSpec.makeMeasureSpec(dp(46),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(dp(46),MeasureSpec.EXACTLY))
 }
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
}
