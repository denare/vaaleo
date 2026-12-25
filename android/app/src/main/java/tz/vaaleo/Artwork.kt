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
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*

enum class Symbol(val path:String){
 House("M3 10L12 2l9 8v10q0 1 -1 1h-5v-7H9v7H4q-1 0-1-1Z"),
 Hanger("M9 6a3 3 0 1 1 4 2.83Q12 9 12 10v1L2 18q-1 2 1 2h18q2 0 1-2L12 11"),
 CheckBag("M4 7h16l1 14H3ZM9 8V5a3 3 0 1 1 6 0v3M9 14l2 2 4-4"),
 User("M16 7a4 4 0 1 1-8 0a4 4 0 1 1 8 0M3.5 21q0-7 8.5-7t8.5 7Z"),
 Plus("M12 4v16M4 12h16"), Close("M5 5l14 14M19 5L5 19"), Back("M20 12H4l7-7M4 12l7 7"),
 Next("M9 6l6 6-6 6"), Down("M6 9l6 6 6-6"),
 Tick("M4 12l5 5L20 6"), More("M5 12h.1M12 12h.1M19 12h.1"),
 Filter("M3 7h4m4 0h10M3 17h10m4 0h4M11 7a2 2 0 1 1-4 0a2 2 0 1 1 4 0M17 17a2 2 0 1 1-4 0a2 2 0 1 1 4 0"),
 Search("M17 10.5a6.5 6.5 0 1 1-13 0a6.5 6.5 0 1 1 13 0M16 16l5 5"),
 Cloud("M7 19a5 5 0 0 1-.6-10a6 6 0 0 1 11.7 1A4.5 4.5 0 0 1 18 19Z"),
 Chat("M3 18V7q0-4 4-4h10q4 0 4 4v8q0 4-4 4H9l-6 3ZM8 9h8M8 13h5"),
 Camera("M2 9q0-2 2-2h3l2-3h6l2 3h3q2 0 2 2v9q0 2-2 2H4q-2 0-2-2ZM16 13a4 4 0 1 1-8 0a4 4 0 1 1 8 0"),
 Photo("M3 5q0-2 2-2h14q2 0 2 2v14q0 2-2 2H5q-2 0-2-2ZM3 17l5-5 3 3 5-5 5 5M10 8a1.5 1.5 0 1 1-3 0a1.5 1.5 0 1 1 3 0"),
 Calendar("M4 5h16v16H4ZM8 3v4m8-4v4M4 10h16M8 14h2m4 0h2M8 17h2"),
 Clock("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M12 6v6l4 2"),
 Bell("M4 18q2-2 2-8a6 6 0 0 1 12 0q0 6 2 8ZM10 21q2 2 4 0M12 2v2"),
 Globe("M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0M2 12h20M12 2q-8 10 0 20q8-10 0-20"),
 Moon("M21 14A9 9 0 0 1 10 3a9 9 0 1 0 11 11Z"),
 Privacy("M12 2l8 3v6q0 7-8 11-8-4-8-11V5ZM9 12l2 2 4-4"),
 Send("M12 20V4l-7 7m7-7 7 7"),
 Shirt("M8 3Q12 9 16 3l6 3-2 6-3-1v10H7V11l-3 1-2-6Z"),
 Pants("M6 3h12l1 18h-5l-2-11-2 11H5ZM6 7h12"),
 Dress("M8 2h2q2 4 4 0h2l-1 7 5 12H4L9 9ZM9 9h6"),
 Shoe("M3 9l3-3 6 6q2 2 7 2 3 0 3 5H2V9ZM2 16q10 2 19 1M10 10l-2 2"),
 Bag("M5 8h14l2 13H3ZM9 9V6a3 3 0 0 1 6 0v3"),
 OpenLock("M5 10h14v11H5ZM8 10V7a4 4 0 0 1 8 0M12 14v3"), Previous("M15 6l-6 6 6 6"),
 Lock("M5 10h14v11H5ZM8 10V7a4 4 0 0 1 8 0v3M12 14v3"),
 Shuffle("M3 6h3q3 0 6 6t6 6h3l-3-3m3 3-3 3M3 18h3q2 0 3-2M15 8q1-2 3-2h3l-3-3m3 3-3 3")
}

@Composable fun Glyph(symbol:Symbol, size:Int=24, tint:Color=LocalContentColor.current, label:String?=null, strong:Boolean=false) {
 val path=remember(symbol){PathParser().parsePathString(symbol.path).toPath()}
 Canvas(Modifier.size(size.dp).then(if(label==null) Modifier else Modifier.semantics{contentDescription=label})){
   scale(this.size.width/24f,pivot=Offset.Zero){
     drawPath(path,tint,style=Stroke(if(symbol==Symbol.More)3.4f else if(strong)2.3f else 1.75f,cap=StrokeCap.Round,join=StrokeJoin.Round))
   }
 }
}

// A small flat vector illustration for empty states. It never represents a suggested item.
@Composable fun ClosetArt(modifier:Modifier=Modifier) {
 val wash=MaterialTheme.colorScheme.primaryContainer
 Canvas(modifier.fillMaxWidth().aspectRatio(1.48f)){
  val u=size.width/320
  scale(u,pivot=Offset.Zero){
   fun shape(svg:String,color:Long,stroke:Float=0f){
    drawPath(PathParser().parsePathString(svg).toPath(),Color(color),style=if(stroke>0f)Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round) else Fill)
   }
   drawCircle(wash,98f,Offset(160f,108f))
   rotate(10f,Offset(211f,111f)){
    shape("M162 49h89l6 143h-39l-10-96-8 96h-43Z",0xff1e2d4f)
    shape("M163 60h88m-44-9v25q10 0 10-16m-35 0q-1 17-20 21m70-21q0 14 19 20M160 185h40m19 0h37",0xff677695,1.2f)
    drawCircle(Color.White,2.2f,Offset(209f,55f))
   }
   rotate(-10f,Offset(114f,110f)){
    shape("M106 33a9 9 0 1 1 13 8q-5 2-5 7v6L59 83h112l-57-29",0xff65799e,3f)
    shape("M96 53l-34 11-23 87 20 5 21-59-2 77q38 10 72 0l-1-77 21 59 20-5-23-87-35-11Z",0xff3669ed)
    shape("M96 53l18 14 18-14-5-5h-26Z",0xff173f9d)
    shape("M96 53l-3 24 21-10-13-19ZM132 53l3 24-21-10 13-19Z",0xff739cff)
    shape("M114 68v108M80 97l-3-23m72 23 3-23m-30 18h20v17l-10 5-10-5ZM42 142l19 5m107 0 19-5M80 166q35 10 68 0",0xffb0ceff,1.3f)
    repeat(6){drawCircle(Color.White,1.7f,Offset(114f,80f+it*16))}
   }
   shape("M260 22l3 10 10 3-10 3-3 10-3-10-10-3 10-3ZM51 54l2 6 6 2-6 2-2 6-2-6-6-2 6-2Z",0xff507cf3)
  }
 }
}
