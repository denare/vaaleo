package tz.vaaleo

import androidx.activity.compose.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.edit
import java.time.*
import kotlinx.coroutines.*
import tz.vaaleo.R.string.*
import android.app.NotificationManager
import androidx.activity.result.contract.ActivityResultContracts.*
import java.time.temporal.ChronoUnit

@Composable fun Me(title:String,push:(String)->Unit,panel:(String)->Unit){
 Page{
 Header(title)
 Column(Modifier.background(palette.surface,corner).padding(horizontal=12.dp)){
 SettingsRow(s(prefsTitle),icon=Symbol.Filter){push("style")}
 SettingsRow(s(planning),icon=Symbol.Calendar){push("plans")}
 SettingsRow(s(historyLabel),icon=Symbol.Clock){push("history")}
 SettingsRow(s(remind),icon=Symbol.Bell){push("reminder")}
 }
 Column(Modifier.background(palette.surface,corner).padding(horizontal=12.dp)){
 SettingsRow(s(language),icon=Symbol.Globe){panel("language")}
 SettingsRow(s(theme),icon=Symbol.Moon){panel("appearance")}
 SettingsRow(s(privacyTitle),icon=Symbol.Privacy){push("privacy")}
 }
 DividerLine()
 SettingsRow(s(feedbackTitle),icon=Symbol.Chat){push("feedback")}
 }
}

