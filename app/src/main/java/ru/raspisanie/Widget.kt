package ru.raspisanie
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.*
import android.os.*
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Calendar
import android.graphics.BitmapFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

val tick = MutableStateFlow(0L)
suspend fun refresh(c: Context) { tick.value = System.currentTimeMillis(); ScheduleWidget().updateAll(c); schedule(c) }

// Во время и перед уроками - раз в минуту, иначе один будильник после полуночи или за час до урока
suspend fun schedule(c: Context) {
  val am = c.getSystemService(AlarmManager::class.java)
  val pi = PendingIntent.getBroadcast(c, 0, Intent(c, Ticker::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  // системный список ID: Glance может ещё не успеть записать свой при добавлении виджета
  if (AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, Receiver::class.java)).isEmpty()) { am.cancel(pi); return }
  val now = Calendar.getInstance()
  val today = Db.dao(c).all().first().filter { it.day == (now.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1 }
  val wait = nextWait(today, now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE))
  val at = (System.currentTimeMillis() / 60000 + wait) * 60000
  if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC, at, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
}
class Ticker : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val done = goAsync()
    CoroutineScope(Dispatchers.Default).launch { try { refresh(context.applicationContext) } finally { done.finish() } }
  }
}

class ScheduleWidget : GlanceAppWidget() {
  override val sizeMode = SizeMode.Exact
  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val flow = Db.dao(context).all()
    val initial = flow.first()
    val winter = BitmapFactory.decodeResource(context.resources, R.drawable.winter, BitmapFactory.Options().apply { inScaled = false })
    provideContent {
      val t by tick.collectAsState()
      val all by flow.collectAsState(initial)
      val now = remember(t, all) { Calendar.getInstance() }
      val day = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1
      val sec = now.get(Calendar.HOUR_OF_DAY) * 3600 + now.get(Calendar.MINUTE) * 60 + now.get(Calendar.SECOND)
      val size = LocalSize.current
      val s = minOf(size.width.value / 952f, size.height.value / 458f)
      val today = all.filter { it.day == day }
      val target = today.firstOrNull { sec >= it.start * 60 && sec < it.end * 60 }?.let { it.end * 60 }
        ?: today.firstOrNull { it.start * 60 > sec }?.let { it.start * 60 }
      Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
        Box(GlanceModifier.size((952 * s).dp, (458 * s).dp)) {
          Image(ImageProvider(remember(all, day, sec / 60) { card(all, day, sec, winter) }), "Расписание", GlanceModifier.fillMaxSize())
          if (target != null) Box(GlanceModifier.padding(start = (42 * s).dp, top = (223 * s).dp)) {
            val v = RemoteViews(LocalContext.current.packageName, R.layout.timer)
            v.setChronometer(R.id.t, SystemClock.elapsedRealtime() + (target - sec) * 1000L, null, true)
            v.setChronometerCountDown(R.id.t, true)
            v.setTextViewTextSize(R.id.t, TypedValue.COMPLEX_UNIT_DIP, (if (target - sec >= 3600) 22 else 28) * s)
            AndroidRemoteViews(v, GlanceModifier.size((100 * s).dp, (100 * s).dp))
          }
        }
      }
    }
  }
}
class Receiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget = ScheduleWidget()
  override fun onUpdate(context: Context, m: AppWidgetManager, ids: IntArray) {
    tick.value = System.currentTimeMillis()
    super.onUpdate(context, m, ids)
    context.sendBroadcast(Intent(context, Ticker::class.java))
  }
}
