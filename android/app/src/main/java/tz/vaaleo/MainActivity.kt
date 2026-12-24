package tz.vaaleo

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.core.content.edit
import androidx.navigation.compose.*
import java.time.*
import kotlinx.coroutines.*
import tz.vaaleo.R.string.*

internal val LocalStrings =
    staticCompositionLocalOf<android.content.Context> { error("Missing locale") }

class MainActivity : ComponentActivity() {
    private val vm by viewModels<Model>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBars =
            prefs()
                .getBoolean(
                    "dark",
                    resources.configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
                        android.content.res.Configuration.UI_MODE_NIGHT_YES,
                )
        val bars =
            SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ) {
                darkBars
            }
        enableEdgeToEdge(bars, bars)
        setContent {
            val dark = prefs().getBoolean("dark", isSystemInDarkTheme())
            val palette =
                if (dark)
                    darkColorScheme(
                        primary = Color(0xffa2d4b7),
                        surface = Color(0xff15231d),
                        background = Color(0xff15231d),
                    )
                else
                    lightColorScheme(
                        primary = Color(0xff164d39),
                        surface = Color(0xfffaf9f4),
                        background = Color(0xfffaf9f4),
                        onSurface = Color(0xff162c23),
                        surfaceVariant = Color(0xffe8eee6),
                    )
            MaterialTheme(colorScheme = palette) {
                CompositionLocalProvider(LocalStrings provides localized()) { Home(vm, this) }
            }
        }
    }
}

@Composable fun s(id: Int) = LocalStrings.current.getString(id)

@Composable
fun Title(label: String) {
    Text(label, fontFamily = FontFamily.Serif, fontSize = 29.sp, lineHeight = 34.sp)
}

@Composable
fun Action(label: String, primary: Boolean = false, click: () -> Unit) {
    if (primary) Button(click, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(label) }
    else OutlinedButton(click, Modifier.heightIn(min = 48.dp)) { Text(label) }
}

@Composable
fun Field(id: Int, value: String, change: (String) -> Unit) {
    OutlinedTextField(
        value,
        { change(it.take(100)) },
        Modifier.fillMaxWidth(),
        label = { Text(s(id)) },
        singleLine = true,
    )
}

