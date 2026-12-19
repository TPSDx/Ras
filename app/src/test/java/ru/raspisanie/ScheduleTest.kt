package ru.raspisanie
import org.junit.Assert.*
import org.junit.Test
class ScheduleTest {
  private val l = listOf(Lesson(1, 1, "А", "", 510, 555), Lesson(2, 1, "Б", "", 565, 610))
  @Test fun lesson() { assertEquals(0, current(l, 510 * 60)); assertEquals(1, upcoming(l, 510 * 60)) }
  @Test fun pause() { assertEquals(-1, current(l, 555 * 60)); assertEquals(1, upcoming(l, 555 * 60)); assertEquals(1, nextWait(l, 555)) }
  @Test fun finished() { assertEquals(-1, upcoming(l, 610 * 60)); assertEquals(1441 - 610, nextWait(l, 610)) }
  @Test fun beforeAndEmpty() { assertEquals(150, nextWait(l, 300)); assertEquals(1441, nextWait(emptyList(), 0)) }
  @Test fun splitName() = assertEquals(Draft("Русский язык", "7Б", "", ""), row("1 | Русский | язык | 7Б"))
  @Test fun severalDays() = assertEquals(listOf(1, 2), drafts("Понедельник\nАлгебра 12\n\nВТ:\nХимия 101").map { it.day })
  @Test fun junk() = assertTrue(drafts("Расписание уроков\n№ | Предмет | Кабинет\n\n12").isEmpty())
}
