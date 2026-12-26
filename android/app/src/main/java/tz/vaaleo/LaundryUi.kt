package tz.vaaleo

import android.app.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.TextStyle
import tz.vaaleo.R.string.*

@Composable
fun NumberRow(label: String, value: Int, min: Int = 1, max: Int = 30, update: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val options = (min..max).map { if (it == 0) s(washDefault) else it.toString() }
    SettingsRow(label, options[value - min], arrow = Symbol.Down) { picking = true }
    if (picking) Selection(label, options, value - min, { picking = false }) { update(it + min) }
}

@Composable
fun WashSettings(vm: Model, settings: LaundrySettings, dismiss: () -> Unit) {
    val c = LocalContext.current
    val locale = LocalStrings.current.resources.configuration.locales[0]
    var deniedPermission by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { deniedPermission = !it }
    Sheet(s(laundry), dismiss) {
        Title(s(washDays), true)
        Hint(s(washQuiet))
        Column {
            DayOfWeek.entries.chunked(4).forEach { week ->
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { day ->
                        val active = day.value in settings.days
                        Pill(day.getDisplayName(TextStyle.SHORT, locale), active) {
                            if (!active && android.os.Build.VERSION.SDK_INT >= 33 &&
                                !c.getSystemService(NotificationManager::class.java).areNotificationsEnabled())
                                ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            vm.configure(settings.copy(days = if (active) settings.days - day.value else settings.days + day.value))
                        }
                    }
                }
            }
        }
        if (deniedPermission) Hint(s(denied))
        val time = LocalTime.ofSecondOfDay(settings.minute * 60L)
        SettingsRow(s(washTime), time.toString()) {
            TimePickerDialog(c, { _, h, m ->
                if (h in 7..20) vm.configure(settings.copy(minute = h * 60 + m))
                else android.widget.Toast.makeText(c, c.localized().getString(washQuiet), android.widget.Toast.LENGTH_LONG).show()
            }, time.hour, time.minute, true).show()
        }
        NumberRow(s(washPile), settings.pile) { vm.configure(settings.copy(pile = it)) }
        NumberRow(s(washLow), settings.low, max = 10) { vm.configure(settings.copy(low = it)) }
        DividerLine()
        Title(s(washLimit), true)
        words(kinds).forEachIndexed { i, label ->
            NumberRow(label, settings.limits[i]) { n ->
                vm.configure(settings.copy(limits = settings.limits.toMutableList().apply { this[i] = n }))
            }
        }
    }
}

@Composable
fun WashInfo(p: Piece, vm: Model) {
    val settings by vm.settings.collectAsState()
    Hint(LocalStrings.current.getString(washStats, p.total, p.sinceWash))
    for ((label, date) in listOf(wornOn to p.lastWorn, washedOn to p.lastWashed)) {
        if (date > 0) Hint(s(label) + " · " + washDate(date))
    }
    NumberRow(s(washLimit) + " · " + p.limit(settings.limits), p.threshold, min = 0) { n ->
        vm.write { vm.dao.save(p.copy(threshold = n)) }
    }
}

@Composable
fun washDate(date: Long) = formattedTime(Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).toLocalDate().toString())

@Composable
fun WashSummary(items: List<Piece>, logs: List<Record>, settings: LaundrySettings) {
    val active = items.filterNot { it.archived }
    val tabs = words(filters)
    Text(listOf(active.size, active.count { it.ready() }, active.count { !it.initial && !it.ready() })
        .mapIndexed { i, n -> tabs[i] + " " + n }.joinToString(" · "))
    val types = words(kinds)
    supply(active, logs, settings, System.currentTimeMillis()).filter { it.days != null }.take(3).forEach {
        Hint(types[it.kind] + " · " + LocalStrings.current.getString(estimateDays, it.days))
    }
    for ((label, date) in listOf(wornOn to { p: Piece -> p.lastWorn }, washedOn to { p: Piece -> p.lastWashed })) {
        val recent = active.filter { date(it) > 0 }.sortedByDescending(date).take(3)
        if (recent.isNotEmpty()) {
            Title(s(label), true)
            recent.forEach { Hint(it.name + " · " + washDate(date(it))) }
        }
    }
}

@Composable
fun DryingHint(w: Weather?) {
    if (w == null || !w.fresh() || w.rainProb !in 0..100 || !w.temp.isFinite()) return
    val suitable = w.temp >= 22 && w.rainProb < 30 && !w.humid && !w.windy
    Hint(LocalStrings.current.getString(washWeather, w.temp.toString(), w.rainProb) +
        " · " + s(if (suitable) washOutdoors else washRain))
}
