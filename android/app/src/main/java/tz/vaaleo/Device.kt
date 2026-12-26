package tz.vaaleo

import android.app.*
import android.content.*
import android.graphics.*
import android.net.Uri
import androidx.lifecycle.*
import androidx.room.Room
import java.io.File
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class Model(app: Application) : AndroidViewModel(app) {
    val db =
        Room.databaseBuilder(app, Store::class.java, "closet")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    val dao = db.closet()
    val settings = MutableStateFlow(app.prefs().laundry())
    fun configure(value: LaundrySettings) {
        settings.value = value
        getApplication<Application>().configureWash(value)
    }
    val items = dao.pieces().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val plans = dao.plans().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history = dao.records().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val signals = dao.signals().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        if (settings.value.days.isNotEmpty()) app.scheduleWash(recover = true)
        val cutoff = System.currentTimeMillis() - 86_400_000
        viewModelScope.launch(Dispatchers.IO) {
            val used = dao.pieces().first().map { it.photo }.toSet()
            app.photo("")
                .listFiles()
                ?.filter { it.name !in used && it.lastModified() < cutoff }
                ?.forEach { it.delete() }
            if (app.camera().lastModified() < cutoff) app.camera().delete()
        }
    }

    val error = MutableStateFlow(false)
    val busy = MutableStateFlow(false)

    fun write(block: suspend () -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                block()
                val app = getApplication<Application>()
                if (settings.value.days.isNotEmpty()) {
                    val message = app.localized().washMessage(dao.pieces().first(), dao.records().first(), settings.value)
                    if (message != app.prefs().getString("washSummary", "")) {
                        app.getSystemService(NotificationManager::class.java).cancel(42)
                    }
                }
            } catch (e: Exception) {
                error.value = true
            } finally {
                busy.value = false
            }
        }
    }
}

fun Context.camera() = File(cacheDir, "camera/input.jpg").apply { parentFile?.mkdirs() }

fun Context.photo(name: String) = File(filesDir, "pieces/$name")

fun Context.compress(uri: Uri): String {
    val bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) {
            decoder,
            info,
            _ ->
            val w = info.size.width
            val h = info.size.height
            val size = maxOf(w, h)
            require(size in 1..16000)
            if (size > 960) {
                val scale = 960.0 / size
                decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    val file = photo(uuid() + ".jpg")
    file.parentFile?.mkdirs()
    try {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it)) }
    } catch (failure: Exception) {
        file.delete()
        throw failure
    } finally {
        bitmap.recycle()
    }
    return file.name
}

fun Context.prefs() = getSharedPreferences("settings", Context.MODE_PRIVATE)

fun nextReminder(now: ZonedDateTime, hour: Int, afterTrigger: Boolean): ZonedDateTime {
    val next = now.withHour(hour).withMinute(0).withSecond(0).withNano(0)
    return if (afterTrigger || next <= now) next.plusDays(1) else next
}

fun Context.schedule(afterTrigger: Boolean = false) {
    val alarm = getSystemService(AlarmManager::class.java)
    val action =
        PendingIntent.getBroadcast(
            this,
            0,
            Intent(this, Morning::class.java).setAction("tz.vaaleo.MORNING"),
            PendingIntent.FLAG_IMMUTABLE,
        )
    alarm.cancel(action)
    val hour = prefs().getInt("hour", -1)
    if (hour < 0) return
    val now = ZonedDateTime.now()
    val next = nextReminder(now, hour, afterTrigger)
    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), action)
}

class Morning : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        c.schedule(i.action == "tz.vaaleo.MORNING")
        if (i.action != "tz.vaaleo.MORNING" || c.prefs().getInt("hour", -1) < 0) return
        val manager = c.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel("today", "VaaLeo", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open =
            PendingIntent.getActivity(
                c,
                0,
                Intent(c, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
        manager.notify(
            1,
            Notification.Builder(c, "today")
                .setSmallIcon(android.R.drawable.ic_menu_today)
                .setContentTitle("VaaLeo")
                .setContentText(c.localized().getString(R.string.morning))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
    }
}

fun Context.localized(): Context =
    createConfigurationContext(
        android.content.res.Configuration(resources.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag(prefs().getString("lang", "en")!!))
        }
    )
