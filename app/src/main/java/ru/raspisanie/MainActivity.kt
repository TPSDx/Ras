package ru.raspisanie
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

class MainActivity : ComponentActivity() {
  override fun onCreate(b: Bundle?) { super.onCreate(b); setContent { MaterialTheme(darkColorScheme()) { Surface(Modifier.fillMaxSize()) { Screen() } } } }

  @OptIn(ExperimentalMaterial3Api::class)
  @Composable fun Screen() {
    val dao = remember { Db.dao(this) }
    val all by remember { dao.all() }.collectAsState(emptyList())
    var day by rememberSaveable { mutableIntStateOf((java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1) }
    var edit by remember { mutableStateOf<Lesson?>(null) }
    var imported by remember { mutableStateOf<List<Draft>?>(null) }
    var doomed by remember { mutableStateOf<Lesson?>(null) }
    var undo by remember { mutableStateOf<List<Lesson>?>(null) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val list = all.filter { it.day == day }
    fun db(block: suspend () -> Unit) { val before = all; scope.launch {
      runCatching { block(); undo = before; refresh(applicationContext) }.onFailure { status = "Ошибка: ${it.message}" }
    } }
    fun read(u: Uri) { if (status == "Распознаю…") return; scope.launch {
      status = "Распознаю…"
      runCatching { withContext(Dispatchers.Default) { recognize(applicationContext, u).let(::drafts) } }
        .onSuccess { imported = it.ifEmpty { null }; status = if (it.isEmpty()) "Уроки не найдены. Снимите ровнее и при хорошем свете" else "" }
        .onFailure { status = "Ошибка распознавания: ${it.message}" }
    } }
    val photo = remember { FileProvider.getUriForFile(this, "ru.raspisanie.files", File(cacheDir, "photo.jpg")) }
    val gallery = rememberLauncherForActivityResult(GetContent()) { it?.let(::read) }
    val camera = rememberLauncherForActivityResult(TakePicture()) { if (it) read(photo) }

    val export = rememberLauncherForActivityResult(CreateDocument("text/tab-separated-values")) { u -> u?.let {
      runCatching { contentResolver.openOutputStream(it, "wt")!!.bufferedWriter().use { w ->
        all.forEach { l -> w.write(listOf(l.day, l.name, l.room, l.start, l.end).joinToString("\t") + "\n") } } }
        .onSuccess { status = "Копия сохранена" }.onFailure { status = "Не удалось сохранить копию" }
    } }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { u -> u?.let {
      runCatching {
        val l = mutableListOf<Lesson>()
        contentResolver.openInputStream(it)!!.bufferedReader().useLines { lines -> lines.forEach { s ->
          val p = s.split("\t"); val x = Lesson(day = p[0].toInt(), name = p[1], room = p[2], start = p[3].toInt(), end = p[4].toInt())
          require(problem(x, l) == null); l += x } }
        require(l.isNotEmpty()); l
      }.onSuccess { l -> db { dao.replaceAll(l) }; status = "Восстановлено (можно отменить)" }.onFailure { status = "Файл копии повреждён" }
    } }

    Column(Modifier.safeDrawingPadding().padding(12.dp)) {
      Text("Расписание", style = MaterialTheme.typography.headlineMedium)
      Row(Modifier.horizontalScroll(rememberScrollState())) {
        "Пн Вт Ср Чт Пт Сб Вс".split(" ").forEachIndexed { i, d -> FilterChip(day == i + 1, { day = i + 1 }, { Text(d) }, Modifier.padding(end = 6.dp)) }
      }
      Row { TextButton({ runCatching { gallery.launch("image/*") }.onFailure { status = "Нет приложения для выбора фото" } }) { Text("Из галереи") }; TextButton({ runCatching { camera.launch(photo) }.onFailure { status = "Камера недоступна" } }) { Text("Камера") } }
      Row {
        TextButton({ export.launch("raspisanie.tsv") }) { Text("Копия") }
        TextButton({ restore.launch(arrayOf("*/*")) }) { Text("Восстановить") }
        TextButton({ val u = undo!!; db { dao.replaceAll(u) } }, enabled = undo != null) { Text("Отменить") }
      }
      if (status.isNotEmpty()) Text(status)
      LazyColumn(Modifier.weight(1f)) {
        itemsIndexed(list) { i, l ->
          Card({ edit = l }, Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
              Text("${i+1}. ${l.name} · каб. ${l.room}"); Text("${hm(l.start)}–${hm(l.end)}")
              Row {
                // при перестановке предметы меняются местами, звонки остаются
                fun swap(o: Lesson) = db { dao.save(listOf(l.copy(name = o.name, room = o.room), o.copy(name = l.name, room = l.room))) }
                TextButton({ swap(list[i-1]) }, enabled = i > 0) { Text("↑") }
                TextButton({ swap(list[i+1]) }, enabled = i < list.lastIndex) { Text("↓") }
                TextButton({ doomed = l }) { Text("Удалить") }
              }
            }
          }
        }
      }
      Button({ val s = list.lastOrNull()?.end?.plus(10) ?: 510; edit = Lesson(day = day, name = "", room = "", start = s, end = s + 45) }, Modifier.fillMaxWidth()) { Text("Добавить урок") }
    }
    doomed?.let { l -> AlertDialog({ doomed = null }, title = { Text("Удалить «${l.name}»?") },
      confirmButton = { TextButton({ db { dao.delete(l) }; doomed = null }) { Text("Удалить") } },
      dismissButton = { TextButton({ doomed = null }) { Text("Отмена") } }) }
    edit?.let { l ->
      var n by remember(l) { mutableStateOf(l.name) }; var r by remember(l) { mutableStateOf(l.room) }
      var a by remember(l) { mutableStateOf(hm(l.start)) }; var z by remember(l) { mutableStateOf(hm(l.end)) }
      val x = l.copy(name = n.trim(), room = r.trim(), start = minutes(a) ?: -1, end = minutes(z) ?: -1)
      val error = problem(x, all)
      AlertDialog({ edit = null },
        confirmButton = { TextButton({ db { dao.save(listOf(x)) }; edit = null }, enabled = error == null) { Text("Сохранить") } },
        dismissButton = { TextButton({ edit = null }) { Text("Отмена") } },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
          error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
          OutlinedTextField(n, { n = it }, label = { Text("Предмет") }); OutlinedTextField(r, { r = it }, label = { Text("Кабинет") })
          OutlinedTextField(a, { a = it }, label = { Text("Начало") }); OutlinedTextField(z, { z = it }, label = { Text("Конец") })
        } })
    }
    imported?.let { rows ->
      // ошибки считаются по каждой строке; верные можно сохранить отдельно
      fun check(replace: Boolean): List<Pair<Draft, String?>> {
        val taken = (if (replace) all.filter { a -> rows.none { (it.day ?: day) == a.day } } else all).toMutableList()
        return rows.map { val x = it.lesson(day); val e = problem(x, taken); if (e == null) taken += x; it to e }
      }
      fun save(replace: Boolean) {
        val res = check(replace); val good = res.filter { it.second == null }.map { it.first.lesson(day) }
        if (good.isEmpty()) return
        val days = good.map { it.day }.toSet()
        val keep = all.filter { !replace || it.day !in days }
        db { dao.replaceAll(keep + good) }
        imported = res.filter { it.second != null }.map { it.first }.ifEmpty { null }
      }
      AlertDialog({ imported = null }, title = { Text("Проверьте строки") },
        confirmButton = { Column {
          TextButton({ save(false) }) { Text("Добавить верные") }
          TextButton({ save(true) }) { Text("Заменить дни из фото") }
        } },
        dismissButton = { TextButton({ imported = null }) { Text("Отмена") } },
        text = { LazyColumn {
          itemsIndexed(check(false)) { i, (r, error) ->
            fun set(v: Draft?) { imported = rows.toMutableList().also { if (v == null) it.removeAt(i) else it[i] = v }.ifEmpty { null } }
            Column {
              Text("День: " + "Пн Вт Ср Чт Пт Сб Вс".split(" ")[(r.day ?: day) - 1])
              OutlinedTextField(r.name, { set(r.copy(name = it)) }, label = { Text("Предмет") })
              OutlinedTextField(r.room, { set(r.copy(room = it)) }, label = { Text(if (r.room.isEmpty()) "Кабинет не найден" else "Кабинет") })
              OutlinedTextField(r.start, { set(r.copy(start = it)) }, label = { Text("Начало") })
              OutlinedTextField(r.end, { set(r.copy(end = it)) }, label = { Text("Конец") })
              error?.let { Text("При добавлении: $it", color = MaterialTheme.colorScheme.error) }
              TextButton({ set(null) }) { Text("Убрать строку") }
            }
          }
        } })
    }
  }
}
