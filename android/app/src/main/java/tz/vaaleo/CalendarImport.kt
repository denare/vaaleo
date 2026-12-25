package tz.vaaleo

import android.Manifest.permission.READ_CALENDAR
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.provider.CalendarContract.Instances
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.*
import kotlinx.coroutines.*

internal data class CalendarChoice(val title: String, val start: String)

internal fun Context.upcoming(now: Long = System.currentTimeMillis()): List<CalendarChoice> {
    val uri = Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(uri, now)
    ContentUris.appendId(uri, now + 30L * 86400000)
    val result = mutableListOf<CalendarChoice>()
    contentResolver
        .query(
            uri.build(),
            arrayOf(Instances.TITLE, Instances.BEGIN),
            "visible=1 AND allDay=0 AND begin>? AND (eventStatus IS NULL OR eventStatus!=2)",
            arrayOf(now.toString()),
            "begin ASC",
        )
        ?.use { cursor ->
            while (result.size < 30 && cursor.moveToNext()) {
                val title = cursor.getString(0)?.trim()?.take(100) ?: continue
                val start =
                    Instant.ofEpochMilli(cursor.getLong(1))
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
                        .withSecond(0)
                        .withNano(0)
                if (title.isNotBlank())
                    result.add(CalendarChoice(title, start.toString().replace('T', ' ')))
            }
        } ?: error("Calendar unavailable")
    return result
}

@Composable
internal fun CalendarImport(select: (CalendarChoice) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choices by remember { mutableStateOf<List<CalendarChoice>?>(null) }
    var message by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<Job?>(null) }
    fun allowed() = context.checkSelfPermission(READ_CALENDAR) == PERMISSION_GRANTED
    var hasPermission by remember { mutableStateOf(allowed()) }
    fun read() {
        message = 0
        pending =
            scope.launch {
                try {
                    val events = withContext(Dispatchers.IO) { context.upcoming() }
                    hasPermission = allowed()
                    if (!hasPermission) message = R.string.calendarDenied
                    else if (events.isEmpty()) message = R.string.calendarEmpty
                    else choices = events
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = R.string.calendarDenied
                } finally {
                    pending = null
                }
            }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = allowed()
        if (!hasPermission) choices = null
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        choices = null
        pending?.cancel()
    }
    val ask =
        rememberLauncherForActivityResult(RequestPermission()) {
            hasPermission = it && allowed()
            if (hasPermission) read() else message = R.string.calendarDenied
        }
    var explain by remember { mutableStateOf(false) }
    if(explain) Confirm(s(R.string.calendarExplain),s(R.string.allow),{explain=false},false){ask.launch(READ_CALENDAR)}
    if (pending == null)
        Action(s(R.string.calendarPick)) {
            hasPermission = allowed()
            if (hasPermission) read() else explain=true
        }
    else LinearProgressIndicator()
    if (message != 0) Text(s(message))
    if (hasPermission || message != 0)
        Action(s(R.string.calendarManage)) {
            context.startActivity(
                Intent(
                    ACTION_APPLICATION_DETAILS_SETTINGS,
                    ("package:" + context.packageName).toUri(),
                )
            )
        }
    DropdownMenu(choices != null, { choices = null }) {
        choices?.forEach { event ->
            DropdownMenuItem(
                text = { Text(event.title + " · " + formattedTime(event.start.replace(' ', 'T'))) },
                onClick = {
                    choices = null
                    hasPermission = allowed()
                    if (hasPermission) select(event) else message = R.string.calendarDenied
                },
            )
        }
    }
}
