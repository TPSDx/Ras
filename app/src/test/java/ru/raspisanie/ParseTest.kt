package ru.raspisanie
import org.junit.Assert.*
import org.junit.Test
class ParseTest {
  @Test fun table() = assertEquals(Draft("Химия", "101", "9:25", "10:10"), row("2 | Химия | 101 | 9:25-10:10"))
  @Test fun noInventedTime() = assertEquals(Draft("История", "15", "", ""), row("3. История каб. 15"))
  @Test fun overlap() { val a = Lesson(1, 1, "А", "", 500, 545); assertNotNull(problem(Lesson(0, 1, "Б", "", 540, 580), listOf(a))); assertNull(problem(a, listOf(a))) }
}
