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

@Composable fun Wardrobe(items:List<Piece>,logs:List<Record>,rules:ContextRules,addItem:()->Unit,push:(String)->Unit){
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
 val worn=if(state==5)logs.filter{it.worn}.flatMap{it.ids.split(",")}.toSet()else emptySet()
 val subset=items.filter{p->
 (!fits||rules.allows(p))&&(kind==0||kind==p.kind+1)&&
 listOf(p.name,p.color,p.subcategory,p.material,p.style,types[p.kind],tabs[p.kind+1]).any{it.contains(search.trim(),true)}&&
 (colourFilter.isEmpty()||colourFilter.equals(p.color.trim(),true))&&
 (state==0||p.status==state-1||state==5&&p.id !in worn)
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
 val cols=if(with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()}>=600.dp)GridCells.Adaptive(168.dp)else GridCells.Fixed(2)
 LazyVerticalGrid(cols,Modifier.fillMaxSize(),state=grid,contentPadding=PaddingValues(top=8.dp,bottom=20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 item(span={GridItemSpan(maxLineSpan)}){
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Box(Modifier.weight(1f)){Field(find,search){search=it}}
 Box(Modifier.background(if(active)palette.primaryContainer else palette.surfaceVariant,corner)){
 IconTap(Symbol.Filter,s(filterTitle),if(active)palette.primary else palette.onSurface){filter=true}
 }
 }
 }
 item(span={GridItemSpan(maxLineSpan)}){
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 tabs.forEachIndexed{i,t->if(i==0||i==kind||items.any{it.kind+1==i})Pill(t,i==kind){kind=i}}
 }
 }
 if(visible.isEmpty())item(span={GridItemSpan(maxLineSpan)}){Column(Modifier.padding(vertical=24.dp)){Title(s(noResults),true);Action(s(resetFilters),true){reset()}}}
 items(visible,key={it.id}){p->GarmentTile(p){push("detail/"+p.id)}}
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
 fun status(value:Int){vm.write{vm.dao.save(p.copy(status=value,updated=System.currentTimeMillis()))}}
 Page{
 Header(s(garment),backAction){IconTap(Symbol.More,s(moreOptions)){panel="options"}}
 Photo(p,Modifier.fillMaxWidth().aspectRatio(1.14f),large=true)
 Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
 Title(p.name)
 Hint(listOf(words(kinds)[p.kind],p.color).filter{it.isNotBlank()}.joinToString(" · "))
 }
 SettingsRow(s(availability),words(states)[p.status],arrow=Symbol.Down){panel="state"}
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
 if(p.status!=3)SettingsRow(s(archive)){panel="archive"}
 SettingsRow(s(deleteLabel),danger=true){panel="delete"}
 }
 "state"->Selection(s(availability),words(states).take(3),p.status,dismiss){status(it)}
 "archive"->Confirm(s(confirmArchive),s(archive),dismiss,false){status(3)}
 "delete"->Confirm(s(deleteAsk),s(confirmDelete),dismiss){
 vm.write{vm.dao.remove(p);if(p.photo.isNotBlank()){Photos.forget(p.photo);a.photo(p.photo).delete()};backAction()}
 }
 }
}
