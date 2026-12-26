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
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.content.FileProvider
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*

@Composable fun PhotoSourceSheet(title:String,dismiss:()->Unit,choose:(String)->Unit){
 Sheet(title,dismiss){
 Hint(s(photoNotice))
 SettingsRow(s(take),icon=Symbol.Camera){choose("camera")}
 SettingsRow(s(pick),icon=Symbol.Photo){choose("gallery")}
 SettingsRow(s(manual),icon=Symbol.Hanger){choose("manual")}
 }
}
@Composable fun ShopEntry(items:List<Piece>,addItem:()->Unit,start:(String)->Unit){
 Page{
 Header(s(shopping))
 val color=palette.primary
 Box(Modifier.fillMaxWidth().aspectRatio(1.16f).clip(RoundedCornerShape(20.dp)).background(palette.surfaceVariant).clickable(role=Role.Button,onClickLabel=s(take)){start("camera")},contentAlignment=Alignment.Center){
 AlignmentGuide(color)
 Glyph(Symbol.Camera,64,color)
 }
 Text(s(shopIntro),style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(vertical=8.dp))
 Action(s(take),true,Symbol.Camera){start("camera")}
 Action(s(pick),icon=Symbol.Photo){start("gallery")}
 Action(s(manualCheck)){start("manual")}
 if(items.isEmpty()){DividerLine();Hint(s(insufficient));SettingsRow(s(add),icon=Symbol.Plus,click=addItem)}
 }
}