@Composable fun Reminder(a:MainActivity){
 Hint(s(approx))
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

}
@Composable fun Privacy(a:MainActivity,vm:Model,online:Boolean,setOnline:(Boolean)->Unit,analytics:Boolean,setAnalytics:(Boolean)->Unit,backAction:()->Unit){
 val prefs=a.prefs()
 val scope=rememberCoroutineScope()
 var confirm by rememberSaveable{mutableStateOf(false)}
 var auto by remember{mutableStateOf(prefs.getBoolean("autoPhoto",false))}
 Page{
 Header(s(privacyTitle),backAction)
 if(BuildConfig.API.isNotEmpty()){
 Hint(s(onlineNotice))
 CheckRow(cloudOpt,online){setOnline(it);if(!it)auto=false}
 if(online){
 Hint(s(autoNotice))
 CheckRow(autoPhoto,auto){auto=it;prefs.edit{putBoolean("autoPhoto",it)}}
 }
 DividerLine()
 Hint(s(analyticsNotice))
 CheckRow(analyticsOpt,analytics){setAnalytics(it)}
 DividerLine()
 }
 Text(s(privacy))
    val export =
        rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
            if (uri != null)
                vm.write {
                    withContext(Dispatchers.IO) {
                        val data = org.json.JSONObject().put("version", 3)
                        for ((table, name) in
                            listOf(
                                "Piece" to "wardrobe",
                                "Plan" to "plans",
                                "Record" to "history",
                                "PreferenceSignal" to "preferences",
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
                        data.put("settings", org.json.JSONObject(prefs.exportSettings()))
                        checkNotNull(a.contentResolver.openOutputStream(uri)).bufferedWriter().use {
                            it.write(data.toString())
                        }
                    }
                }
        }
    Action(s(exportLabel)) { export.launch("VaaLeo.json") }

 SettingsRow(s(resetLabel),danger=true){confirm=true}
 }
 if(confirm)Confirm(s(deleteAllAsk),s(confirmDelete),{confirm=false}){
 scope.launch{
 runCatching{withTimeout(2000){deleteAnalyticsRecord(prefs)}}
 prefs.edit{putInt("hour",-1)}
 a.schedule()
 Photos.evictAll()
 a.getSystemService(android.app.ActivityManager::class.java).clearApplicationUserData()
 }
 }
}
@Composable fun ColumnScope.History(vm:Model,logs:List<Record>,items:List<Piece>,backAction:()->Unit){
 Header(s(historyLabel),backAction)
 if(logs.isEmpty())Hint(s(noLogs))
 val byId=remember(items){items.associateBy{it.id}}
 LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)){
 items(logs,key={it.key}){record->
 val pieces=record.ids.split(",").mapNotNull{byId[it]}.sortedBy{it.kind}
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){
 Text(formattedTime(record.date),style=MaterialTheme.typography.titleMedium)
 Hint(if(record.worn)words(events).getOrNull(record.context.toIntOrNull()?:0).orEmpty()else s(passed))
 }
 TextButton({vm.write{vm.dao.remove(record,vm.settings.value.limits)}}){Text(s(undo))}
 }
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){pieces.forEach{Photo(it,Modifier.weight(1f).height(104.dp))}}
 Text(pieces.joinToString(" · "){it.name})
 if(record.reason.isNotBlank())Hint(record.reason)
 DividerLine()
 }
 }
 }
}
@Composable fun ColumnScope.Plans(plans:List<Plan>,backAction:()->Unit,editor:(Plan)->Unit,open:(Plan)->Unit){
 Header(s(planning),backAction)
 LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)){
 if(plans.isEmpty())item{Column(Modifier.fillMaxWidth().padding(vertical=64.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)){
 Glyph(Symbol.Calendar,56,palette.primary);Title(s(noPlans),true)
 }}
 items(plans,key={it.id}){p->
 Row(Modifier.fillMaxWidth().clickable{open(p)}.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
 Box(Modifier.background(palette.primaryContainer,corner).padding(14.dp)){Glyph(Symbol.Calendar,tint=palette.primary)}
 Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
 Text(p.label,style=MaterialTheme.typography.titleMedium)
 Hint(formattedTime(p.start))
 }
 Glyph(Symbol.Next,20)
 }
 DividerLine()
 }
 }
 Column(Modifier.padding(vertical=12.dp)){
 Action(s(newEvent),true,Symbol.Plus){editor(Plan())}
 if(BuildConfig.CALENDAR)CalendarImport{
 val guessed=AssistantEngine.detectOccasion(it.title).let{o->if(o in 0..10)o else 0}
 editor(Plan(label=it.title,start=it.start.replace(' ','T'),occasion=guessed))
 }
 }
}
@Composable fun ColumnScope.PlanForm(vm:Model,initial:Plan,backAction:()->Unit,done:()->Unit){
 val new=initial.start.isBlank()
 val day=LocalDate.now().plusDays(1)
 var p by rememberSaveable{mutableStateOf(if(new)initial.copy(start=day.atTime(8,0).toString())else initial)}
 var tripEnabled by rememberSaveable{mutableStateOf(p.end!=""&&p.end!=p.start.take(10))}
 var expanded by rememberSaveable{mutableStateOf(p.notes.isNotBlank()||p.city.isNotBlank()||p.outside)}
 var invalid by rememberSaveable{mutableStateOf(false)}
 val owner=LocalContext.current
 val locale=LocalStrings.current.resources.configuration.locales[0]
 val activity=android.view.ContextThemeWrapper(owner,if(palette.background.luminance()<.5f)android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert).apply{applyOverrideConfiguration(android.content.res.Configuration().apply{setLocale(locale)})}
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

 Header(s(if(initial.end.isBlank())newEvent else planEdit),backAction)
 Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Field(planTitle,p.label){p=p.copy(label=it);invalid=false}
 val start=LocalDateTime.parse(p.start)
 SettingsRow(s(startLabel),formattedTime(p.start),Symbol.Calendar){
 pickDate(start.toLocalDate()){day->
 android.app.TimePickerDialog(activity,{_,h,m->
 p=p.copy(start=day.atTime(h,m).toString(),end=if(!tripEnabled)"" else p.end);invalid=false
 },start.hour,start.minute,true).show()
 }
 }
 CheckRow(trip,tripEnabled){tripEnabled=it;p=p.copy(end=if(it) start.toLocalDate().plusDays(1).toString() else "")}
 if(tripEnabled)SettingsRow(s(endLabel),formattedTime(p.end),Symbol.Calendar){
 pickDate(LocalDate.parse(p.end)){p=p.copy(end=it.toString());invalid=false}
 }
 DividerLine()
 Choices(event,events,p.occasion){p=p.copy(occasion=it)}
 Choices(formality,levels,p.code){p=p.copy(code=it)}
 SettingsRow(s(if(expanded)less else more),arrow=Symbol.Down){expanded=!expanded}
 if(expanded){
 Field(location,p.city){p=p.copy(city=it)}
 CheckRow(outsideLabel,p.outside){p=p.copy(outside=it)}
 Field(notesLabel,p.notes){p=p.copy(notes=it)}
 }
 }
 if(invalid) Text(s(if(p.label.isBlank())planTitle else invalidDate),color=palette.error)
 Box(Modifier.padding(vertical=10.dp)){Action(s(save),true){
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

 done()
 }
 }}
}
@Composable fun ColumnScope.PlanDetail(vm:Model,p:Plan,items:List<Piece>,rules:ContextRules,backAction:()->Unit,editor:(Plan)->Unit,today:()->Unit){
 var prompt by remember{mutableStateOf(false)}
 val context=rules.copy(occasion=p.occasion,code=p.code,hot=null)
 val looks=rank(items,context)
 val start=LocalDate.parse(p.start.take(10))
 val days=ChronoUnit.DAYS.between(start,LocalDate.parse(p.end)).toInt()+1
 val daily=if(looks.isNullOrEmpty())emptyList()else List(days){looks[it%looks.size]}
 val pack=daily.flatMap{it.pieces}.distinctBy{it.id}
 var packed by rememberSaveable{mutableStateOf(listOf<String>())}
 Header(p.label,backAction){IconTap(Symbol.More,s(moreOptions)){prompt=true}}
 LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)){
 item{
 Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
 Text(formattedTime(p.start)+(if(days>1)" – "+formattedTime(p.end)else ""),fontWeight=bold)
 Hint(listOf(words(events)[p.occasion],s(if(p.outside)outsideLabel else indoors),p.city).filter{it.isNotBlank()}.joinToString(" · "))
 if(p.notes.isNotBlank())Text(p.notes)
 Hint(s(unknownWeather))
 }
 }
 if(looks==null)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
 else if(looks.isEmpty())item{Gaps(items,context)}
 else{
 itemsIndexed(daily){i,look->
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
 if(days>1)Title(formattedTime(start.plusDays(i.toLong()).toString()),true)
 OutfitComposition(look)
 Hint(look.pieces.joinToString(" · "){it.name})
 }
 }
 item{Title(s(packing),true)}
 items(pack,key={it.id}){item->
 val checked=item.id in packed
 Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clickable{packed=if(checked)packed-item.id else packed+item.id},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 Photo(item,Modifier.size(48.dp));Text(item.name,Modifier.weight(1f));Checkbox(checked,null)
 }
 }
 }
 item{Action(s(planEdit),true){editor(p)};Action(s(useContext),click=today)}
 }
 if(prompt)Confirm(s(deletePlan),s(confirmDelete),{prompt=false}){vm.write{vm.dao.remove(p);backAction()}}
}