@Composable
fun Choices(label: Int, list: Int, index: Int, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val words = s(list).split("|")
    Box {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(s(label) + "   ·   " + words[index], Modifier.weight(1f))
            Text("⌄")
        }
        DropdownMenu(open, { open = false }) {
            words.forEachIndexed { i, word ->
                DropdownMenuItem(
                    { Text(word) },
                    {
                        select(i)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
fun Tile(p: Piece, click: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val photo by
        produceState<ImageBitmap?>(null, p.photo) {
            value =
                withContext(Dispatchers.IO) {
                    if (p.photo.isEmpty()) null
                    else
                        BitmapFactory.decodeFile(
                                ctx.photo(p.photo).path,
                                BitmapFactory.Options().apply { inSampleSize = 4 },
                            )
                            ?.asImageBitmap()
                }
        }
    Surface(
        Modifier.fillMaxWidth()
            .then(if (click == null) Modifier else Modifier.clickable(onClick = click)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(70.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                photo?.let {
                    Image(it, p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
                    ?: Text(
                        p.name.take(1).uppercase(),
                        fontSize = 26.sp,
                        fontFamily = FontFamily.Serif,
                    )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOf(s(kinds).split("|")[p.kind], p.color, s(states).split("|")[p.status])
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                )
            }
        }
    }
}

@Composable
fun Home(vm: Model, a: MainActivity) {
    val pref = a.prefs()
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: "0"
    val items by vm.items.collectAsState()
    val plans by vm.plans.collectAsState()
    val logs by vm.history.collectAsState()
    val error by vm.error.collectAsState()
    val busy by vm.busy.collectAsState()
    var occasion by rememberSaveable { mutableIntStateOf(0) }
    var code by rememberSaveable { mutableIntStateOf(0) }
    var city by rememberSaveable { mutableStateOf(pref.getString("city", "")!!) }
    var online by rememberSaveable { mutableStateOf(pref.getBoolean("online", false)) }
    var favorite by rememberSaveable { mutableStateOf(pref.getString("favorite", "")!!) }
    var covered by rememberSaveable { mutableStateOf(pref.getBoolean("covered", false)) }
    var weather by remember { mutableStateOf<Weather?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60000)
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(online, city) {
        val requested = city.trim()
        if (
            online &&
                BuildConfig.API.isNotEmpty() &&
                requested.isNotEmpty() &&
                (weather == null || weather?.city != city || !weather!!.fresh())
        ) {
            val updated = runCatching { forecast(requested) }.getOrNull()
            if (updated != null && pref.getBoolean("online", false) && city.trim() == requested)
                weather = updated.copy(city = city)
        }
    }
    val rules =
        ContextRules(
            occasion,
            code,
            covered,
            favorite,
            weather?.takeIf { it.city == city && it.fresh(now) }?.hot,
        )
    val tabs = s(destinations).split("|")
    fun go(i: Int) {
        nav.navigate("$i") {
            popUpTo("0")
            launchSingleTop = true
        }
    }
    fun lang(value: String) {
        pref.edit { putString("lang", value) }
        a.recreate()
    }
    Scaffold(
        bottomBar = {
            if (pref.contains("lang") && route in listOf("0", "1", "2", "3"))
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            route == "$i",
                            { go(i) },
                            icon = {
                                Icon(
                                    androidx.compose.ui.res.painterResource(
                                        listOf(
                                            R.drawable.sun,
                                            R.drawable.closet,
                                            R.drawable.bag,
                                            R.drawable.profile,
                                        )[i]
                                    ),
                                    null,
                                )
                            },
                            label = {
                                Text(
                                    t,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            },
                            colors =
                                NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                        )
                    }
                }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(horizontal = 20.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "VaaLeo",
                Modifier.padding(top = 14.dp),
                color = MaterialTheme.colorScheme.primary,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (error) Action(s(failure)) { vm.error.value = false }
            if (!pref.contains("lang")) {
                Page {
                    Spacer(Modifier.height(28.dp))
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(170.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                androidx.compose.ui.res.painterResource(R.drawable.closet),
                                null,
                                Modifier.size(106.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Title(s(tagline))
                    Text(s(intro))
                    Action(s(kiswahili), true) { lang("sw") }
                    Action(s(english)) { lang("en") }
                }
            } else
                NavHost(nav, "0") {
                    composable("0") {
                        Page {
                            Title(tabs[0])
                            Text(
                                city.ifBlank { s(noCity) } +
                                    " · " +
                                    (weather?.takeIf { it.city == city && it.fresh(now) }?.label
                                        ?: s(noWeather))
                            )
                            plans
                                .firstOrNull { it.start >= LocalDateTime.now().toString() }
                                ?.let {
                                    Action(it.label + " · " + formattedTime(it.start)) {
                                        occasion = it.occasion
                                        code = it.code
                                    }
                                }
                            Choices(event, events, occasion) { occasion = it }
                            Choices(formality, levels, code) { code = it }
                            if (items.isEmpty()) {
                                Text(s(starter))
                                Action(s(add), true) { nav.navigate("edit/new") }
                                Action(s(skip)) { go(3) }
                            } else Today(vm, items, logs, rules) { go(1) }
                        }
                    }
                    composable("1") {
                        var search by rememberSaveable { mutableStateOf("") }
                        var status by rememberSaveable { mutableIntStateOf(0) }
                        var fits by rememberSaveable { mutableStateOf(false) }
                        val types = s(kinds).split("|")
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Title(tabs[1])
                            Action(s(add), true) { nav.navigate("edit/new") }
                            Field(find, search) { search = it }
                            Choices(availability, filters, status) { status = it }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                item { CheckRow(contextFilter, fits) { fits = it } }
                                item { Action(s(insights)) { nav.navigate("insights") } }
                                if (items.isEmpty()) item { Text(s(noItems)) }
                                items(
                                    items.filter { p ->
                                        (!fits || rules.allows(p)) &&
                                            (p.name + " " + p.color + " " + types[p.kind]).contains(
                                                search,
                                                true,
                                            ) &&
                                            (status == 0 ||
                                                p.status == status - 1 ||
                                                status == 5 &&
                                                    logs.none { it.worn && it.contains(p.id) })
                                    },
                                    key = { it.id },
                                ) { p ->
                                    Tile(p) { nav.navigate("edit/" + p.id) }
                                }
                            }
                        }
                    }
                    composable("edit/{id}") { entry ->
                        val id = entry.arguments?.getString("id")
                        val old = items.find { it.id == id }
                        if (old != null || id == "new")
                            Editor(a, vm, old, false, items, logs, rules) { go(1) }
                    }
                    composable("2") { Editor(a, vm, null, true, items, logs, rules) { go(1) } }
                    composable("insights") {
                        Page {
                            Title(s(insights))
                            Choices(event, events, occasion) { occasion = it }
                            Choices(formality, levels, code) { code = it }
                            Gaps(items, rules)
                            var budget by rememberSaveable {
                                mutableStateOf(pref.getString("budget", "")!!)
                            }
                            Field(note, budget) {
                                budget = it
                                pref.edit { putString("budget", it) }
                            }
                            Action(s(back)) { nav.popBackStack() }
                        }
                    }
                    composable("3") {
                        Page {
                            Title(tabs[3])
                            Action(s(planning), true) { nav.navigate("plans") }
                            Field(location, city) {
                                city = it
                                weather = null
                                pref.edit { putString("city", it) }
                            }
                            if (BuildConfig.API.isEmpty()) Text(s(offlineMode))
                            if (BuildConfig.API.isNotEmpty()) {
                                Text(s(cloudNotice))
                                Text(s(cities))
                                CheckRow(cloudOpt, online) {
                                    online = it
                                    if (!it) pref.edit { remove("installation") }
                                    pref.edit { putBoolean("online", it) }
                                    weather = null
                                }
                                if (online)
                                    Action(s(sendCity)) {
                                        vm.write {
                                            val requested = city.trim()
                                            val updated = forecast(requested)
                                            if (
                                                pref.getBoolean("online", false) &&
                                                    city.trim() == requested
                                            )
                                                weather = updated.copy(city = city)
                                        }
                                    }
                            }
                            Field(prefer, favorite) {
                                favorite = it
                                pref.edit { putString("favorite", it) }
                            }
                            CheckRow(coverageRequired, covered) {
                                covered = it
                                pref.edit { putBoolean("covered", it) }
                            }
                            Action(s(language)) {
                                lang(if (pref.getString("lang", "en") == "sw") "en" else "sw")
                            }
                            val dark = isSystemInDarkTheme()
                            Action(s(theme)) {
                                pref.edit { putBoolean("dark", !pref.getBoolean("dark", dark)) }
                                a.recreate()
                            }
                            Settings(a, vm)
                        }
                    }
                    composable("plans") {
                        Page {
                            Planning(vm, plans, items, rules)
                            Action(s(back)) { nav.popBackStack() }
                        }
                    }
                }
        }
    }
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun CheckRow(id: Int, on: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                on,
                role = androidx.compose.ui.semantics.Role.Checkbox,
                onValueChange = change,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(on, null)
        Spacer(Modifier.width(12.dp))
        Text(s(id))
    }
}
