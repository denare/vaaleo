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
import androidx.compose.ui.semantics.*
import androidx.core.content.edit
import java.time.*
import kotlinx.coroutines.*
import tz.vaaleo.R.string.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager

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
fun rank(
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

        result
    }



@Stable class LookSession{
 var pins by mutableStateOf(listOf<String>())
 var selection by mutableStateOf(listOf<String>())
 var onePiece by mutableStateOf<Boolean?>(null)
 var picked by mutableStateOf("")
 fun valid(items:List<Piece>,rules:ContextRules)=pins.filter{id->items.any{it.id==id && rules.allows(it)}}.toSet()
 fun reset(){onePiece=null;pins=emptyList();selection=emptyList()}
}
@Composable fun rememberLookSession()=rememberSaveable(saver=listSaver<LookSession,Any>(
 save={listOf(ArrayList(it.pins),ArrayList(it.selection),it.picked,it.onePiece?.toString().orEmpty())},
 restore={list->LookSession().apply{pins=(list[0] as List<*>).filterIsInstance<String>();selection=(list[1] as List<*>).filterIsInstance<String>();picked=list[2] as String;onePiece=(list[3] as String).toBooleanStrictOrNull()}}
)){LookSession()}

@Composable internal fun Today(vm:Model,items:List<Piece>,logs:List<Record>,plans:List<Plan>,rules:ContextRules,session:LookSession,studio:Studio?,city:String,weather:Weather?,now:Long,chooseCity:()->Unit,context:()->Unit,addItem:(Int)->Unit,push:(String)->Unit,notify:(Int, (()->Unit)?)->Unit,closet:()->Unit){
 val look=studio?.look
 val time=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
 var panel by rememberSaveable{mutableStateOf("")}
 val dismiss={panel=""}
 var reason by rememberSaveable{mutableStateOf("")}
 val valid=session.valid(items,rules)
 LaunchedEffect(studio){
 if(studio!=null && items.isNotEmpty()){
 session.selection=studio.ids
 session.onePiece=studio.single
 }
 }
 LaunchedEffect(valid){
 if(valid.size!=session.pins.size && items.isNotEmpty()){session.pins=valid.toList();notify(unlocked,null)}
 }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
 Brand()
 Spacer(Modifier.weight(1f))
 if(items.isNotEmpty()) TextButton({push("ask")}){Glyph(Symbol.Chat,19);Spacer(Modifier.width(6.dp));Text(s(local),style=MaterialTheme.typography.bodyMedium,fontWeight=bold)}
 if(look!=null)IconTap(Symbol.More,s(extras)){panel="options"}
 }
 Column{
 Title(words(greet)[when(time.hour){in 5..11->0;in 12..17->1;else->2}])
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Row(Modifier.weight(1f).clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=chooseCity).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Glyph(Symbol.Cloud,20,palette.onSurfaceVariant)
 Hint(when{city.isBlank()->s(noCity);weather==null->city+" · "+s(noWeather);!weather.fresh(now)->city+" · "+s(stale)+" "+formattedTime(Instant.ofEpochMilli(weather.time).atZone(ZoneId.systemDefault()).toLocalDateTime().toString());else->city+" · "+weather.summary},Modifier.weight(1f,false))
 }
 if(items.isNotEmpty())Pill(words(events)[rules.occasion],arrow=true,click=context)
 }
 }
 when{
 items.isEmpty()->{
 ClosetArt(Modifier.padding(horizontal=16.dp,vertical=12.dp))
 Title(s(starter),true);Hint(s(intro));Action(s(add),true,Symbol.Plus){addItem(-1)}
 }
 studio==null->LinearProgressIndicator(Modifier.fillMaxWidth())
 else->{
 OutfitStudio(studio,session,addItem,{if(look==null)push("detail/"+it.id) else {session.picked=it.id;session.selection=studio.ids;push("swap")}},{notify(studioLocked,null)})
 if(look==null){
 Hint(s(if(items.any{!it.ready()}) laundryEmpty else studioEmpty))
 if(valid.isNotEmpty())Action(s(clearLocks)){session.reset()}
 Action(s(wardrobe),click=closet)
 }else{
  val sw=LocalContext.current.prefs().getString("lang","en")=="sw"
 val explanation=remember(look,rules,sw){Engine.explain(look,rules,sw)}
 val day=time.toLocalDate().toString()
 val ids=look.ids.sorted().joinToString(",")
 fun record(isWear:Boolean){
 val r=Record(if(isWear)day+ids else uuid(),ids,day,isWear,if(isWear)"" else reason,rules.occasion.toString())
 vm.write{vm.dao.log(r,vm.settings.value.limits);reason=""
 if(isWear)session.pins=session.pins.filter{id->look.pieces.any{it.id==id && it.sinceWash+1<it.limit(vm.settings.value.limits)}}
 session.selection=if(isWear)look.ids else emptyList()
 notify(if(isWear)worn else passed){vm.write{vm.dao.remove(r,vm.settings.value.limits)}}
 }
 }
 Column{
 if(logs.none{it.key==day+ids}) Action(s(wear),true,Symbol.Hanger){record(true)}
 else Action(s(logged),icon=Symbol.Tick){push("history")}
 Spacer(Modifier.height(6.dp))
 FilledTonalButton({
 val next=studio.another()
 if(next==null)notify(noSwap,null) else session.selection=next
 },Modifier.fillMaxWidth().heightIn(min=48.dp),shape=corner,elevation=ButtonDefaults.filledTonalButtonElevation(defaultElevation=1.dp,pressedElevation=0.dp)){
 Glyph(Symbol.Shuffle,20);Spacer(Modifier.width(8.dp));Text(s(another))
 }
 }
  Text(explanation.headline,style=MaterialTheme.typography.titleMedium)
 if(explanation.uncertain.isNotEmpty()){
  Hint(explanation.uncertain.take(2).joinToString(" · "))
 }
 when(panel){
 "options"->Sheet(s(outfit),dismiss){
 SettingsRow(s(replace),icon=Symbol.Shirt){dismiss();session.picked=look.ids.first();session.selection=look.ids;push("swap")}
 val extras=items.filter{it.kind>=4 && rules.allows(it)}
 if(extras.isNotEmpty())SettingsRow(s(optionalPieces),icon=Symbol.Plus){panel="extras"}
 if(valid.isNotEmpty()||session.selection.isNotEmpty())SettingsRow(s(clearLocks)){session.reset();dismiss()}
 SettingsRow(s(reject)){panel="reject"}
 }
 "extras"->Sheet(s(optionalPieces),dismiss){
 items.filter{it.kind>=4&&rules.allows(it)}.forEach{extra->
 SettingsRow(extra.name,selected=extra.id in look.ids,arrow=if(extra.id in look.ids)Symbol.Tick else null){
 val same=items.filter{it.kind==extra.kind}.map{it.id}.toSet()
 val remove=extra.id in look.ids
 session.pins=if(remove)(valid-same).toList() else (valid-same+extra.id).toList()
 session.selection=(if(remove)look.ids-same else look.ids-same+extra.id).sortedBy{id->items.first{it.id==id}.kind}
 dismiss()
 }
 }
 }
 "reject"->Sheet(s(reject),dismiss){Field(rejection,reason){reason=it};Action(s(reject),true){record(false);dismiss()}}
 }
 }
 }
 }
 plans.firstOrNull{it.start>=time.toLocalDateTime().toString()}?.let{p->
 DividerLine();SettingsRow(p.label,formattedTime(p.start),Symbol.Calendar){push("plan/"+p.id)}
 }
 }
}

