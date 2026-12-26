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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.lazy.grid.GridItemSpan

@Composable fun Wardrobe(items:List<Piece>,logs:List<Record>,rules:ContextRules,addItem:()->Unit,push:(String)->Unit,
 vm:Model,settings:LaundrySettings,weather:Weather?,updated:()->Unit){
 var choosing by rememberSaveable{mutableStateOf(false)}
 var picked by rememberSaveable{mutableStateOf(listOf<String>())}
 var clean by rememberSaveable{mutableStateOf(listOf<String>())}
 var preferences by rememberSaveable{mutableStateOf(false)}
 val initial=items.filter{it.initial&&!it.archived}.map{it.id}
 val dirty=items.filter{it.status==NEEDS_WASHING&&!it.archived&&!it.initial}
 fun clearSelection(){choosing=false;picked=emptyList()}
 BackHandler(choosing){clearSelection()}
 fun update(ids:List<String>,value:Int){
   vm.write{vm.dao.change(ids,value);clearSelection();updated()}
 }
 if(preferences)WashSettings(vm,settings){preferences=false}
 if(clean.isNotEmpty()){
   val batch=clean
   Confirm(LocalStrings.current.getString(washConfirm,batch.size),s(washReady),{clean=emptyList()},false){
     update(batch,CLEAN)
   }
 }
 var search by rememberSaveable{mutableStateOf("")}
 var kind by rememberSaveable{mutableIntStateOf(0)}
 var state by rememberSaveable{mutableIntStateOf(0)}
 var fits by rememberSaveable{mutableStateOf(false)}
 var colourFilter by rememberSaveable{mutableStateOf("")}
 var order by rememberSaveable{mutableIntStateOf(0)}
 var filter by rememberSaveable{mutableStateOf(false)}
 val types=words(kinds)
 val tabs=words(categoryTabs)
 val active=state!=0||fits||colourFilter!=""||order!=0
 val visible=remember(items,logs,rules,types,search,kind,state,fits,colourFilter,order){
 val worn=if(state==4)logs.filter{it.worn}.flatMap{it.ids.split(",")}.toSet()else emptySet()
 val subset=items.filter{p->
 (!fits||state==2||rules.allows(p))&&(kind==0||kind==p.kind+1)&&
 listOf(p.name,p.color,p.subcategory,p.material,p.style,types[p.kind],tabs[p.kind+1]).any{it.contains(search.trim(),true)}&&
 (colourFilter.isEmpty()||colourFilter.equals(p.color.trim(),true))&&
 (when(state){
 1->p.ready()
 2->!p.archived&&!p.initial&&p.status==NEEDS_WASHING
 3->p.archived
 4->!p.archived&&p.id !in worn
 else->!p.archived
 })
 }
 when(order){1->subset.reversed();2->subset.sortedBy{it.name.lowercase()};else->subset}
 }
 val grid=rememberLazyGridState()
 val scope=rememberCoroutineScope()
 fun top(){scope.launch{grid.scrollToItem(0)}}
 fun reset(){kind=0;state=0;fits=false;colourFilter="";order=0;search="";top()}
 Header(s(closetTitle)){
 if(items.isNotEmpty()) Button({addItem()},Modifier.heightIn(min=48.dp),shape=corner,contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp)){
 Glyph(Symbol.Plus,18);Spacer(Modifier.width(4.dp));Text(s(shortAdd))
 }
 }
 if(items.isEmpty()){
 Page{ClosetArt(Modifier.padding(vertical=24.dp));Title(s(noItems),true);Action(s(add),true,Symbol.Plus,click=addItem);Action(s(insights)){push("insights")}}
 return
 }
 if(choosing){
   val ids=visible.map{it.id}
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     TextButton({clearSelection()}){Text(s(cancelLabel))}
     Text(picked.size.toString(),Modifier.weight(1f))
     TextButton({picked=if(picked.containsAll(ids))emptyList() else ids}){Text(s(if(picked.containsAll(ids))washClear else washAll))}
   }
   if(picked.isNotEmpty())Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Box(Modifier.weight(1f)){Action(s(washReady),true){clean=picked}}
     Box(Modifier.weight(1f)){Action(s(washDirty)){update(picked,NEEDS_WASHING)}}
   }
 }else{
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     TextButton({preferences=true}){Text(s(laundry)+" · "+dirty.size);Glyph(Symbol.Down,18)}
     Spacer(Modifier.weight(1f))
     TextButton({choosing=true}){Text(s(washSelect))}
   }
 }
 val cols=if(with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()}>=600.dp)GridCells.Adaptive(168.dp)else GridCells.Fixed(2)
 LazyVerticalGrid(cols,Modifier.fillMaxSize(),state=grid,contentPadding=PaddingValues(top=8.dp,bottom=20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 item(span={GridItemSpan(maxLineSpan)}){
 Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
 if(!choosing){
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     words(filters).take(3).forEachIndexed{i,t->Pill(t,state==i){state=i;top()}}
   }
   if(initial.isNotEmpty()&&state==0){
     Hint(LocalStrings.current.getString(washReview,initial.size))
     Action(s(washReviewAll),true){clean=initial}
     TextButton({update(initial,NEEDS_WASHING)}){Text(s(washReviewDirty))}
   }
   if(state==2&&dirty.isNotEmpty()){
     DryingHint(weather)
     if(visible.isNotEmpty())Action(s(washReady)+" · "+visible.size,true){clean=visible.map{it.id}}
   }
 }
 if(!choosing)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Box(Modifier.weight(1f)){Field(find,search){search=it}}
 Box(Modifier.background(if(active)palette.primaryContainer else palette.surfaceVariant,corner)){
 IconTap(Symbol.Filter,s(filterTitle),if(active)palette.primary else palette.onSurface){filter=true}
 }
 }
 }
 }
 if(!choosing)item(span={GridItemSpan(maxLineSpan)}){
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 tabs.forEachIndexed{i,t->if(i==0||i==kind||items.any{it.kind+1==i})Pill(t,i==kind){kind=i}}
 }
 }
 if(visible.isEmpty())item(span={GridItemSpan(maxLineSpan)}){Column(Modifier.padding(vertical=24.dp)){Title(s(noResults),true);Action(s(resetFilters),true){reset()}}}
 items(visible,key={it.id}){p->GarmentTile(p,p.id in picked){
   if(choosing)picked=if(p.id in picked)picked-p.id else picked+p.id else push("detail/"+p.id)
 }}
 item(span={GridItemSpan(maxLineSpan)}){SettingsRow(s(insights),icon=Symbol.Hanger){push("insights")}}
 }
 if(filter)Sheet(s(filterTitle),{filter=false}){
 var st by rememberSaveable{mutableIntStateOf(state)}
 var sort by rememberSaveable{mutableIntStateOf(order)}
 var match by rememberSaveable{mutableStateOf(fits)}
 var shade by rememberSaveable{mutableStateOf(colourFilter)}
 Choices(availability,filters,st){st=it}
 val colors=items.map{it.color.trim()}.filter{it.isNotEmpty()}.distinctBy{it.lowercase()}.sorted()
 if(colors.isNotEmpty()){
 Text(s(colour),fontWeight=bold)
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Pill(tabs[0],shade==""){shade=""}
 colors.forEach{color->Pill(color,shade==color){shade=color}}
 }
 }
 Choices(sortTitle,orderTitles,sort){sort=it}
 CheckRow(contextFilter,match){match=it}
 Action(s(applyFilters),true){state=st;order=sort;fits=match;colourFilter=shade;filter=false;top()}
 Action(s(resetFilters)){reset();filter=false}
 DividerLine();SettingsRow(s(insights),icon=Symbol.Hanger){filter=false;push("insights")}
 }
}
@Composable fun Detail(a:MainActivity,vm:Model,p:Piece,logs:List<Record>,backAction:()->Unit,editItem:()->Unit){
 var panel by rememberSaveable{mutableStateOf("")}
 var expanded by rememberSaveable{mutableStateOf(false)}
 val dismiss={panel=""}
 fun status(value:Int){vm.write{vm.dao.change(listOf(p.id),value)}}
 Page{
 Header(s(garment),backAction){IconTap(Symbol.More,s(moreOptions)){panel="options"}}
 Photo(p,Modifier.fillMaxWidth().aspectRatio(1.14f),large=true)
 Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
 Title(p.name)
 Hint(listOf(words(kinds)[p.kind],p.color).filter{it.isNotBlank()}.joinToString(" · "))
 }
 SettingsRow(s(availability),words(states)[p.status],arrow=Symbol.Down){panel="state"}
 WashInfo(p,vm)
 Action(s(edit),true,click=editItem)
 SettingsRow(s(if(expanded)less else more),arrow=Symbol.Down){expanded=!expanded}
 if(expanded){
 Hint(listOf(words(patterns)[p.print],words(warmths)[p.warmth],words(levels)[p.dress],words(coverages)[p.coverage]).joinToString(" · "))
 val extra=listOf(p.subcategory,p.material,p.style,p.weatherFit,p.occasions).filter{it.isNotBlank()}
 if(extra.isNotEmpty())Hint(extra.joinToString(" · "))
 if(p.price.isNotBlank())Text(s(purchaseDetail)+" · "+p.price)
 Title(s(historyLabel),true)
 val history=logs.filter{it.contains(p.id)&&it.worn}
 if(history.isEmpty())Hint(s(noLogs))
 history.forEach{Text(formattedTime(it.date))}
 }
 }
 when(panel){
 "options"->Sheet(s(moreOptions),dismiss){
 if(!p.archived)SettingsRow(s(archive)){panel="archive"} else SettingsRow(s(unarchive)){vm.write{vm.dao.save(p.copy(archived=false))};dismiss()}
 SettingsRow(s(deleteLabel),danger=true){panel="delete"}
 }
 "state"->Selection(s(availability),words(states),if(p.initial)-1 else p.status,dismiss){status(it)}
 "archive"->Confirm(s(confirmArchive),s(archive),dismiss,false){vm.write{vm.dao.save(p.copy(archived=true))}}
 "delete"->Confirm(s(deleteAsk),s(confirmDelete),dismiss){
 vm.write{vm.dao.remove(p);if(p.photo.isNotBlank()){Photos.forget(p.photo);a.photo(p.photo).delete()};backAction()}
 }
 }
}
