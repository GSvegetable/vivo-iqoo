package com.gongshui.timerrootassistant.glassmenu.content

import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser

internal data class AnimatedIconStroke(val path: Path, val dot: Boolean = false)

internal object GlassIcons {
  private val cache = HashMap<String, Path>()

  fun path(name: String): Path? = cache[name] ?: build(name)?.also { cache[name] = it }

  fun isAnimated(name: String?): Boolean = name in setOf("device", "kernel", "android", "root", "wireless")

  fun animatedStrokes(name: String): List<AnimatedIconStroke> {
    fun stroke(data: String, dot: Boolean = false) =
      AnimatedIconStroke(PathParser.createPathFromPathData(data) ?: Path(), dot)
    return when (name) {
      "device" -> listOf(
        stroke("M9 2.5h6a2.5 2.5 0 0 1 2.5 2.5v14a2.5 2.5 0 0 1-2.5 2.5H9A2.5 2.5 0 0 1 6.5 19V5A2.5 2.5 0 0 1 9 2.5Z"),
        stroke("M10.5 5.3h3"),
        stroke("M9.5 11h5"),
        stroke("M9.5 13.5h3")
      )
      "kernel" -> listOf(
        stroke("M8.8 7h6.4a1.8 1.8 0 0 1 1.8 1.8v6.4a1.8 1.8 0 0 1-1.8 1.8H8.8A1.8 1.8 0 0 1 7 15.2V8.8A1.8 1.8 0 0 1 8.8 7Z"),
        stroke("M10.8 10.2h2.4v3.6h-2.4z"),
        stroke("M9.5 3.5v3.5"), stroke("M14.5 3.5v3.5"),
        stroke("M9.5 17v3.5"), stroke("M14.5 17v3.5"),
        stroke("M3.5 9.5H7"), stroke("M3.5 14.5H7"),
        stroke("M17 9.5h3.5"), stroke("M17 14.5h3.5")
      )
      "android" -> listOf(
        stroke("M5.5 14.5a6.5 6.5 0 0 1 13 0Z"),
        stroke("M8.5 9 7.2 6.5"),
        stroke("M15.5 9l1.3-2.5"),
        stroke("M6.5 17.5h11v2a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2Z"),
        stroke("M9.5 12h.01", true), stroke("M14.5 12h.01", true)
      )
      "root" -> listOf(
        stroke("M12 2.8 19 5.5v6c0 4.5-3 8-7 9.7-4-1.7-7-5.2-7-9.7v-6Z"),
        stroke("M10.6 8.8V15"), stroke("M13.4 8.8V15"),
        stroke("M9 10.6h6"), stroke("M9 13.2h6")
      )
      "wireless" -> listOf(
        stroke("M4.9 7.9a10 10 0 0 1 14.2 0"),
        stroke("M7.4 10.4a6.5 6.5 0 0 1 9.2 0"),
        stroke("M9.9 12.9a3 3 0 0 1 4.2 0"),
        stroke("M12 15h.01", true),
        stroke("M9.5 18.5 7.5 20l2 1.5"),
        stroke("M14.5 18.5l2 1.5-2 1.5")
      )
      else -> emptyList()
    }
  }

