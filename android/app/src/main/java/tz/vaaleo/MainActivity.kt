package tz.vaaleo

import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import android.os.Bundle
import androidx.activity.*
import androidx.navigation.compose.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.*
import androidx.lifecycle.compose.*
import androidx.lifecycle.Lifecycle
import java.time.format.FormatStyle
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity(){
 private val vm by viewModels<Model>()
 override fun onCreate(savedInstanceState:Bundle?){
 super.onCreate(savedInstanceState)
 // Repair older opt-outs that left the installation credential behind.
 if(!prefs().getBoolean("online",false) && prefs().contains("installation_key")) prefs().setCloudConsent(false)
 val bars=SystemBarStyle.auto(0,0){prefs().getBoolean("dark",resources.configuration.uiMode and 0x30 == 0x20)}
 enableEdgeToEdge(bars,bars)
 setContent{
 VaaTheme(prefs().getBoolean("dark",isSystemInDarkTheme())){
 CompositionLocalProvider(LocalStrings provides remember{localized()}){Home(vm,this)}
 }
 }
 }
}
@Composable fun BottomTabs(labels:List<String>,route:String,go:(Int)->Unit){
 val dock=RoundedCornerShape(24.dp)
 Column(Modifier.navigationBarsPadding().padding(horizontal=12.dp,vertical=6.dp)
 .shadow(5.dp,dock).background(palette.surface.copy(alpha=.96f),dock).border(1.dp,palette.outlineVariant,dock)){
 Row(Modifier.fillMaxWidth().padding(4.dp),verticalAlignment=Alignment.CenterVertically){
 labels.forEachIndexed{i,t->
 val selected=route=="$i"
 val ink=if(selected)palette.primary else palette.onSurfaceVariant
 Column(Modifier.weight(if(i==1)1.24f else 1f).heightIn(min=52.dp).clip(RoundedCornerShape(18.dp)).background(if(selected)palette.primaryContainer else Color.Transparent).selectable(selected,role=Role.Tab){go(i)}.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp,Alignment.CenterVertically)){
 Glyph(listOf(Symbol.House,Symbol.Hanger,Symbol.CheckBag,Symbol.User)[i],24,ink,strong=selected)
 Text(t,color=ink,style=MaterialTheme.typography.labelMedium,fontWeight=if(selected)bold else FontWeight.Medium,textAlign=androidxTextCenter)
 }
 }
 }
 }
}
private val androidxTextCenter=androidx.compose.ui.text.style.TextAlign.Center

