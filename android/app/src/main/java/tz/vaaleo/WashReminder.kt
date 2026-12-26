package tz.vaaleo

import android.app.*
import android.content.*
import androidx.core.content.edit
import androidx.room.Room
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

fun SharedPreferences.laundry() = LaundrySettings(
    categoryLimits.mapIndexed { i, n -> getInt("limit$i", n) },
    getStringSet("washDays", emptySet()).orEmpty().map { it.toInt() }.toSet(),
    getInt("washMinute", 480), getInt("pile", 5), getInt("low", 2)
)

fun Context.configureWash(s: LaundrySettings) {
    prefs().edit {
        s.limits.forEachIndexed { i, n -> putInt("limit$i", n) }
        putStringSet("washDays", s.days.map { it.toString() }.toSet())
        putInt("washMinute", s.minute)
        putInt("low", s.low)
        putInt("pile", s.pile)
        remove("later")
    }
    getSystemService(NotificationManager::class.java).cancel(NOTICE)
    scheduleWash()
}

private const val CHECK = "tz.vaaleo.WASH"
private const val LATER = "tz.vaaleo.LATER"
private const val NOTICE = 42

private fun Context.action(name: String) = PendingIntent.getBroadcast(this, NOTICE,
    Intent(this, WashReminder::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE)

fun Context.scheduleWash(recover: Boolean = false) {
    val alarm = getSystemService(AlarmManager::class.java)
    val token = action(CHECK)
    val now = ZonedDateTime.now()
    val settings = prefs().laundry()
    val lastDue = prefs().getLong("washDue", 0)
    val late = now.toInstant().toEpochMilli() - lastDue
    val next = if (recover && late in 0..3600000L && now.dayOfWeek.value in settings.days)
        now.plusSeconds(2) else nextWashReminder(now, settings, prefs().getLong("later", 0))
    prefs().edit { putLong("washDue", next?.toInstant()?.toEpochMilli() ?: 0) }
    if (next == null) {
        alarm.cancel(token)
        getSystemService(NotificationManager::class.java).cancel(NOTICE)
    } else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), token)
}

fun Context.washMessage(items: List<Piece>, logs: List<Record>, settings: LaundrySettings): String {
    val waiting = items.filter { !it.archived && !it.initial && it.status == NEEDS_WASHING }
    val low = supply(items, logs, settings, System.currentTimeMillis()).firstOrNull { stock ->
        (waiting.any { it.kind == stock.kind } && stock.count <= settings.low) || (stock.days ?: 99) <= 2
    }
    return buildList {
        if (waiting.size >= settings.pile) add(getString(R.string.waitingCount, waiting.size))
        if (low != null) {
            add(getString(R.string.lowCount, getString(R.string.kinds).split("|")[low.kind], low.count))
            low.days?.let { add(getString(R.string.estimateDays, it)) }
        }
    }.joinToString(" ")
}

class WashReminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val prefs = c.prefs()
        val manager = c.getSystemService(NotificationManager::class.java)
        val now = ZonedDateTime.now()
        if (i.action == LATER) {
            manager.cancel(NOTICE)
            val later = now.plusHours(1).let { if (it.hour >= 21) it.plusDays(1).withHour(7) else it }
            prefs.edit { putLong("later", later.toInstant().toEpochMilli()) }
        }
        val snooze = prefs.getLong("later", 0)
        val time = now.toInstant().toEpochMilli()
        val due = snooze in 1..time
        if (due && i.action == CHECK) prefs.edit { remove("later") }
        c.scheduleWash(recover = i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED)
        val settings = prefs.laundry()
        if (i.action != CHECK || settings.days.isEmpty() || snooze > time ||
            (!due && now.dayOfWeek.value !in settings.days) || !manager.areNotificationsEnabled() ||
            !shouldNotify(now, prefs.getLong("washSent", 0), due)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val local = c.localized()
                val db = Room.databaseBuilder(c, Store::class.java, "closet")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
                val message = try {
                        val dao = db.closet()
                        local.washMessage(dao.pieces().first(), dao.records().first(), settings)
                    } finally { db.close() }
                if (message.isBlank() || settings != prefs.laundry()) return@launch
                if (!due && message == prefs.getString("washSummary", "") &&
                    time - prefs.getLong("washSent", 0) < 6 * 86400000L) return@launch
                manager.createNotificationChannel(NotificationChannel("laundry",
                    local.getString(R.string.laundry), NotificationManager.IMPORTANCE_DEFAULT))
                val open = PendingIntent.getActivity(c, NOTICE,
                    Intent(c, MainActivity::class.java).setAction(CHECK), PendingIntent.FLAG_IMMUTABLE)
                manager.notify(NOTICE, Notification.Builder(c, "laundry")
                    .setSmallIcon(android.R.drawable.ic_menu_today).setContentTitle(local.getString(R.string.laundry))
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setContentText(message).setStyle(Notification.BigTextStyle().bigText(message))
                    .setAutoCancel(true).setContentIntent(open)
                    .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,
                        local.getString(R.string.snoozeWash), c.action(LATER)).build()).build())
                prefs.edit { putLong("washSent", time); putString("washSummary", message) }
            } finally { pending.finish() }
        }
    }
}
