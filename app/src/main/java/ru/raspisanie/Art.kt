package ru.raspisanie
import android.graphics.*
// Координаты взяты прямо с референса: карточка x 64..1016, y 950..1408
fun card(all: List<Lesson>, day: Int, sec: Int, winter: Bitmap): Bitmap {
  val b = Bitmap.createBitmap(952, 458, Bitmap.Config.ARGB_8888)
  val c = Canvas(b); c.translate(-64f, -950f)
  val p = Paint(Paint.ANTI_ALIAS_FLAG)
  fun col(s: String) = Color.parseColor(s)
  fun fill(s: String) { p.shader = null; p.style = Paint.Style.FILL; p.color = col(s) }
  fun line(s: String, w: Float) { fill(s); p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND }
  fun rr(l: Int, t: Int, r: Int, bt: Int, rad: Int) = c.drawRoundRect(l.toFloat(), t.toFloat(), r.toFloat(), bt.toFloat(), rad.toFloat(), rad.toFloat(), p)
  fun circle(x: Int, y: Int, r: Int) = c.drawCircle(x.toFloat(), y.toFloat(), r.toFloat(), p)
  fun poly(vararg v: Int) { val h = Path(); h.moveTo(v[0].toFloat(), v[1].toFloat()); for (i in 2 until v.size step 2) h.lineTo(v[i].toFloat(), v[i+1].toFloat()); h.close(); c.drawPath(h, p) }
  fun text(s: String, x: Int, y: Int, size: Int, color: String, bold: Boolean = false, max: Int = 340, right: Boolean = false) {
    fill(color); p.textSize = size.toFloat(); p.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    p.textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
    var t = s; while (t.length > 1 && p.measureText(t) > max) t = t.dropLast(2) + "…"
    c.drawText(t, x.toFloat(), y.toFloat(), p)
  }
  val clip = Path().apply { addRoundRect(64f, 950f, 1016f, 1408f, 84f, 84f, Path.Direction.CW) }; c.clipPath(clip)
  p.shader = LinearGradient(0f, 950f, 0f, 1408f, intArrayOf(col("#0C152B"), col("#10213D"), col("#285172")), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
  c.drawPaint(p)

  val list = all.filter { it.day == day }
  val cur = current(list, sec)
  val next = upcoming(list, sec)
  val show = if (cur >= 0) cur else next
  if (show >= 0) {
    val l = list[show]; val on = cur >= 0
    fill("#FFAD72"); rr(96, 980, 253, 1031, 14)
    text(if (on) "УРОК ${show+1}" else if (show == 0) "СКОРО" else "ПЕРЕМЕНА", 110, 1015, if (on || show == 0) 31 else 24, "#14213D", true)
    text("до " + hm(if (on) l.end else l.start), 497, 1016, 32, "#FFFFFF", true, right = true)
    text(l.name, 96, 1098, 58, "#FFFFFF", true, 420)
    line("#FFAD72", 4f); circle(117, 1124, 11); c.drawLine(108f, 1131f, 117f, 1144f, p); c.drawLine(126f, 1131f, 117f, 1144f, p); circle(117, 1124, 3)
    text("Каб. ${l.room}", 141, 1141, 31, "#E8EDF5")
    val from = if (on) l.start * 60 else if (show > 0) list[show-1].end * 60 else l.start * 60 - 3600
    val left = (((if (on) l.end else l.start) * 60 - sec).toFloat() / ((if (on) l.end else l.start) * 60 - from).coerceAtLeast(1)).coerceIn(0f, 1f)
    line("#33415C", 8f); circle(156, 1223, 57)
    line("#FFAD72", 8f); c.drawArc(99f, 1166f, 213f, 1280f, -90f, 360f * left, false, p)
    val n = list.getOrNull(show + 1)
    text(if (n == null) "Далее" else "Далее · ${n.room}", 238, 1211, 30, "#D5DCE8")
    text(n?.name ?: "Конец занятий", 238, 1253, 33, "#FFFFFF", true, 270)
  } else {
    text(if (list.isNotEmpty()) "Уроки окончены" else if (day > 5) "Выходной" else "Уроков нет", 96, 1100, 48, "#FFFFFF", true, 420)
    text("Хорошего отдыха!", 96, 1150, 31, "#D5DCE8")
  }
  val step = minOf(51f, 306f / list.size.coerceAtLeast(1)); val fs = minOf(31, (step * .65f).toInt())
  list.forEachIndexed { i, l ->
    val y = (1005 + i * step).toInt() + if (i > cur && cur >= 0) 1 else 0
    if (i == cur) { fill("#33FFAD72"); rr(537, y - (step * .72f).toInt(), 983, y + (step * .28f).toInt(), 14) }
    val past = l.end * 60 <= sec
    val color = if (i == cur) "#FFAD72" else if (past) "#B9C2D3" else "#FFFFFF"
    text("${i+1}", 553, y, fs, color, !past); text(l.name, 591, y, fs, color, i == cur, 290); text(l.room, 965, y, fs, color, !past, 80, true)
  }
  c.drawBitmap(winter, null, RectF(64f, 1305f, 1016f, 1408f), Paint(Paint.FILTER_BITMAP_FLAG))
  line("#24FFFFFF", 3f); rr(66, 952, 1014, 1406, 82)
  return b
}
