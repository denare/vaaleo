package tz.vaaleo

import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.selection.*
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import android.graphics.BitmapFactory
import android.util.LruCache

internal val LocalStrings=staticCompositionLocalOf<android.content.Context>{error("Missing locale")}
@Composable fun s(id:Int)=LocalStrings.current.getString(id)
@Composable fun words(id:Int)=s(id).split("|")
val palette @Composable get()=MaterialTheme.colorScheme
val inset @Composable get()=if(with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()}<360.dp)16.dp else 20.dp
val corner=RoundedCornerShape(14.dp)
val bold=FontWeight.SemiBold
val darkInk=Color(0xff101827)
val blue=Color(0xff2554e7)
@Composable fun VaaTheme(dark:Boolean,content:@Composable ()->Unit){
 val ink=if(dark)Color(0xfff5f7fa) else darkInk
 val muted=if(dark)Color(0xffb6c1d0) else Color(0xff606b7d)
 val bg=if(dark)Color(0xff10131b) else Color(0xfff7f8fa)
 val paper=if(dark)Color(0xff1b2130) else White
 val tile=if(dark)Color(0xff242832) else Color(0xffeff2f7)
 val accent=if(dark)Color(0xff8ba6ff) else blue
 val soft=if(dark)Color(0xff25345f) else Color(0xffeaf0ff)
 val colors=(if(dark)darkColorScheme() else lightColorScheme()).copy(
 background=bg,onBackground=ink, surface=paper,onSurface=ink,
 surfaceVariant=tile,onSurfaceVariant=muted,surfaceContainer=tile,surfaceContainerHigh=paper,surfaceContainerLow=paper,
 primary=accent,onPrimary=bg,primaryContainer=soft,onPrimaryContainer=accent,secondary=accent,onSecondary=bg,secondaryContainer=soft,onSecondaryContainer=accent,
 tertiary=if(dark)Color(0xff71d39c) else Color(0xff137a4b),
 outline=muted,outlineVariant=if(dark)Color(0xff303642) else Color(0xffe3e7ee),
 inverseSurface=ink,inverseOnSurface=bg,inversePrimary=if(dark)blue else Color(0xffaac2ff),
 error=if(dark)Color(0xffffb4ab) else Color(0xffb42318))
 fun type(size:Int,line:Int,weight:FontWeight=FontWeight.Normal,spacing:Float=0f)=TextStyle(fontSize=size.sp,lineHeight=line.sp,fontWeight=weight,letterSpacing=spacing.sp)
 MaterialTheme(colorScheme=colors,typography=Typography(
 headlineMedium=type(28,34,FontWeight.Bold,-.85f),headlineSmall=type(24,30,FontWeight.Bold,-.7f),
 titleLarge=type(20,26,FontWeight.Bold,-.4f),titleMedium=type(16,22,bold,-.15f),
 bodyLarge=type(16,23),bodyMedium=type(14,20),labelLarge=type(16,22,bold),labelMedium=type(12,16,FontWeight.Medium)
 ),content=content)
}
@Composable fun Page(content:@Composable ColumnScope.()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable fun Title(label:String,small:Boolean=false){
 Text(label,Modifier.semantics{heading()},style=if(small)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium)
}
@Composable fun Hint(label:String,modifier:Modifier=Modifier)=Text(label,modifier,color=palette.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
@Composable fun Action(label:String,primary:Boolean=false,icon:Symbol?=null,enabled:Boolean=true,click:()->Unit){
 val mod=Modifier.fillMaxWidth().heightIn(min=if(primary)54.dp else 48.dp)
 val body:@Composable RowScope.()->Unit={
 if(icon!=null){Glyph(icon,21);Spacer(Modifier.width(8.dp))}
 Text(label,textAlign=TextAlign.Center)
 }
 if(primary)Button(onClick=click,modifier=mod,shape=corner,enabled=enabled,contentPadding=PaddingValues(12.dp),content=body)
 else TextButton(onClick=click,modifier=mod,shape=corner,enabled=enabled,content=body)
}
@Composable fun IconTap(icon:Symbol,label:String,tint:Color=palette.onSurface,click:()->Unit){
 IconButton(click,Modifier.size(48.dp)){Glyph(icon,tint=tint,label=label)}
}
@Composable fun Header(label:String,onBack:(()->Unit)?=null,end:@Composable ()->Unit={}){
 Row(Modifier.fillMaxWidth().heightIn(min=64.dp),verticalAlignment=Alignment.CenterVertically){
 if(onBack!=null)IconTap(Symbol.Back,s(back),click=onBack)
 Box(Modifier.weight(1f)){
 Text(label,Modifier.semantics{heading()},style=if(onBack==null)MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge)
 }
 Spacer(Modifier.width(8.dp));end()
 }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Sheet(label:String,dismiss:()->Unit,body:@Composable ColumnScope.()->Unit){
 ModalBottomSheet(onDismissRequest=dismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=palette.surface,shape=RoundedCornerShape(topStart=24.dp,topEnd=24.dp)){
 Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=inset).padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Title(label,true);Spacer(Modifier.height(4.dp));body()
 }
 }
}
@Composable fun SettingsRow(label:String,value:String="",icon:Symbol?=null,arrow:Symbol?=Symbol.Next,selected:Boolean=false,danger:Boolean=false,click:()->Unit){
 val ink=when{danger->palette.error;selected->palette.primary;else->palette.onSurface}
 Row(Modifier.fillMaxWidth().clip(corner).clickable(role=Role.Button,onClick=click).heightIn(min=56.dp).padding(vertical=8.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 if(icon!=null) Glyph(icon,22,ink)
 Text(label,Modifier.weight(1f),color=ink,fontWeight=if(selected)bold else FontWeight.Medium)
 if(value.isNotBlank()) Hint(value,Modifier.fillMaxWidth(.45f).wrapContentWidth(Alignment.End))
 if(arrow!=null)Glyph(arrow,20,if(selected)ink else palette.onSurfaceVariant)
 }
}
@Composable fun DividerLine()=HorizontalDivider(color=palette.outlineVariant)
@Composable fun Selection(label:String,options:List<String>,index:Int,dismiss:()->Unit,choose:(Int)->Unit){
 Sheet(label,dismiss){options.forEachIndexed{i,t->
 SettingsRow(t,selected=index==i,arrow=if(index==i)Symbol.Tick else null){choose(i);dismiss()}
 }}
}
@Composable fun Choices(label:Int,list:Int,index:Int,select:(Int)->Unit){
 var open by rememberSaveable{mutableStateOf(false)}
 val options=words(list)
 SettingsRow(s(label),options[index],arrow=Symbol.Down){open=true}
 if(open)Selection(s(label),options,index,{open=false},select)
}
@Composable fun CheckRow(id:Int,on:Boolean,change:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=56.dp).toggleable(on,role=Role.Switch,onValueChange=change),verticalAlignment=Alignment.CenterVertically){
 Text(s(id),Modifier.weight(1f).padding(end=12.dp));Switch(on,null)
 }
}
@Composable fun Field(id:Int,value:String,errorText:String?=null,change:(String)->Unit){
 val search=id==find
 val trailing:@Composable ()->Unit={IconTap(Symbol.Close,s(clear)){change("")}}
 val leading:@Composable ()->Unit={Glyph(Symbol.Search,21)}
 TextField(value,{change(it.take(100))},Modifier.fillMaxWidth(),label=if(search)null else { {Text(s(id))} },
 placeholder=if(search){{Text(s(id))}}else null,leadingIcon=if(search)leading else null,
 trailingIcon=if(search&&value.isNotEmpty())trailing else null,
 singleLine=true,shape=corner,isError=errorText!=null,
 keyboardOptions=KeyboardOptions(keyboardType=if(id==cost)KeyboardType.Number else KeyboardType.Text),
 colors=TextFieldDefaults.colors(focusedContainerColor=palette.surfaceVariant,unfocusedContainerColor=palette.surfaceVariant,
 focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,cursorColor=palette.primary))
 if(errorText!=null)Text(errorText,color=palette.error)
}
@Composable fun Pill(label:String,active:Boolean=false,arrow:Boolean=false,click:()->Unit){
 Box(Modifier.heightIn(min=48.dp).clip(CircleShape).selectable(active,role=Role.Button,onClick=click),contentAlignment=Alignment.Center){
 Row(Modifier.background(if(active)palette.primary else if(arrow)palette.primaryContainer else palette.surface,CircleShape).padding(horizontal=16.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
 val ink=if(active)palette.onPrimary else if(arrow)palette.primary else palette.onSurface
 Text(label,color=ink,style=MaterialTheme.typography.bodyMedium,fontWeight=bold)
 if(arrow){Spacer(Modifier.width(6.dp));Glyph(Symbol.Down,16,ink)}
 }
 }
}
@Composable fun Confirm(label:String,accept:String,dismiss:()->Unit,destructive:Boolean=true,yes:()->Unit){
 AlertDialog(onDismissRequest=dismiss,text={Text(label,style=MaterialTheme.typography.bodyLarge)},confirmButton={TextButton({dismiss();yes()}){Text(accept,color=if(destructive)palette.error else palette.primary)}},dismissButton={TextButton(dismiss){Text(s(cancelLabel))}})
}

// Cache sampled decodes by immutable filename, never by list position.
internal object Photos: LruCache<String,android.graphics.Bitmap>(12*1024*1024){
 override fun sizeOf(key:String,value:android.graphics.Bitmap)=value.allocationByteCount
 fun forget(name:String){remove("1:$name");remove("2:$name")}
}
@Composable fun Photo(p:Piece,modifier:Modifier,large:Boolean=false,caption:Boolean=true,describe:Boolean=true,click:(()->Unit)?=null){
 val context=LocalContext.current
 val sample=if(large)1 else 2
 val cacheKey="$sample:"+p.photo
 Box(modifier.clip(corner).background(palette.surfaceVariant).then(if(click==null)Modifier else Modifier.clickable(role=Role.Button,onClick=click)),contentAlignment=Alignment.Center){
 key(cacheKey){
 val image by produceState(Photos.get(cacheKey)){
 if(value==null&&p.photo.isNotEmpty()){
 value=withContext(Dispatchers.IO){
 context.photo(p.photo).takeIf{it.isFile}?.let{file->BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample})}?.also{ensureActive();Photos.put(cacheKey,it)}
 }
 }
 }
 if(image!=null)Image(image!!.asImageBitmap(),if(describe)p.name else null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
 else Column(Modifier.padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
 Glyph(listOf(Symbol.Shirt,Symbol.Pants,Symbol.Dress,Symbol.Shoe,Symbol.Hanger,Symbol.Bag)[p.kind],if(large)56 else 30,palette.onSurfaceVariant)
 if(caption&&p.name.isNotBlank())Text(p.name,style=MaterialTheme.typography.bodyMedium,textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis)
 }
 }
 }
}
@Composable fun GarmentTile(p:Piece,selected:Boolean=false,click:()->Unit){
 Column(Modifier.clip(corner).semantics{this.selected=selected}.clickable(role=Role.Button,onClick=click),verticalArrangement=Arrangement.spacedBy(6.dp)){
 Box{
 Photo(p,Modifier.fillMaxWidth().aspectRatio(1f).then(if(selected)Modifier.border(2.dp,palette.primary,corner)else Modifier),caption=false)
 if(selected)Box(Modifier.align(Alignment.TopEnd).padding(8.dp).background(palette.primary,CircleShape).padding(4.dp)){Glyph(Symbol.Tick,18,palette.onPrimary)}
 }
 Text(p.name,Modifier.padding(horizontal=2.dp),style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
 if(!p.initial && p.status!=0)Hint(words(states)[p.status])
 }
}
@Composable fun OutfitComposition(look:Look,pins:Set<String> = emptySet(),tap:((Piece)->Unit)?=null){
 val pieces=look.pieces
 @Composable fun Cell(p:Piece,m:Modifier){
 Box(m){
 Photo(p,Modifier.fillMaxSize(),large=true,click=if(tap==null)null else {{tap(p)}})
 if(p.id in pins)Box(Modifier.padding(8.dp).background(palette.surface,CircleShape).padding(7.dp)){Glyph(Symbol.Lock,17,palette.primary,s(pin))}
 }
 }
 Row(Modifier.fillMaxWidth().aspectRatio(1.15f),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 Cell(pieces.first(),Modifier.weight(.58f).fillMaxHeight())
 Column(Modifier.weight(.42f),verticalArrangement=Arrangement.spacedBy(8.dp)){
 pieces.drop(1).take(2).forEachIndexed{i,p-> Cell(p,Modifier.fillMaxWidth().weight(if(i==0)1.42f else 1f))}
 }
 }
 if(pieces.size>3)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){pieces.drop(3).forEach{Cell(it,Modifier.size(96.dp))}}
}
@Preview(widthDp=320,fontScale=1.4f)
@Preview(widthDp=412,uiMode=android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable private fun PreviewLook(){
 VaaTheme(isSystemInDarkTheme()){
 Surface{Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 Title("VaaLeo");OutfitComposition(Look(listOf(Piece(name="Oxford"),Piece(name="Chinos",kind=1),Piece(name="Loafers",kind=3)),0,emptyList()))
 Action("Wear this",true){}
 }}
 }
}