@Composable fun ColumnScope.Editor(a:MainActivity,vm:Model,old:Piece?,shop:Boolean,source:String,items:List<Piece>,rules:ContextRules,requestedKind:Int,backAction:()->Unit,done:()->Unit){
 var p by rememberSaveable{mutableStateOf(old?:Piece(kind=requestedKind.coerceAtLeast(0)))}
 var started by rememberSaveable{mutableStateOf(false)}
 var sourceOpen by rememberSaveable{mutableStateOf(false)}
 var moreOpen by rememberSaveable{mutableStateOf(false)}
 var review by rememberSaveable{mutableStateOf(false)}
 var missing by rememberSaveable{mutableStateOf(false)}
 var consent by rememberSaveable{mutableStateOf(false)}
 var notice by rememberSaveable{mutableIntStateOf(0)}
 var saving by remember{mutableStateOf(false)}
 var loading by remember{mutableStateOf(false)}
 var tagging by remember{mutableStateOf<Job?>(null)}
 val scope=rememberCoroutineScope()
 val pref=a.prefs()
 val online=BuildConfig.API.isNotEmpty()&&pref.getBoolean("online",false)
 val focus=LocalFocusManager.current
 fun remove(file:String=p.photo){
 if(file.isNotEmpty()&&file!=old?.photo){Photos.forget(file);a.photo(file).delete()}
 }
 fun dismiss(){
 if(saving)return
 if(review){review=false;return}
 tagging?.cancel()
 remove()
 a.camera().delete()
 backAction()
 }
 BackHandler{dismiss()}
 fun recognize(){
 val file=p.photo
 notice=0
 tagging=scope.launch{
 try{
 val encoded=withContext(Dispatchers.IO){android.util.Base64.encodeToString(a.photo(file).readBytes(),android.util.Base64.NO_WRAP)}
 ensureActive()
 val tag=recognizeGarment(encoded,pref)
 ensureActive()
 if(p.photo==file&&pref.getBoolean("online",false)){
 if(tag.kind in 0..5){
 p=p.copy(
 kind=if(requestedKind>=0||old!=null)p.kind else tag.kind,
 name=p.name.ifBlank{tag.name},
 subcategory=p.subcategory.ifBlank{tag.subcategory},
 color=p.color.ifBlank{tag.color},
 secondaryColors=p.secondaryColors.ifBlank{tag.secondaryColors},
 print=if(p.print==0)tag.pattern else p.print,
 material=p.material.ifBlank{tag.material},
 warmth=if(p.warmth==0)tag.warmth else p.warmth,
 dress=if(p.dress==0)tag.dress else p.dress,
 style=p.style.ifBlank{tag.style},
 coverage=if(p.coverage==0)tag.coverage else p.coverage,
 weatherFit=p.weatherFit.ifBlank{tag.weatherFit},
 occasions=p.occasions.ifBlank{tag.occasions},
 )
 }else notice=unclear
 }
 }catch(e:CancellationException){throw e}
 catch(e:Exception){notice=failedOnline}
 finally{if(tagging==coroutineContext[Job])tagging=null}
 }
 }
 fun load(uri:android.net.Uri){
 loading=true
 notice=0
 tagging?.cancel()
 scope.launch{
 var file:String?=null
 try{
 withContext(Dispatchers.IO){file=a.compress(uri)}
 ensureActive()
 remove()
 p=p.copy(photo=checkNotNull(file));file=null
 if(online){
 if(pref.getBoolean("autoPhoto",false))recognize()
 else if(!pref.contains("autoPhoto"))consent=true
 }
 }catch(e:CancellationException){throw e}
 catch(e:Exception){notice=photoFailed}
 finally{file?.let{remove(it)};loading=false;a.camera().delete()}
 }
 }
 fun cancelled(){if(p.photo.isEmpty()&&p.name.isBlank()&&old==null)backAction()}
 val picker=rememberLauncherForActivityResult(PickVisualMedia()){if(it!=null)load(it) else cancelled()}
 val camera=rememberLauncherForActivityResult(TakePicture()){
 if(it)load(android.net.Uri.fromFile(a.camera())) else{a.camera().delete();cancelled()}
 }
 fun launch(which:String){
 sourceOpen=false
 runCatching{
 when(which){
 "camera"->{
 val input=a.camera()
 check(!input.exists() || input.delete())
 camera.launch(FileProvider.getUriForFile(a,a.packageName+".files",input))
 }
 "gallery"->picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
 else->{remove();p=p.copy(photo="");notice=0}
 }
 }.onFailure{notice=photoFailed}
 }
 LaunchedEffect(Unit){if(!started){started=true;if(source!="manual")launch(source)}}
 if(consent)Confirm(s(autoNotice),s(allow),{consent=false;pref.edit{putBoolean("autoPhoto",false)}},false){
 pref.edit{putBoolean("autoPhoto",true)};recognize()
 }
 if(sourceOpen)PhotoSourceSheet(s(changePhoto),{sourceOpen=false},::launch)
 val title=s(if(shop)shopping else if(old==null)add else edit)
 fun submit(){
 if(loading||saving||tagging!=null)return
 if(p.name.isBlank()){missing=true;return}
 focus.clearFocus()
 if(shop&&!review){review=true;return}
 if(vm.busy.value)return
 saving=true
 vm.write{
 try{
 vm.dao.edit(p.copy(name=p.name.trim(),color=p.color.trim(),updated=System.currentTimeMillis()),old!=null)
 if(old!=null&&old.photo!=p.photo&&old.photo.isNotEmpty()){Photos.forget(old.photo);a.photo(old.photo).delete()}
 done()
 }finally{saving=false}
 }
 }
 Header(title,::dismiss)
 if(review){
 ShopResult(p,items,rules,::submit,{review=false},{remove();a.camera().delete();backAction()})
 return
 }
 val scroll=rememberScrollState()
 Column(Modifier.weight(1f).verticalScroll(scroll).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
 else if(p.photo.isNotEmpty()){
 Box(Modifier.fillMaxWidth().aspectRatio(1.08f)){
 Photo(p,Modifier.fillMaxWidth().aspectRatio(1.08f),large=true)
 AlignmentGuide(palette.primary)
 if(tagging==null)Surface(Modifier.align(Alignment.BottomEnd).padding(10.dp),shape=corner,color=palette.surface){
 TextButton({sourceOpen=true}){Glyph(Symbol.Camera,20);Spacer(Modifier.width(8.dp));Text(s(changePhoto))}
 }
 }
 if(tagging!=null)Row(verticalAlignment=Alignment.CenterVertically){
 CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
 Text(s(recognizing),Modifier.weight(1f).padding(start=8.dp))
 IconTap(Symbol.Close,s(cancelLabel)){tagging?.cancel();tagging=null}
 }
 }else SettingsRow(s(take),icon=Symbol.Camera){sourceOpen=true}
 if(notice!=0)Hint(s(notice))
 Field(nameField,p.name,if(missing)s(requiredName)else null){missing=false;p=p.copy(name=it)}
 Choices(category,kinds,p.kind){tagging?.cancel();tagging=null;notice=0;p=p.copy(kind=it)}
 Field(colour,p.color){p=p.copy(color=it)}
 if(moreOpen){
 Choices(pattern,patterns,p.print){p=p.copy(print=it)}
 Choices(warmthLabel,warmths,p.warmth){p=p.copy(warmth=it)}
 Choices(formality,levels,p.dress){p=p.copy(dress=it)}
 Choices(coverageLabel,coverages,p.coverage){p=p.copy(coverage=it)}
 Field(materialLabel,p.material){p=p.copy(material=it)}
 Field(styleLabel,p.style){p=p.copy(style=it)}
 Field(cost,p.price){p=p.copy(price=it.filter(Char::isDigit).take(12))}
 if(!shop && old==null)Choices(availability,states,p.status){p=p.copy(status=it)}
 if(p.photo.isNotEmpty()&&tagging==null){
 if(online)Action(s(sendPhoto)){recognize()}
 Action(s(noPhoto)){launch("manual")}
 }
 }
 SettingsRow(s(if(moreOpen)less else more),arrow=Symbol.Down){moreOpen=!moreOpen}
 }
 LaunchedEffect(missing){if(missing)scroll.animateScrollTo(0)}
 Box(Modifier.padding(vertical=8.dp)){Action(s(if(shop)analyse else savePiece),true,enabled=!loading&&!saving&&tagging==null,click=::submit)}
}
@Composable fun ColumnScope.ShopResult(p:Piece,items:List<Piece>,rules:ContextRules,saveAction:()->Unit,editAction:()->Unit,againAction:()->Unit){
 var occasion by rememberSaveable{mutableIntStateOf(rules.occasion)}
 var code by rememberSaveable{mutableIntStateOf(rules.code)}
 var context by rememberSaveable{mutableStateOf(false)}
 var outfits by rememberSaveable{mutableStateOf(false)}
 val scope=rules.copy(occasion=occasion,code=code)
 val available=items.filter(scope::allows)
 val eval by produceState<ShopEvaluation?>(null,p,items,scope){
 value=withContext(Dispatchers.Default){Engine.evaluateShop(p,items,scope)}
 }
 if(context)ContextSheet(occasion,code,{context=false}){o,c->occasion=o;code=c}
 if(outfits){
 BackHandler{outfits=false}
 val options=eval?.matches.orEmpty()
 LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(16.dp)){
 item{Hint(s(scopeHint))}
 items(options,key={it.ids.joinToString()}){look->
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutfitComposition(look);Text(look.pieces.joinToString(" · "){it.name})}
 }
 }
 Action(s(back)){outfits=false}
 return
 }
 Page{
 Photo(p,Modifier.fillMaxWidth().aspectRatio(1.35f),large=true)
 val result=eval
 if(result==null){LinearProgressIndicator(Modifier.fillMaxWidth());return@Page}
 val matches=result.matches
 val similar=result.similar
 val verdict=when(result.verdict){
 ShopVerdict.OUTSIDE_FILTERS->outsideFilters
 ShopVerdict.INSUFFICIENT_DATA->insufficient
 ShopVerdict.EMPTY_AVAILABLE->emptyAvailable
 ShopVerdict.SIMILAR_OWNED->similarLabel
 ShopVerdict.NO_MATCHES->noMatches
 ShopVerdict.LIMITED_MATCHES->limited
 ShopVerdict.GOOD_ADDITION->useful
 }
 val positive=result.verdict==ShopVerdict.GOOD_ADDITION
 Row(Modifier.fillMaxWidth().background(if(positive)palette.tertiary.copy(alpha=.08f) else palette.surface,corner).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 if(positive)Glyph(Symbol.Tick,24,palette.tertiary)
 Text(s(verdict),color=if(positive)palette.tertiary else palette.onSurface,style=MaterialTheme.typography.titleLarge)
 }
 if(similar!=null)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Photo(similar,Modifier.size(68.dp));Text(similar.name)}
 if(matches.isNotEmpty()){
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 matches.take(3).forEach{match->
 Column(Modifier.width(112.dp).clip(corner).background(palette.surface).clickable{outfits=true}.padding(4.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
 match.pieces.filter{it.id!=p.id}.forEach{Photo(it,Modifier.fillMaxWidth().height(64.dp))}
 }
 }
 }
 SettingsRow(s(combos),s(countLabel)+" · "+matches.size){outfits=true}
 if(result.fillsGap)Hint(s(fills))
 }else if(items.isNotEmpty()&&scope.allows(p))Gaps(available+p,scope)
 if(p.price.isNotBlank())Hint(s(purchaseDetail)+" · "+p.price)
 Action(s(purchase),true,click=saveAction)
 Action(s(again),click=againAction)
 SettingsRow(s(event),words(events)[occasion]+" · "+words(levels)[code],arrow=Symbol.Down){context=true}
 if(rules.covered)Hint(s(coverageRequired))
 SettingsRow(s(edit),click=editAction)
 }
}

@Composable private fun AlignmentGuide(color:Color){
 Canvas(Modifier.fillMaxSize().padding(18.dp)){
 val line=3.dp.toPx()
 val span=18.dp.toPx()
 repeat(4){i->
 val x=if(i%2==0)0f else size.width
 val y=if(i/2==0)0f else size.height
 val xdir=if(x==0f)1 else -1
 val ydir=if(y==0f)1 else -1
 val path=Path().apply{moveTo(x+xdir*span,y);lineTo(x+xdir*span/3,y);quadraticTo(x,y,x,y+ydir*span/3);lineTo(x,y+ydir*span)}
 drawPath(path,color,style=Stroke(line,cap=StrokeCap.Round))
 }
 }
}
