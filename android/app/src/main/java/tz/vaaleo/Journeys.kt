package tz.vaaleo

import android.app.NotificationManager
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.navigation.compose.*
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import tz.vaaleo.R.string.*

@Composable
fun formattedTime(iso: String): String {
    val locale = LocalStrings.current.resources.configuration.locales[0]
    val short = java.time.format.FormatStyle.MEDIUM
    return if (iso.contains('T'))
        LocalDateTime.parse(iso)
            .format(
                java.time.format.DateTimeFormatter.ofLocalizedDateTime(
                        short,
                        java.time.format.FormatStyle.SHORT,
                    )
                    .withLocale(locale)
            )
    else
        LocalDate.parse(iso)
            .format(java.time.format.DateTimeFormatter.ofLocalizedDate(short).withLocale(locale))
}

@Composable
fun Gaps(items: List<Piece>, rules: ContextRules) {
    val types = items.filter(rules::allows).map { it.kind }
    if (3 !in types) Text(s(needShoes))
    if (2 !in types && (0 !in types || 1 !in types))
        Text(
            s(
                when {
                    0 in types -> needBottom
                    1 in types -> needTop
                    else -> needBody
                }
            )
        )
    else if (3 in types) Text(s(enough))
}

// A new key clears the old result synchronously so dirty or deleted pieces
// are never actionable while a large wardrobe is being ranked.
@Composable
private fun rank(
    items: List<Piece>,
    rules: ContextRules,
    logs: List<Record> = emptyList(),
    pins: Set<String> = emptySet(),
    avoid: Set<String> = emptySet(),
): List<Look>? =
    key(items, rules, logs, pins, avoid) {
        val result by
            produceState<List<Look>?>(null) {
                value =
                    withContext(Dispatchers.Default) {
                        Engine.suggest(items, rules, logs, pins, avoid)
                    }
            }
        if (result == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        result
    }

@Composable
fun Today(
    vm: Model,
    items: List<Piece>,
    logs: List<Record>,
    rules: ContextRules,
    closet: () -> Unit,
) {
    var locked by rememberSaveable { mutableStateOf(setOf<String>()) }
    var avoid by rememberSaveable { mutableStateOf(setOf<String>()) }
    var index by remember(rules, items, logs) { mutableIntStateOf(0) }
    val valid = locked.intersect(items.filter(rules::allows).map { it.id }.toSet())
    if (valid != locked) {
        Text(s(unlocked))
    }
    var reason by rememberSaveable { mutableStateOf("") }
    var request by rememberSaveable { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val looks = rank(items, rules, logs, valid, avoid) ?: return
    val look = looks.getOrNull(index % maxOf(1, looks.size))
    val day = LocalDate.now().toString()
    logs
        .firstOrNull()
        ?.takeIf { !it.worn }
        ?.let { r -> Action(s(undoPass)) { vm.write { vm.dao.remove(r) } } }
    logs
        .firstOrNull { it.worn && it.date == day }
        ?.let { r ->
            Text(items.filter { r.contains(it.id) }.joinToString { it.name })
            Action(s(undo)) { vm.write { vm.dao.remove(r) } }
        }
    if (locked.isNotEmpty() || avoid.isNotEmpty())
        Action(s(clearLocks)) {
            locked = emptySet()
            avoid = emptySet()
        }
    if (look == null) {
        if (avoid.isNotEmpty() || valid.isNotEmpty()) Text(s(noSwap)) else Gaps(items, rules)
        Action(s(wardrobe)) { closet() }
        return
    }
    val reasons = s(why).split("|")
    Text(look.reasons.map { reasons[it] }.ifEmpty { listOf(s(basic)) }.joinToString(" · "))
    fun swap(p: Piece) {
        avoid = avoid + p.id
        locked = (look.ids - p.id).toSet()
        index = 0
    }
    look.pieces.forEach { p ->
        Tile(p)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action(s(if (p.id in valid) unlock else pin)) {
                locked = if (p.id in valid) valid - p.id else valid + p.id
            }
            if (p.id !in valid) Action(s(replace)) { swap(p) }
        }
    }
    val extras = items.filter { it.kind >= 4 && rules.allows(it) && it.id !in valid }
    if (extras.isNotEmpty()) {
        var open by remember { mutableStateOf(false) }
        Box {
            Action(s(optionalPieces)) { open = true }
            DropdownMenu(open, { open = false }) {
                extras.forEach { extra ->
                    DropdownMenuItem(
                        { Text(extra.name) },
                        {
                            val replaceIds =
                                items.filter { it.kind == extra.kind }.map { it.id }.toSet()
                            locked = (valid - replaceIds) + extra.id
                            avoid = avoid - extra.id
                            open = false
                        },
                    )
                }
            }
        }
    }
    val ids = look.ids.sorted().joinToString(",")
    fun record(worn: Boolean, reason: String) =
        Record(if (worn) day + ids else uuid(), ids, day, worn, reason, rules.occasion.toString())
    if (logs.none { it.key == day + ids })
        Action(s(wear), true) { vm.write { vm.dao.log(record(true, "")) } }
    if (looks.size > 1) Action(s(another)) { index = (index + 1) % looks.size }

    Field(rejection, reason) { reason = it }
    Action(s(reject)) {
        vm.write {
            vm.dao.log(record(false, reason))
            reason = ""
        }
    }

    Field(assistant, request) { request = it }
    fun refine(kind: Int) {
        val p = look.pieces.find { it.kind == kind && it.id !in valid }
        failed = p == null
        if (p != null) swap(p)
    }
    fun localKind(text: String) =
        when {
            Regex("dress|gauni|kanzu|kanga|kitenge", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 2
            Regex("shoes|viatu|sandals|sneakers|loafers|boots", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 3
            Regex("top|shirt|shati|blauzi", RegexOption.IGNORE_CASE).containsMatchIn(text) -> 0
            Regex("bottom|skirt|trousers|suruali|sketi", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 1
            Regex("layer|jacket|koti|sweta", RegexOption.IGNORE_CASE).containsMatchIn(text) -> 4
            Regex("accessory|scarf|hijab|mtandio|kipambo|bag|mkoba", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 5
            else -> -1
        }
    val settings = LocalContext.current.prefs()
    Action(s(local)) {
        val query = request.trim()
        if (query.isEmpty()) {
            failed = true
        } else if (BuildConfig.API.isNotEmpty() && settings.getBoolean("online", false)) {
            vm.write {
                val remote = runCatching { infer(query, false, settings) }.getOrNull()
                val chosen = if (remote != null && remote in 0..5) remote else localKind(query)
                refine(chosen)
            }
        } else {
            refine(localKind(query))
        }
    }
    if (failed) Text(s(noSwap))
}

@Composable
fun Editor(
    a: MainActivity,
    vm: Model,
    old: Piece?,
    shop: Boolean,
    items: List<Piece>,
    logs: List<Record>,
    rules: ContextRules,
    done: () -> Unit,
) {
    var p by rememberSaveable { mutableStateOf(old ?: Piece()) }
    var ambiguous by remember { mutableStateOf(false) }
    var review by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    fun discard() {
        if (!saved && p.photo.isNotEmpty() && p.photo != old?.photo) a.photo(p.photo).delete()
        a.camera().delete()
    }
    DisposableEffect(Unit) { onDispose { if (!a.isChangingConfigurations && !saved) discard() } }
    fun load(uri: android.net.Uri) {
        vm.write {
            val name = withContext(Dispatchers.IO) { a.compress(uri) }
            discard()
            p = p.copy(photo = name)
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(::load) }
    val camera =
        rememberLauncherForActivityResult(TakePicture()) {
            if (it) load(android.net.Uri.fromFile(a.camera())) else a.camera().delete()
        }
    BackHandler {
        if (review) review = false
        else {
            discard()
            done()
        }
    }
    Page {
        Title(s(if (shop) shopping else if (old == null) add else edit))
        if (!review) {
            Text(s(photoNotice))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(s(take)) {
                    runCatching {
                            camera.launch(
                                FileProvider.getUriForFile(a, "tz.vaaleo.files", a.camera())
                            )
                        }
                        .onFailure { vm.error.value = true }
                }
                Action(s(pick)) {
                    picker.launch(
                        androidx.activity.result.PickVisualMediaRequest(PickVisualMedia.ImageOnly)
                    )
                }
            }
            if (p.photo.isNotEmpty()) {
                Tile(p)
                Action(s(noPhoto)) {
                    discard()
                    p = p.copy(photo = "")
                }
                if (
                    BuildConfig.API.isNotEmpty() &&
                        LocalContext.current.prefs().getBoolean("online", false)
                )
                    Action(s(sendPhoto)) {
                        vm.write {
                            val image = p.photo
                            val encoded =
                                withContext(Dispatchers.IO) {
                                    android.util.Base64.encodeToString(
                                        a.photo(image).readBytes(),
                                        android.util.Base64.NO_WRAP,
                                    )
                                }
                            val kind = infer(encoded, true, a.prefs())
                            if (p.photo == image) {
                                ambiguous = kind == 9
                                if (kind in 0..5) p = p.copy(kind = kind)
                            }
                        }
                    }
            }
            if (ambiguous) Text(s(unclear))
            Field(nameField, p.name) { p = p.copy(name = it) }
            Choices(category, kinds, p.kind) { p = p.copy(kind = it) }
            Field(colour, p.color) { p = p.copy(color = it) }
            Choices(pattern, patterns, p.print) { p = p.copy(print = it) }
            Choices(warmthLabel, warmths, p.warmth) { p = p.copy(warmth = it) }
            Choices(formality, levels, p.dress) { p = p.copy(dress = it) }
            Choices(coverageLabel, coverages, p.coverage) { p = p.copy(coverage = it) }
            Field(cost, p.price) { p = p.copy(price = it.filter(Char::isDigit).take(12)) }
            if (!shop) Choices(availability, states, p.status) { p = p.copy(status = it) }
        } else {
            Tile(p)
            p.price.toLongOrNull()?.let { amount ->
                val locale = LocalStrings.current.resources.configuration.locales[0]
                Text(
                    s(purchaseDetail) +
                        " · " +
                        java.text.NumberFormat.getIntegerInstance(locale).format(amount)
                )
            }
            var occasion by rememberSaveable { mutableIntStateOf(rules.occasion) }
            var code by rememberSaveable { mutableIntStateOf(rules.code) }
            Choices(shopScope, events, occasion) { occasion = it }
            Choices(shopCode, levels, code) { code = it }
            if (rules.covered) Text(s(coverageRequired))
            val scope = rules.copy(occasion = occasion, code = code)
            val available = items.filter(scope::allows)
            val matches = rank(available + p, scope, pins = setOf(p.id)) ?: return@Page
            val similar = available.filter { Engine.similar(p, it) }
            Title(
                s(
                    when {
                        !scope.allows(p) -> outsideFilters
                        items.isEmpty() -> insufficient
                        available.isEmpty() -> emptyAvailable
                        similar.isNotEmpty() -> similarLabel
                        p.kind >= 4 && matches.isNotEmpty() -> optionalCount
                        matches.size < 2 -> limited
                        else -> useful
                    }
                )
            )
            similar.forEach { Text(it.name + " · " + it.color) }
            Text(s(countLabel) + " " + matches.size)
            matches.take(4).forEach {
                Text(it.pieces.filter { it.id != p.id }.joinToString(" + ") { it.name })
            }
            if (!Engine.complete(available, scope)) {
                if (matches.isNotEmpty()) Text(s(fills)) else Gaps(available, scope)
            }
            Action(s(edit)) { review = false }
        }
        if (p.name.isNotBlank())
            Action(s(if (shop && !review) analyse else if (shop) purchase else save), true) {
                if (shop && !review) review = true
                else
                    vm.write {
                        vm.dao.save(
                            p.copy(name = p.name.trim(), updated = System.currentTimeMillis())
                        )
                        saved = true
                        if (old != null && old.photo != p.photo && old.photo.isNotEmpty())
                            a.photo(old.photo).delete()
                        done()
                    }
            }
        else Text(s(requiredName))
        Action(s(cancelLabel)) {
            discard()
            done()
        }
        if (old != null) {
            Text(s(historyLabel))
            logs.filter { it.contains(p.id) && it.worn }.forEach { Text(formattedTime(it.date)) }
            Action(s(if (deleting) confirmDelete else deleteLabel)) {
                if (!deleting) deleting = true
                else
                    vm.write {
                        vm.dao.remove(old)
                        discard()
                        if (old.photo.isNotEmpty()) a.photo(old.photo).delete()
                        done()
                    }
            }
        }
    }
}

@Composable
fun Planning(vm: Model, plans: List<Plan>, items: List<Piece>, rules: ContextRules) {
    Title(s(planning))
    var p by rememberSaveable { mutableStateOf(Plan()) }
    var invalid by remember { mutableStateOf(false) }
    plans.forEach { plan ->
        Text(
            plan.label + " · " + formattedTime(plan.start) + " " + plan.city,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            s(events).split("|")[plan.occasion] +
                " · " +
                s(if (plan.outside) outsideLabel else indoors)
        )
        if (plan.notes.isNotBlank()) Text(plan.notes)
        val ctx = rules.copy(occasion = plan.occasion, code = plan.code, hot = null)
        val looks = rank(items, ctx) ?: return@forEach
        if (looks.isEmpty()) Gaps(items, ctx)
        else {
            val start = LocalDate.parse(plan.start.take(10))
            val days = ChronoUnit.DAYS.between(start, LocalDate.parse(plan.end)).toInt() + 1
            val pack = linkedSetOf<Piece>()
            repeat(days) { i ->
                val parts = looks[i % looks.size].pieces
                pack.addAll(parts)
                Text(
                    formattedTime(start.plusDays(i.toLong()).toString()) +
                        " · " +
                        parts.joinToString(" + ") { it.name }
                )
            }
            Text(s(packing) + " · " + pack.joinToString { it.name })
        }
        Action(s(planEdit)) { p = plan.copy(start = plan.start.replace('T', ' ')) }
        Action(s(deleteLabel)) {
            vm.write {
                vm.dao.remove(plan)
                if (p.id == plan.id) p = Plan()
            }
        }
    }
    if (BuildConfig.CALENDAR)
        CalendarImport { selected ->
            p = Plan(label = selected.title, start = selected.start)
            invalid = false
        }
    Field(planTitle, p.label) { p = p.copy(label = it) }
    val activity = LocalContext.current
    fun pickDate(initial: LocalDate, result: (LocalDate) -> Unit) {
        android.app
            .DatePickerDialog(
                activity,
                { _, year, month, day -> result(LocalDate.of(year, month + 1, day)) },
                initial.year,
                initial.monthValue - 1,
                initial.dayOfMonth,
            )
            .show()
    }
    Action(s(dayTrip)) {
        pickDate(LocalDate.now()) { day ->
            android.app
                .TimePickerDialog(
                    activity,
                    { _, h, m ->
                        p = p.copy(start = day.atTime(h, m).toString().replace('T', ' '))
                    },
                    8,
                    0,
                    true,
                )
                .show()
        }
    }
    Field(startLabel, p.start) { p = p.copy(start = it) }
    Action(s(chooseEnd)) {
        pickDate(runCatching { LocalDate.parse(p.start.take(10)) }.getOrDefault(LocalDate.now())) {
            p = p.copy(end = it.toString())
        }
    }
    Field(endLabel, p.end) { p = p.copy(end = it) }
    Field(location, p.city) { p = p.copy(city = it) }
    Choices(event, events, p.occasion) { p = p.copy(occasion = it) }
    Choices(formality, levels, p.code) { p = p.copy(code = it) }
    CheckRow(outsideLabel, p.outside) { p = p.copy(outside = it) }
    Field(notesLabel, p.notes) { p = p.copy(notes = it) }
    if (invalid) Text(s(invalidDate))
    Action(s(save), true) {
        val parsed =
            runCatching {
                    val date = LocalDateTime.parse(p.start.trim().replace(' ', 'T'))
                    val end =
                        LocalDate.parse(p.end.trim().ifBlank { date.toLocalDate().toString() })
                    require(
                        p.label.isNotBlank() &&
                            date > LocalDateTime.now() &&
                            ChronoUnit.DAYS.between(date.toLocalDate(), end) in 0..13
                    )
                    p.copy(start = date.toString(), end = end.toString())
                }
                .getOrNull()
        invalid = parsed == null
        if (parsed != null)
            vm.write {
                vm.dao.save(parsed)
                p = Plan()
            }
    }
}

@Composable
fun Settings(a: MainActivity, vm: Model) {
    val prefs = a.prefs()
    var hour by rememberSaveable { mutableIntStateOf(prefs.getInt("hour", -1)) }
    var deniedFlag by remember { mutableStateOf(false) }
    fun update(h: Int) {
        deniedFlag =
            h >= 0 && !a.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        hour = if (deniedFlag) -1 else h
        prefs.edit { putInt("hour", hour) }
        a.schedule()
    }
    val ask = rememberLauncherForActivityResult(RequestPermission()) { update(hour) }
    Choices(remind, hours, if (hour < 0) 0 else hour - 4) {
        hour = if (it == 0) -1 else it + 4
        if (
            hour >= 0 &&
                android.os.Build.VERSION.SDK_INT >= 33 &&
                !a.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        )
            ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        else update(hour)
    }
    if (deniedFlag) Text(s(denied))
    Text(s(privacy))
    val export =
        rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
            if (uri != null)
                vm.write {
                    withContext(Dispatchers.IO) {
                        val data = org.json.JSONObject().put("version", 1)
                        for ((table, name) in
                            listOf(
                                "Piece" to "wardrobe",
                                "Plan" to "plans",
                                "Record" to "history",
                            )) {
                            val rows = org.json.JSONArray()
                            vm.db.query("SELECT * FROM " + table, null).use { cursor ->
                                while (cursor.moveToNext()) {
                                    val row = org.json.JSONObject()
                                    cursor.columnNames.forEachIndexed { i, key ->
                                        if (key != "photo") row.put(key, cursor.getString(i))
                                    }
                                    rows.put(row)
                                }
                            }
                            data.put(name, rows)
                        }
                        data.put("settings", org.json.JSONObject(prefs.all - "installation"))
                        checkNotNull(a.contentResolver.openOutputStream(uri)).bufferedWriter().use {
                            it.write(data.toString())
                        }
                    }
                }
        }
    Action(s(exportLabel)) { export.launch("VaaLeo.json") }
    Text(s(helpLabel))
    var feedback by rememberSaveable { mutableStateOf("") }
    Field(feedbackLabel, feedback) { feedback = it }
    var confirm by remember { mutableStateOf(false) }
    Action(s(if (confirm) confirmDelete else resetLabel)) {
        if (!confirm) confirm = true
        else {
            update(-1)
            a.getSystemService(android.app.ActivityManager::class.java).clearApplicationUserData()
        }
    }
}
