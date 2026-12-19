package ru.raspisanie
data class Draft(val name: String, val room: String, val start: String, val end: String, val day: Int? = null) {
  fun lesson(selected: Int) = Lesson(day = day ?: selected, name = name.trim(), room = room.trim(), start = minutes(start) ?: -1, end = minutes(end) ?: -1)
}
// Ячейки строки разделены "|". Нераспознанное остаётся пустым
fun row(line: String): Draft? {
  val time = Regex("""(?<!\d)([01]?\d|2[0-3])[:.]([0-5]\d)(?!\d)""")
  val t = time.findAll(line).map { it.value.replace('.', ':') }.toList()
  val cells = time.replace(line, "|").split("|").map { it.trim(' ', '-', '–', '—', ',', ';') }
    .filter { it.isNotEmpty() }.toMutableList()
  if (cells.isNotEmpty()) cells[0] = cells[0].replace(Regex("""^\d{1,2}(?:[.)]\s*|\s+|$)"""), "")
  val roomRx = Regex("""(?:(?:^|\s)каб\.?\s*|\s|^)(\d{1,4}[а-яА-Я]?)$""", RegexOption.IGNORE_CASE)
  var room = ""
  val i = cells.indexOfLast { roomRx.containsMatchIn(it) }
  if (i >= 0) roomRx.find(cells[i])!!.let { room = it.groupValues[1]; cells[i] = cells[i].removeRange(it.range).trim() }
  // длинное название OCR может разорвать на несколько ячеек - склеиваем
  val name = cells.filter { c -> c.count { it.isLetter() } >= 2 && !c.matches(Regex("(?i)каб(инет)?\\.?")) }.joinToString(" ")
  if (Regex("(?i)расписание|предмет").containsMatchIn(name)) return null
  if (name.count { it.isLetter() } < 3) return null
  return Draft(name, room, t.getOrElse(0) { "" }, t.getOrElse(1) { "" })
}
// Таблица на несколько дней, идущих блоками: строка с названием дня задаёт день для строк ниже
fun drafts(text: String): List<Draft> {
  val days = listOf("понедельник|пн", "вторник|вт", "среда|ср", "четверг|чт", "пятница|пт", "суббота|сб", "воскресенье|вс")
  var day: Int? = null
  return text.lines().mapNotNull { line ->
    val head = line.trim(' ', '|', ':', '.', '-').lowercase()
    val d = days.indexOfFirst { head.matches(Regex(it)) }
    if (d >= 0) { day = d + 1; null } else row(line)?.copy(day = day)
  }
}
