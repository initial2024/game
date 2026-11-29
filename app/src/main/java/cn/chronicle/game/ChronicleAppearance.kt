package cn.chronicle.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal object ChronicleAppearance{
 val shapes=Shapes(extraSmall=RoundedCornerShape(6.dp),small=RoundedCornerShape(10.dp),medium=RoundedCornerShape(14.dp),large=RoundedCornerShape(20.dp),extraLarge=RoundedCornerShape(24.dp))
 fun scheme(mode:Int)=when(mode){
  1->lightColorScheme(primary=Color(0xFF285A4C),onPrimary=Color.White,primaryContainer=Color(0xFFD4E8DC),onPrimaryContainer=Color(0xFF153B31),secondary=Color(0xFF835D35),onSecondary=Color.White,secondaryContainer=Color(0xFFF0E0C7),onSecondaryContainer=Color(0xFF3C2A15),background=Color(0xFFF7F4EB),onBackground=Color(0xFF24382F),surface=Color(0xFFFFFDF6),onSurface=Color(0xFF24382F),surfaceVariant=Color(0xFFE4E8DC),onSurfaceVariant=Color(0xFF47564D),outline=Color(0xFF79887B),outlineVariant=Color(0xFFD1D9CB))
  2->darkColorScheme(primary=Color(0xFFE3C58D),onPrimary=Color(0xFF342C1D),secondary=Color(0xFFB8C8A3),onSecondary=Color(0xFF26321F),background=Color(0xFF262A20),onBackground=Color(0xFFE5DFC9),surface=Color(0xFF30372B),onSurface=Color(0xFFE5DFC9),surfaceContainer=Color(0xFF30372B),surfaceContainerHigh=Color(0xFF3B4433),surfaceVariant=Color(0xFF414B37),onSurfaceVariant=Color(0xFFCFD3BD),outline=Color(0xFF87927D))
  else->darkColorScheme(primary=Color(0xFFE9C98B),onPrimary=Color(0xFF352B18),primaryContainer=Color(0xFF3D513D),onPrimaryContainer=Color(0xFFF7E5BB),secondary=Color(0xFF9AC8B5),onSecondary=Color(0xFF193C32),secondaryContainer=Color(0xFF284B40),onSecondaryContainer=Color(0xFFD7EDE1),background=Color(0xFF102623),onBackground=Color(0xFFE5EEE4),surface=Color(0xFF19332E),onSurface=Color(0xFFE5EEE4),surfaceContainer=Color(0xFF19332E),surfaceContainerHigh=Color(0xFF254139),surfaceContainerHighest=Color(0xFF315247),surfaceVariant=Color(0xFF31483D),onSurfaceVariant=Color(0xFFC1D0C2),outline=Color(0xFF869C8B),outlineVariant=Color(0xFF435D4F))
 }
}
@Composable internal fun ChronicleWelcome(start:()->Unit){
 val scheme=MaterialTheme.colorScheme
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(Color(0xFF153A36),Color(0xFF426C5B),Color(0xFF9CB59D))))){
   Canvas(Modifier.fillMaxSize()){
    val w=size.width;val h=size.height
    drawCircle(Color(0xFFECC88B),h*.094f,Offset(w*.76f,h*.25f))
    fun ridge(color:Color,points:List<Pair<Float,Float>>){
     val p=Path().apply{moveTo(0f,h);points.forEach{(x,y)->lineTo(w*x,h*y)};lineTo(w,h);close()};drawPath(p,color)
    }
    ridge(Color(0xFF779E8E),listOf(0f to .65f,.18f to .39f,.32f to .57f,.49f to .24f,.66f to .58f,.83f to .43f,1f to .66f))
    ridge(Color(0xFF416E60),listOf(0f to .78f,.16f to .57f,.33f to .72f,.54f to .47f,.74f to .74f,.89f to .58f,1f to .72f))
    ridge(Color(0xFF224E43),listOf(0f to .88f,.22f to .73f,.38f to .86f,.61f to .66f,.82f to .84f,1f to .78f))
    val river=Path().apply{moveTo(w*.70f,h*.77f);cubicTo(w*.57f,h*.80f,w*.68f,h*.86f,w*.48f,h*.90f);cubicTo(w*.29f,h*.94f,w*.18f,h*.93f,w*.06f,h);lineTo(w*.42f,h);cubicTo(w*.51f,h*.95f,w*.75f,h*.9f,w*.70f,h*.77f);close()};drawPath(river,Color(0xFFA6C9B5))
   }
   Column(Modifier.align(Alignment.TopStart).padding(20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Text("山 河 纪 年",color=Color(0xFFFFE8B8),style=MaterialTheme.typography.headlineMedium,fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold)
    Text("一纸诏令 · 万里山河",color=Color(0xFFE5EEDC),style=MaterialTheme.typography.labelLarge)
   }
  }
  Text("以一方疆土，书一世兴衰。",style=MaterialTheme.typography.headlineSmall,fontFamily=FontFamily.Serif,fontWeight=FontWeight.SemiBold)
  Text("经营城邑、统领军政、结交列国，见证人物生涯与历史演化。",style=MaterialTheme.typography.bodyMedium,color=scheme.onSurfaceVariant)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   listOf("地图策略","人物传承","离线运行").forEach{label->Surface(Modifier.weight(1f),shape=MaterialTheme.shapes.medium,color=scheme.secondaryContainer){Text(label,Modifier.padding(vertical=12.dp,horizontal=4.dp),style=MaterialTheme.typography.labelMedium,color=scheme.onSecondaryContainer,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
  }
  Button(onClick=start,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),shape=MaterialTheme.shapes.medium){Text("开启纪年",style=MaterialTheme.typography.titleMedium)}
  Text("无需下载模型即可游玩；本地 AI 为可选增强。",style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
 }
}

@Composable internal fun ChronicleMenuGroup(title:String,actions:List<Pair<String,()->Unit>>,onClose:()->Unit){
 Text(title,style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.secondary)
 Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
  actions.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   pair.forEach{(label,action)->OutlinedButton(onClick={onClose();action()},modifier=Modifier.weight(1f),shape=MaterialTheme.shapes.medium,contentPadding=PaddingValues(horizontal=6.dp,vertical=8.dp)){Text(label)}}
   if(pair.size==1)Spacer(Modifier.weight(1f))
  }}
 }
}
@Composable internal fun ChronicleRuleSwitch(label:String,checked:Boolean,enabled:Boolean,onChange:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
  Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
  Switch(checked,onCheckedChange=onChange,enabled=enabled)
 }
}

@Composable internal fun ChronicleStatGrid(stats:List<Pair<String,String>>){
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
  stats.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   pair.forEach{(label,value)->Surface(Modifier.weight(1f),color=MaterialTheme.colorScheme.surfaceContainerHigh,shape=MaterialTheme.shapes.medium){
    Column(Modifier.padding(horizontal=10.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
     Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     Text(value,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
   }}
   if(pair.size==1)Spacer(Modifier.weight(1f))
  }}
 }
}
@Composable internal fun ChronicleMeter(label:String,value:Int){
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,style=MaterialTheme.typography.labelMedium);Text("$value/100",style=MaterialTheme.typography.labelMedium)}
  LinearProgressIndicator(progress={value.coerceIn(0,100)/100f},modifier=Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)))
 }
}
@Composable internal fun ChronicleSection(title:String,initiallyOpen:Boolean=true,content:@Composable ColumnScope.()->Unit){
 var open by remember(title){mutableStateOf(initiallyOpen)}
 Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceContainerHigh){
  Column(Modifier.padding(horizontal=10.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
   TextButton(onClick={open=!open},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(4.dp)){
    Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall);Text(if(open)"收起"else"展开",style=MaterialTheme.typography.labelSmall)
   }
   if(open)content()
  }
 }
}