  private fun build(name: String): Path? = when (name) {
    "check" -> Path().apply { moveTo(4.5f, 12.8f); lineTo(9.8f, 18.5f); lineTo(19.5f, 5.5f) }
    "grid" -> Path().apply {
      for (x in listOf(3.5f, 13.5f)) for (y in listOf(3.5f, 13.5f)) {
        addRoundRect(RectF(x, y, x + 7f, y + 7f), 1.8f, 1.8f, Path.Direction.CW)
      }
    }
    "list" -> Path().apply {
      for (y in listOf(6f, 12f, 18f)) { moveTo(8.5f, y); lineTo(21f, y); addCircle(3.9f, y, .35f, Path.Direction.CW) }
    }
    "plus" -> Path().apply { moveTo(12f, 4f); lineTo(12f, 20f); moveTo(4f, 12f); lineTo(20f, 12f) }
    "filter" -> Path().apply { moveTo(3.5f, 7f); lineTo(20.5f, 7f); moveTo(6.5f, 12f); lineTo(17.5f, 12f); moveTo(9.5f, 17f); lineTo(14.5f, 17f) }
    "ellipsis" -> Path().apply { for (x in listOf(5f, 12f, 19f)) addCircle(x, 12f, .9f, Path.Direction.CW) }
    "trash" -> Path().apply {
      moveTo(4f, 6.5f); lineTo(20f, 6.5f); moveTo(9f, 6.5f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 6.5f)
      moveTo(6f, 6.5f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 6.5f); moveTo(10f, 10f); lineTo(10.3f, 16.5f); moveTo(14f, 10f); lineTo(13.7f, 16.5f)
    }
    "share" -> Path().apply {
      moveTo(12f, 15f); lineTo(12f, 3.5f); moveTo(8f, 7f); lineTo(12f, 3.5f); lineTo(16f, 7f)
      moveTo(8f, 10.5f); lineTo(5.5f, 10.5f); lineTo(5.5f, 20.5f); lineTo(18.5f, 20.5f); lineTo(18.5f, 10.5f); lineTo(16f, 10.5f)
    }
    "pencil" -> Path().apply { moveTo(4f, 20f); lineTo(5f, 15.5f); lineTo(16f, 4.5f); lineTo(19.5f, 8f); lineTo(8.5f, 19f); close(); moveTo(14f, 6.5f); lineTo(17.5f, 10f) }
    "copy" -> Path().apply {
      addRoundRect(RectF(8.5f, 8.5f, 20f, 20f), 2.5f, 2.5f, Path.Direction.CW)
      moveTo(15.5f, 5.5f); lineTo(15.5f, 5f); quadTo(15.5f, 4f, 13.5f, 4f); lineTo(6f, 4f); quadTo(4f, 4f, 4f, 6f); lineTo(4f, 13.5f); quadTo(4f, 15.5f, 5.5f, 15.5f)
    }
    "heart" -> Path().apply {
      moveTo(12f, 20f); cubicTo(5f, 15f, 3f, 11.5f, 3f, 8.6f); cubicTo(3f, 6f, 5f, 4.2f, 7.4f, 4.2f)
      cubicTo(9.3f, 4.2f, 11f, 5.3f, 12f, 7f); cubicTo(13f, 5.3f, 14.7f, 4.2f, 16.6f, 4.2f)
      cubicTo(19f, 4.2f, 21f, 6f, 21f, 8.6f); cubicTo(21f, 11.5f, 19f, 15f, 12f, 20f); close()
    }
    "folder" -> Path().apply {
      moveTo(3.5f, 18f); lineTo(3.5f, 6.5f); quadTo(3.5f, 5f, 5f, 5f); lineTo(9.5f, 5f); lineTo(11.5f, 7.5f); lineTo(19f, 7.5f)
      quadTo(20.5f, 7.5f, 20.5f, 9f); lineTo(20.5f, 18f); quadTo(20.5f, 19.5f, 19f, 19.5f); lineTo(5f, 19.5f); quadTo(3.5f, 19.5f, 3.5f, 18f); close()
    }
    "sort" -> Path().apply { moveTo(8f, 19.5f); lineTo(8f, 4.5f); moveTo(4f, 8.5f); lineTo(8f, 4.5f); lineTo(12f, 8.5f); moveTo(16f, 4.5f); lineTo(16f, 19.5f); moveTo(12f, 15.5f); lineTo(16f, 19.5f); lineTo(20f, 15.5f) }
    "clock" -> Path().apply { addCircle(12f, 12f, 8.5f, Path.Direction.CW); moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f) }
    else -> null
  }
}