@Composable fun ColumnScope.Swap(session:LookSession,look:Look?,items:List<Piece>,rules:ContextRules,logs:List<Record>,backAction:()->Unit){
 Header(s(replace),backAction)
 val p=look?.pieces?.find{it.id==session.picked}?:return
 val alternatives=items.filter{it.kind==p.kind && it.id!=p.id && rules.allows(it)}
 val pinned=p.id in session.pins
 var chosen by rememberSaveable(p.id){mutableStateOf("")}
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 Photo(p,Modifier.size(92.dp))
 Column(Modifier.weight(1f)){
 Text(p.name,style=MaterialTheme.typography.titleMedium)
 TextButton({
 session.pins=if(pinned) session.pins-p.id else session.pins+p.id
 backAction()
 }){Text(s(if(pinned)unlock else pin))}
 }
 }
 Spacer(Modifier.height(20.dp))
 if(!pinned){
 if(alternatives.isEmpty())Hint(s(noSwap))
 else{
 LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
 items(alternatives,key={it.id}){piece->GarmentTile(piece,piece.id==chosen){chosen=piece.id}}
 }
 val selected=alternatives.find{it.id==chosen}?.let{replacement(look,it,rules,logs)}
 Action(s(useItem),true,enabled=selected!=null){selected?.let{session.selection=it.ids;backAction()}}
 }
 }
}

    fun localKind(text: String) =
        when {
            Regex("shoes|viatu|sandals|ndala|sendo|slippers|sneakers|loafers|boots|heels", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 3
            Regex("vazi la juu|top|t-?shirt|tee|polo|shirt|shati|blouse|blauzi|tunic", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 0
            Regex("vazi la chini|bottom|skirt|trousers|suruali|sketi|jeans|chinos|shorts|pants|kaptula", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 1
            Regex("layer|jacket|koti|sweta|sweater|blazer|cardigan|hoodie", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 4
            Regex("accessory|scarf|hijab|mtandio|kipambo|bag|mkoba|belt|mkanda", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 5
            Regex("dress|gauni|kanzu|kanga|kitenge|suti|suit", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) -> 2
            else -> -1
        }

// Save only stable IDs and proposed context, never the wardrobe or image data.
private data class Preview(
 val ids:List<String>,val occasion:Int?,val dress:Int?,val anchor:String?,
 val shopping:Boolean,val apply:Boolean
):java.io.Serializable

@Composable fun ColumnScope.Assistant(session:LookSession,look:Look?,items:List<Piece>,rules:ContextRules,logs:List<Record>,weatherSummary:String,onContext:(Int,Int)->Unit,backAction:()->Unit){
 val prefs=LocalContext.current.prefs()
 val coroutine=rememberCoroutineScope()
 val focus=LocalFocusManager.current
 val swahili=prefs.getString("lang","en")=="sw"
 var query by rememberSaveable{mutableStateOf("")}
 var sent by rememberSaveable{mutableStateOf("")}
 var replyText by rememberSaveable{mutableStateOf("")}
 var matchedIds by rememberSaveable{mutableStateOf(listOf<String>())}
 var preview by rememberSaveable{mutableStateOf<Preview?>(null)}
 var pending by remember{mutableStateOf(false)}
 var requestJob by remember{mutableStateOf<Job?>(null)}
 var offlineFallback by rememberSaveable{mutableStateOf(false)}
 val prompts=words(R.string.prompts)
 val wordsForWedding=words(events)[3]
 val gapsPrompt=s(insights)
 fun sendQuery(text:String){
 if(pending||text.isBlank())return
 focus.clearFocus()
 sent=text.trim();query="";replyText="";matchedIds=emptyList();preview=null;pending=true
 offlineFallback=false
 requestJob=coroutine.launch{
 try{
 val useCloud=BuildConfig.API.isNotEmpty()&&prefs.getBoolean("online",false)
 val remote=if(useCloud){
 runCatching{askAssistantRemote(sent,if(swahili)"sw" else "en",rules.occasion,weatherSummary,prefs)}.getOrNull()
 }else null
 ensureActive()
 offlineFallback=useCloud && remote==null
 val plan=if(remote!=null&&remote.tool!="none")remote else AssistantEngine.detectLocalPlan(sent,items.filter{it.ready()})
 val outcome=withContext(Dispatchers.Default){
 AssistantEngine.execute(plan,look,items,rules,logs,session.pins.toSet(),swahili)
 }
 ensureActive()
 preview=outcome.look?.let{Preview(it.ids,outcome.updatedOccasion,outcome.updatedDress,
 outcome.anchorPin,!outcome.applyToToday,outcome.applyToToday && outcome.toolUsed!="explain_outfit")}
 matchedIds=outcome.matchedPieces.map{it.id}
 replyText=outcome.message
 }finally{pending=false}
 }
 }
 Header(s(local),backAction)
 val scroll=rememberScrollState()
 LaunchedEffect(sent,replyText){scroll.scrollTo(0)}
 Column(Modifier.weight(1f).verticalScroll(scroll),verticalArrangement=Arrangement.spacedBy(12.dp)){
 if(sent.isNotBlank())Text(sent,Modifier.align(Alignment.End).background(palette.primaryContainer,corner).padding(14.dp))
 if(pending){
 LinearProgressIndicator(Modifier.fillMaxWidth())
 TextButton({requestJob?.cancel()}){Text(s(cancelLabel))}
 }else if(replyText.isNotBlank()){
 if(offlineFallback)Hint(s(assistantFallback))
 Text(replyText,Modifier.semantics{liveRegion=LiveRegionMode.Polite})
 }
 else if(sent.isNotBlank())Action(s(retry)){sendQuery(sent)}
 if(matchedIds.isNotEmpty()){
 val found=items.filter{it.id in matchedIds && it.ready()}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){found.take(3).forEach{Photo(it,Modifier.weight(1f).height(96.dp))}}
 }
 val result=preview
 val shown=result?.ids?.mapNotNull{id->items.find{it.id==id && it.ready()}}?:look?.pieces.orEmpty()
 if(result?.shopping==true)Hint(s(studioPreview))
 if(shown.isNotEmpty()){
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
 shown.forEach{Photo(it,Modifier.weight(1f).height(118.dp))}
 }
 if(result?.apply==true){
 val target=rules.copy(occasion=result.occasion?:rules.occasion,code=result.dress?:rules.code)
 val valid=remember(shown,target,result,session.pins){
 result.ids.containsAll(session.pins) && Engine.suggest(shown,target,locked=result.ids.toSet()).isNotEmpty()
 }
 if(valid)Action(s(studioApply),true){
 onContext(target.occasion,target.code)
 session.pins=(session.pins+listOfNotNull(result.anchor?.takeIf{it in result.ids})).distinct()
 session.selection=result.ids
 backAction()
 }else Hint(s(noSwap))
 }
 if(replyText.isBlank())Text(s(askIntro),style=MaterialTheme.typography.titleMedium)
 }
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Pill(words(events)[3]){sendQuery(wordsForWedding)}
 Pill(gapsPrompt){sendQuery(gapsPrompt)}
 look?.pieces.orEmpty().reversed().filter{it.id !in session.pins}.forEach{p->Pill(prompts[p.kind]){sendQuery(prompts[p.kind])}}
 }
 }
 Row(Modifier.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 TextField(query,{query=it.take(100)},Modifier.weight(1f),shape=corner,placeholder={Text(s(assistant))},maxLines=3,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send),keyboardActions=KeyboardActions(onSend={sendQuery(query)}),colors=TextFieldDefaults.colors(unfocusedIndicatorColor=Color.Transparent,focusedIndicatorColor=Color.Transparent,focusedContainerColor=palette.surfaceVariant,unfocusedContainerColor=palette.surfaceVariant))
 FilledIconButton({sendQuery(query)},Modifier.size(48.dp),enabled=!pending&&query.isNotBlank()){Glyph(Symbol.Send,label=s(send))}
 }
}