@Composable fun Home(vm:Model,a:MainActivity){
 val pref=a.prefs()
 val nav=rememberNavController()
 val route=nav.currentBackStackEntryAsState().value?.destination?.route?:"0"
 val items by vm.items.collectAsStateWithLifecycle()
 val washing by vm.settings.collectAsStateWithLifecycle()
 val plans by vm.plans.collectAsStateWithLifecycle()
 val logs by vm.history.collectAsStateWithLifecycle()
 val signals by vm.signals.collectAsStateWithLifecycle()
 val error by vm.error.collectAsStateWithLifecycle()
 val busy by vm.busy.collectAsStateWithLifecycle()
 var occasion by rememberSaveable{mutableIntStateOf(0)}
 var code by rememberSaveable{mutableIntStateOf(0)}
 var city by remember{mutableStateOf(pref.getString("city","").orEmpty())}
 var online by remember{mutableStateOf(pref.getBoolean("online",false)&&BuildConfig.API.isNotEmpty())}
 var analytics by remember{mutableStateOf(pref.getBoolean("analytics",false)&&BuildConfig.API.isNotEmpty())}
 var favorite by remember{mutableStateOf(pref.getString("favorite","").orEmpty())}
 var covered by remember{mutableStateOf(pref.getBoolean("covered",false))}
 var weather by remember{mutableStateOf<Weather?>(null)}
 var now by remember{mutableLongStateOf(System.currentTimeMillis())}
 var refresh by remember{mutableIntStateOf(0)}
 var sheet by rememberSaveable{mutableStateOf("")}
 var draftPlan by rememberSaveable{mutableStateOf(Plan())}
 val snackbar=remember{SnackbarHostState()}
 val coroutine=rememberCoroutineScope()
 val strings=LocalStrings.current
 fun toast(label:Int,undoAction:(()->Unit)?=null){
 coroutine.launch{
 if(label==unlocked && snackbar.currentSnackbarData?.visuals?.actionLabel!=null)return@launch
 snackbar.currentSnackbarData?.dismiss()
 val result=snackbar.showSnackbar(strings.getString(label),if(undoAction==null)null else strings.getString(undo),duration=SnackbarDuration.Short)
 if(result==SnackbarResult.ActionPerformed)undoAction?.invoke()
 }
 }
 LaunchedEffect(error){if(error){vm.error.value=false;toast(failure)}}
 LifecycleEventEffect(Lifecycle.Event.ON_RESUME){now=System.currentTimeMillis()}
 LaunchedEffect(Unit){while(true){delay(60000);now=System.currentTimeMillis()}}
 val current=weather?.takeIf{it.city==city}
 // Refresh only while viewing Today, at most once per fifteen minutes on failure.
 LaunchedEffect(online,city,refresh,now/900000,route=="0"){
 if(online && route=="0" && city.isNotBlank() && current?.fresh(now)!=true){
 val requested=city
 val result=runCatching{forecast(requested.trim())}.getOrNull()
 ensureActive()
 if(result!=null&&city==requested&&online)weather=result.copy(city=requested)
 }
 }
 LaunchedEffect(analytics,now/3600000){
 if(analytics && BuildConfig.API.isNotEmpty()){
 runCatching{sendAnalyticsPing(pref)}
 }
 }
 val freshWeather=current?.takeIf{it.fresh(now)}
 val learnedMap=remember(signals){signals.associate{it.key to it.score}}
 val rules=ContextRules(
 occasion=occasion,
 code=code,
 covered=covered,
 favorite=favorite,
 hot=freshWeather?.hot,
 rainy=freshWeather?.rainy?:false,
 humid=freshWeather?.humid?:false,
 windy=freshWeather?.windy?:false,
 coolEvening=freshWeather?.coolEvening?:false,
 learned=learnedMap,
 )
 val tabs=words(destinations)
 fun push(path:String){nav.navigate(path){launchSingleTop=true}}
 fun go(i:Int){
 // Today is already on the stack. Restoring it can reopen the tab just popped.
 nav.navigate("$i"){popUpTo("0"){saveState=route in listOf("0","1","2","3")};launchSingleTop=true;restoreState=i!=0}
 }
 fun backToRoot(){nav.popBackStack()}
 fun lang(value:String){pref.edit{putString("lang",value)};a.recreate()}
 fun setOnline(value:Boolean){
 online=value
 pref.setCloudConsent(value)
 if(!value)weather=null
 }
 fun setAnalytics(value:Boolean){
 analytics=value
 pref.setAnalyticsConsent(value)
 if(!value){
 coroutine.launch{runCatching{deleteAnalyticsRecord(pref)}}
 }
 }
 var requestedKind by rememberSaveable{mutableIntStateOf(-1)}
 fun addItem(){requestedKind=-1;sheet="add"}
 fun planEditor(p:Plan){draftPlan=p;push("planEdit")}
 fun context(o:Int,c:Int){occasion=o;code=c}
 fun showContext(){sheet="context"}
 fun showCity(){sheet="city"}
 fun chooseCity(value:String){
 city=value;weather=null;refresh++
 pref.edit{putString("city",value)}
 sheet=if(value.isNotBlank()&&!online&&BuildConfig.API.isNotEmpty())"allow" else ""
 }
 val session=rememberLookSession()
 LaunchedEffect(Unit){if(a.intent.action=="tz.vaaleo.WASH"){a.intent.action=null;go(1)}}
 val looks=rank(items,rules,logs,session.valid(items,rules))
 val studio=remember(items,rules,logs,looks,session.selection,session.pins,session.onePiece){
 // Keep a valid displayed selection mounted while a new ranking is computed.
 if(looks==null && (session.selection.isEmpty() || session.selection.any{id->items.none{it.id==id && rules.allows(it)}})) null
 else Studio(items,rules,logs,looks.orEmpty(),session.selection,session.valid(items,rules),session.onePiece)
 }
 val look=studio?.look
 Scaffold(containerColor=palette.background,snackbarHost={SnackbarHost(snackbar)},bottomBar={
 if(pref.contains("lang")&&route in listOf("0","1","2","3")) BottomTabs(tabs,route,::go)
 }){pad->
 Column(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding().padding(horizontal=inset)){
 if(!pref.contains("lang")){
 Page{
 Spacer(Modifier.height(36.dp));Brand();ClosetArt(Modifier.padding(vertical=24.dp))
 Title(s(tagline));Hint(s(intro));Spacer(Modifier.height(16.dp))
 Action(s(kiswahili),true){lang("sw")};Action(s(english)){lang("en")}
 }
 }else{
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 NavHost(nav,"0",enterTransition={fadeIn(tween(180)) + slideInVertically(tween(180)){it/40}},exitTransition={fadeOut(tween(150))}){
 composable("0"){
 Today(vm,items,logs,plans,rules,session,studio,city,current,now,::showCity,::showContext,{requestedKind=it;sheet="add"},::push,::toast){go(1)}
 }
 composable("1"){Column(Modifier.fillMaxSize()){Wardrobe(items,logs,rules,::addItem,::push,vm,washing,freshWeather){toast(washUpdated)}}}
 composable("2"){ShopEntry(items,::addItem){push("editor/shop/"+it)}}
 composable("3"){Me(tabs[3],::push){sheet=it}}
 composable("detail/{id}"){entry->
 items.find{it.id==entry.arguments?.getString("id")}?.let{p->Detail(a,vm,p,logs,::backToRoot){push("editor/"+p.id+"/manual")}}
 }
 composable("editor/{id}/{source}"){entry->
 val id=entry.arguments?.getString("id")
 val old=items.find{it.id==id}
 if(old!=null || id=="new" || id=="shop")
 Column(Modifier.fillMaxSize()){Editor(a,vm,old,id=="shop",entry.arguments?.getString("source").orEmpty(),items,rules,if(id=="new")requestedKind else -1,::backToRoot){
 toast(saved)
 if(old!=null || id=="new"&&requestedKind>=0)backToRoot() else go(1) }
 }
 }
 composable("swap"){
 Column(Modifier.fillMaxSize()){Swap(session,look,items,rules,logs,::backToRoot)}
 }
 composable("ask"){Column(Modifier.fillMaxSize()){Assistant(session,look,items,rules,logs,freshWeather?.summary.orEmpty(),::context,::backToRoot)}}
 composable("insights"){
 Page{
 Header(s(insights),::backToRoot)
 WashSummary(items,logs,washing)
 Choices(event,events,occasion){occasion=it}
 Choices(formality,levels,code){code=it}
 Gaps(items,rules)
 var budget by rememberSaveable{mutableStateOf(pref.getString("budget","").orEmpty())}
 Field(note,budget){budget=it;pref.edit{putString("budget",it)}}
 Action(s(add),true){addItem()}
 }
 }
 composable("style"){
 Page{
 Header(s(prefsTitle),::backToRoot)
 SettingsRow(s(location),city.ifBlank{s(noCity)},Symbol.Cloud,click=::showCity)
 Field(prefer,favorite){favorite=it;pref.edit{putString("favorite",it)}}
 CheckRow(coverageRequired,covered){covered=it;pref.edit{putBoolean("covered",it)}}
 DividerLine()
 Title(s(learnedTitle),true)
 if(signals.isEmpty())Hint(s(noLearned))
 else{
 signals.take(8).forEach{sig->
 val label=sig.key.removePrefix("color:").removePrefix("style:").let{k->if(k.startsWith("item:"))items.find{it.id==k.removePrefix("item:")}?.name?:k else k}
 Hint("$label (${if(sig.score>0)"+" else ""}${sig.score})")
 }
 Action(s(resetLearned)){vm.write{vm.dao.clearSignals()}}
 }
 }
 }
 composable("privacy"){Privacy(a,vm,online,::setOnline,analytics,::setAnalytics,::backToRoot)}
 composable("history"){Column(Modifier.fillMaxSize()){History(vm,logs,items,::backToRoot)}}
 composable("reminder"){Page{Header(s(remind),::backToRoot);Reminder(a)}}
 composable("feedback"){Page{Header(s(feedbackTitle),::backToRoot);Hint(s(helpLabel));var message by rememberSaveable{mutableStateOf("")};Field(feedbackLabel,message){message=it}}}
 composable("plans"){Column(Modifier.fillMaxSize()){Plans(plans,::backToRoot,::planEditor){push("plan/"+it.id)}}}
 composable("planEdit"){Column(Modifier.fillMaxSize()){PlanForm(vm,draftPlan,::backToRoot){toast(saved);backToRoot()}}}
 composable("plan/{id}"){entry->
 plans.firstOrNull{it.id==entry.arguments?.getString("id")}?.let{p->
 Column(Modifier.fillMaxSize()){PlanDetail(vm,p,items,rules,::backToRoot,::planEditor){context(p.occasion,p.code);go(0)}}
 }
 }
 }
 }
 }
 }
 val dismiss={sheet=""}
 when(sheet){
 "add"->PhotoSourceSheet(s(add),dismiss){dismiss();push("editor/new/"+it)}
 "city"->Sheet(s(noCity),dismiss){
 val cityList=words(cities)
 var custom by rememberSaveable{mutableStateOf(if(city in cityList)"" else city)}
 cityList.forEach{t->SettingsRow(t,selected=t==city,arrow=if(city==t)Symbol.Tick else null){chooseCity(t)}}
 DividerLine()
 Field(customCity,custom){custom=it}
 if(custom.isNotBlank())Action(s(save),true){chooseCity(custom.trim())}
 if(current!=null)Hint(current.label)
 if(online&&city.isNotBlank())Action(s(sendCity)){chooseCity(city)}
 if(!online&&BuildConfig.API.isNotEmpty()&&city.isNotBlank())Action(s(cloudOpt)){sheet="allow"}
 Action(s(if(city.isEmpty())skip else clear)){chooseCity("")}
 }
 "allow"->Confirm(s(onlineNotice),s(allow),dismiss,false){setOnline(true)}
 "context"->ContextSheet(occasion,code,dismiss,::context)
 "language"->Selection(s(language),listOf(s(english),s(kiswahili)),if(pref.getString("lang","")=="sw")1 else 0,dismiss){lang(if(it==0)"en" else "sw")}
 "appearance"->Selection(s(theme),words(modes),if(!pref.contains("dark"))2 else if(pref.getBoolean("dark",false))1 else 0,dismiss){
 pref.edit{if(it==2)remove("dark") else putBoolean("dark",it==1)};a.recreate()
 }
 }
}
@Composable fun Brand(){Text("VaaLeo",color=palette.primary,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold)}
@Composable fun ContextSheet(occasion:Int,code:Int,dismiss:()->Unit,choose:(Int,Int)->Unit){
 Sheet(s(event),dismiss){
 words(events).forEachIndexed{i,t->SettingsRow(t,selected=i==occasion,arrow=if(i==occasion)Symbol.Tick else null){choose(i,code);dismiss()}}
 DividerLine()
 Choices(formality,levels,code){choose(occasion,it);dismiss()}
 }
}

