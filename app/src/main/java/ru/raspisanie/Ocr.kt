package ru.raspisanie
import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

fun recognize(c: Context, uri: Uri): String {
  val f = File(c.filesDir, "tessdata/rus.traineddata")
  if (!f.exists()) { f.parentFile!!.mkdirs(); val tmp = File(f.path + ".tmp"); c.assets.open("tessdata/rus.traineddata").use { i -> tmp.outputStream().use { i.copyTo(it) } }; tmp.renameTo(f) }
  fun open() = c.contentResolver.openInputStream(uri)!!
  val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  open().use { BitmapFactory.decodeStream(it, null, o) }
  o.inSampleSize = maxOf(1, (maxOf(o.outWidth, o.outHeight) + 1999) / 2000); o.inJustDecodeBounds = false
  val raw = open().use { BitmapFactory.decodeStream(it, null, o) }!!
  val deg = open().use { ExifInterface(it).rotationDegrees }
  val bmp = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(deg.toFloat()) }, true)
  val t = TessBaseAPI()
  return try { check(t.init(c.filesDir.path, "rus")); t.setImage(contrast(bmp)); t.utF8Text; lines(t) } finally { t.recycle() }
}
// Оттенки серого с усиленным контрастом
private fun contrast(src: Bitmap): Bitmap {
  val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
  val m = ColorMatrix().apply { setSaturation(0f); postConcat(ColorMatrix(floatArrayOf(1.4f,0f,0f,0f,-50f, 0f,1.4f,0f,0f,-50f, 0f,0f,1.4f,0f,-50f, 0f,0f,0f,1f,0f))) }
  Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
  return out
}
// Слова группируются в строки по высоте, большой разрыв по горизонтали - новый столбец
private fun lines(t: TessBaseAPI): String {
  val words = mutableListOf<Pair<Rect, String>>()
  val level = TessBaseAPI.PageIteratorLevel.RIL_WORD
  val it = t.resultIterator ?: return ""
  it.begin()
  do { val w = it.getUTF8Text(level); if (!w.isNullOrBlank()) words += it.getBoundingRect(level) to w } while (it.next(level))
  it.delete()
  val rows = mutableListOf<MutableList<Pair<Rect, String>>>()
  for (w in words.sortedBy { it.first.centerY() }) {
    val last = rows.lastOrNull()
    if (last != null && w.first.centerY() - last.last().first.centerY() < w.first.height() * 0.6) last += w else rows += mutableListOf(w)
  }
  return rows.joinToString("\n") { r ->
    val x = r.sortedBy { it.first.left }
    x.indices.joinToString("") { i -> (if (i == 0) "" else if (x[i].first.left - x[i-1].first.right > x[i].first.height() * 1.5) " | " else " ") + x[i].second }
  }
}
