package ru.raspisanie
import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
@Entity data class Lesson(@PrimaryKey(autoGenerate = true) val id: Long = 0, val day: Int, val name: String, val room: String, val start: Int, val end: Int)
@Dao interface Lessons {
  @Query("SELECT * FROM Lesson ORDER BY day, start") fun all(): Flow<List<Lesson>>
  @Upsert suspend fun save(l: List<Lesson>)
  @Query("DELETE FROM Lesson") suspend fun clear()
  @Transaction suspend fun replaceAll(l: List<Lesson>) { clear(); save(l) }
  @Delete suspend fun delete(l: Lesson)
}
@Database(entities = [Lesson::class], version = 1, exportSchema = false) abstract class Db : RoomDatabase() {
  abstract fun lessons(): Lessons
  companion object { private var i: Db? = null
    @Synchronized fun dao(c: Context) = (i ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "db").build().also { i = it }).lessons() }
}
fun hm(m: Int) = "%d:%02d".format(m / 60, m % 60)
fun minutes(s: String): Int? = Regex("""^([01]?\d|2[0-3])[:.]([0-5]\d)$""").find(s.trim())?.let { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
fun problem(l: Lesson, others: List<Lesson>): String? = when {
  l.day !in 1..7 -> "Неверный день"
  l.name.isBlank() -> "Пустое название"
  l.start !in 0..1439 || l.end !in 0..1439 || l.end <= l.start -> "Неверное время"
  else -> others.firstOrNull { it.day == l.day && (l.id == 0L || it.id != l.id) && l.start < it.end && it.start < l.end }?.let { "Пересекается с «${it.name}»" }
}
fun current(l: List<Lesson>, sec: Int) = l.indexOfFirst { sec >= it.start * 60 && sec < it.end * 60 }
fun upcoming(l: List<Lesson>, sec: Int) = l.indexOfFirst { it.start * 60 > sec }
// Минут до следующего обновления виджета; l - уроки сегодня по порядку, m - минуты от полуночи
fun nextWait(l: List<Lesson>, m: Int): Int {
  if (current(l, m * 60) >= 0) return 1
  val n = l.getOrNull(upcoming(l, m * 60)) ?: return 1441 - m
  return if (n.start - m > 60) n.start - 60 - m else 1
}
