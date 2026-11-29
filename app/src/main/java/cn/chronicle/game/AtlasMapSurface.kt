package cn.chronicle.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

private data class AtlasShape(val region:String,val path:Path,val bounds:Rect)
@Composable internal fun AtlasMapSurface(atlas:GlobalAtlas,regionOwner:Map<String,String>,home:String,selected:String,showCities:Boolean,showUnits:Boolean,warTargets:Set<String>,units:List<GlobalUnit>,camera:MutableState<AtlasCamera>,onPick:(AtlasSelection)->Unit,modifier:Modifier=Modifier,campaign:GlobalCampaign?=null,layer:String="疆域",showNames:Boolean=true,movingUnit:Int?=null,focusBounds:AtlasFocusBounds?=null,focusCountry:String="",focusRevision:Int=0,countryLabels:Map<String,String> = emptyMap()){
 var viewportSize by remember{mutableStateOf(IntSize.Zero)}
 LaunchedEffect(focusCountry,focusRevision,viewportSize){val b=focusBounds;if(b!=null&&viewportSize.width>0&&viewportSize.height>0)camera.value=AtlasViewport(viewportSize.width.toDouble(),viewportSize.height.toDouble()).fit(b)}
 val index=remember(atlas,regionOwner){AtlasHitIndex(atlas,regionOwner)}
 val shapes=remember(atlas){atlas.regions.flatMap{r->r.polygons.map{poly->
  val path=Path().apply{fillType=PathFillType.EvenOdd;poly.rings.forEach{ring->val first=ring.first();moveTo((first.lon+180).toFloat(),(90-first.lat).toFloat());ring.drop(1).forEach{lineTo((it.lon+180).toFloat(),(90-it.lat).toFloat())};close()}}
  AtlasShape(r.id,path,path.getBounds())
 }}}
 val baseColors=remember(atlas){atlas.countries.mapIndexed{i,c->c.id to Color.hsv((i*137.508f+38f)%360f,.30f,.79f)}.toMap()}
 val colors=remember(baseColors,regionOwner){baseColors+regionOwner.values.distinct().filter{it !in baseColors}.associateWith{Color.hsv(Math.floorMod(it.hashCode(),360).toFloat(),.47f,.84f)}}
 val markers=remember(atlas){val firstCity=atlas.cities.filter{it.regionId!=null}.groupBy{it.regionId};atlas.regions.associate{r->r.id to (firstCity[r.id]?.firstOrNull()?.point?:r.polygons.first().rings.first().first())}}
 val resources=remember(atlas,campaign?.seed){val seed=campaign?.seed; if(seed==null)emptyMap()else atlas.regions.associate{it.id to GlobalRegionalEconomy.profile(seed,it.id)}}
 val development=remember(atlas,campaign?.cities){atlas.cities.filter{it.regionId!=null}.groupBy{it.regionId}.mapValues{(_,cities)->cities.map{campaign?.cities?.get(it.id)?.development?:1}.average().toFloat()}}
 val buildingLevels=remember(atlas,campaign?.construction){
  val totals=mutableMapOf<String,Int>()
  val cityRegions=atlas.cities.associate{it.id to it.regionId}
  campaign?.construction?.forEach{(key,levels)->
   val region=if(key.startsWith("region:"))key.removePrefix("region:")else cityRegions[key.removePrefix("city:")]
   if(region!=null)totals[region]=(totals[region]?:0)+levels.values.sum()
  }
  totals.toMap()
 }
 val nameAnchors=remember(shapes,regionOwner){shapes.groupBy{regionOwner[it.region]}.mapNotNull{(id,list)->if(id==null)null else list.maxByOrNull{val b=it.bounds;b.width*b.height}?.let{id to it.bounds}}.sortedByDescending{it.second.width*it.second.height}}
 val prioritizedAnchors=remember(nameAnchors,home,selected){nameAnchors.sortedBy{(id,_)->when(id){selected->0;home->1;else->2}}}
 val labelPaint=remember{android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{textAlign=android.graphics.Paint.Align.CENTER;typeface=android.graphics.Typeface.DEFAULT_BOLD}}
 val livePick by rememberUpdatedState(onPick)
 val liveCities by rememberUpdatedState(showCities)
 val liveSelected by rememberUpdatedState(selected)
 Canvas(modifier.clipToBounds().onSizeChanged{viewportSize=it}.testTag("global-atlas-map")
  .pointerInput(atlas){detectTransformGestures{center,drag,factor,_->if(size.width>0&&size.height>0){val view=AtlasViewport(size.width.toDouble(),size.height.toDouble());camera.value=view.move(camera.value,center.x.toDouble(),center.y.toDouble(),drag.x.toDouble(),drag.y.toDouble(),factor.toDouble())}}}
  .pointerInput(atlas,regionOwner){detectTapGestures{pos->if(size.width>0&&size.height>0){
   val view=AtlasViewport(size.width.toDouble(),size.height.toDouble());val cam=view.clamp(camera.value)
   val visible=liveCities&&(cam.zoom>=1.0||liveSelected.isNotEmpty())
   val radius=if(visible)9.dp.toPx()/view.scale(cam)else 0.0
   view.point(cam,pos.x.toDouble(),pos.y.toDouble())?.let{point->index.at(point,radius,if(cam.zoom<1.0)liveSelected.takeIf{it.isNotEmpty()}else null)?.let(livePick)}
  }}}){
  if(size.width<=0||size.height<=0)return@Canvas
  drawRect(Color(0xFF203B46))
  val view=AtlasViewport(size.width.toDouble(),size.height.toDouble());val cam=view.clamp(camera.value);val s=view.scale(cam).toFloat();val (ox,oy)=view.origin(cam)
  val left=(-ox/s).toFloat();val right=((size.width-ox)/s).toFloat();val top=(-oy/s).toFloat();val bottom=((size.height-oy)/s).toFloat()
  withTransform({translate(ox.toFloat(),oy.toFloat());scale(s,s,Offset.Zero)}){
   // A faint latitude/longitude grid gives a stable orientation reference.
   val grid=Color(0xFFADC6C5).copy(alpha=.10f)
   for(x in 0..360 step 30)drawLine(grid,Offset(x.toFloat(),0f),Offset(x.toFloat(),180f),strokeWidth=.65f/s)
   for(y in 0..180 step 30)drawLine(grid,Offset(0f,y.toFloat()),Offset(360f,y.toFloat()),strokeWidth=.65f/s)
   for(shape in shapes){
    val b=shape.bounds;if(b.right<left||b.left>right||b.bottom<top||b.top>bottom)continue
    val owner=regionOwner[shape.region]
    val tint=when{shape.region in warTargets->Color(0xFFC85C43);layer=="资源"->{val resource=resources[shape.region];val level=campaign?.regionalDevelopment?.get(shape.region)?:0;val hue=when(resource?.kind){"农业"->Color(0xFF83C995);"矿业"->Color(0xFFE1AA70);"商贸"->Color(0xFF91CCEC);else->Color(0xFF59646A)};androidx.compose.ui.graphics.lerp(Color(0xFF344450),hue,(.35f+level*.13f).coerceIn(0f,1f))};layer=="建设"->{val level=buildingLevels[shape.region]?:0;androidx.compose.ui.graphics.lerp(Color(0xFF43566C),Color(0xFF91E6AD),(level/15f).coerceIn(0f,1f))};owner==selected->Color(0xFFF2C56D);layer=="发展"->{val level=development[shape.region];if(level==null)Color(0xFF59646A)else androidx.compose.ui.graphics.lerp(Color(0xFF43566C),Color(0xFFF2D47E),((level-1)/9f).coerceIn(0f,1f))};owner==home->Color(0xFF399F84);layer=="外交"->{val r=campaign?.diplomacy?.get(owner)?:50;androidx.compose.ui.graphics.lerp(Color(0xFFB9544A),Color(0xFF70AC83),r/100f)};else->colors[owner]?:Color.Gray}
    drawPath(shape.path,tint)
    drawPath(shape.path,Color(0xFF142D2D).copy(alpha=.68f),style=Stroke(width=.75f/s))
    if(layer=="建设"&&owner==selected)drawPath(shape.path,Color(0xFFF2C56D),style=Stroke(width=1.5f/s))
   }
  }
  fun xy(point:AtlasPoint):Offset{val (x,y)=view.screen(cam,point);return Offset(x.toFloat(),y.toFloat())}
  if(showCities&&(cam.zoom>=1.0||selected.isNotEmpty()))atlas.cities.asSequence().filter{cam.zoom>=1.0||regionOwner[it.regionId]==selected}.forEach{val at=xy(it.point);if(at.x in 0f..size.width&&at.y in 0f..size.height){drawCircle(Color(0xFF263239),radius=2.2.dp.toPx(),center=at);val built=campaign?.construction?.get("city:"+it.id)?.values?.sum()?:0;drawCircle(if(layer=="建设"&&built>0)Color(0xFF91E6AD)else Color(0xFFFFE2AD),radius=(1f+(campaign?.cities?.get(it.id)?.development?:1)*.12f+(if(layer=="建设")built.coerceAtMost(15)*.12f else 0f)).dp.toPx(),center=at)}}
  if(showNames){val canvas=drawContext.canvas.nativeCanvas;labelPaint.textSize=11.dp.toPx();val used=mutableListOf<Offset>();for((id,b) in prioritizedAnchors){if(used.size>=28)break;val at=Offset((ox+b.center.x*s).toFloat(),(oy+b.center.y*s).toFloat());if(at.x !in 12f..size.width-12f||at.y !in 12f..size.height-12f||b.width*s<25.dp.toPx()||used.any{(it-at).getDistance()<52.dp.toPx()})continue;val name=(campaign?.countries?.get(id)?.name?:countryLabels[id]?:atlas.countries.firstOrNull{it.id==id}?.sourceName?:id).take(12);labelPaint.style=android.graphics.Paint.Style.STROKE;labelPaint.strokeWidth=2.5.dp.toPx();labelPaint.color=android.graphics.Color.rgb(25,38,42);canvas.drawText(name,at.x,at.y,labelPaint);labelPaint.style=android.graphics.Paint.Style.FILL;labelPaint.color=android.graphics.Color.WHITE;canvas.drawText(name,at.x,at.y,labelPaint);used.add(at)}}
  campaign?.wars?.forEach{war->units.filter{it.id in war.participantIds}.forEach{unit->val from=markers[unit.region];val to=markers[war.target];if(from!=null&&to!=null){val a=xy(from);val b=xy(to);drawLine(Color(0xFFFFBD80),a,b,strokeWidth=2.dp.toPx(),pathEffect=androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(),5.dp.toPx())))}}}
  if(showUnits)campaign?.marches?.forEach{march->val unit=units.firstOrNull{it.id==march.unitId};if(unit!=null){val route=(listOf(unit.region)+march.remaining).map{markers[it]};route.zipWithNext().forEach{(from,to)->if(from!=null&&to!=null)drawLine(Color(0xFF80D8FF),xy(from),xy(to),strokeWidth=2.dp.toPx(),pathEffect=androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),5.dp.toPx())))}}}
  if(showUnits)units.filter{regionOwner[it.region]==it.owner&&(it.owner==home||cam.zoom>=1.0||it.owner==selected)}.groupBy{it.region}.forEach{(region,stationed)->markers[region]?.let{p->val at=xy(p);if(at.x in 0f..size.width&&at.y in 0f..size.height){drawCircle(Color(0xFF132C32),radius=6.dp.toPx(),center=at);drawCircle(if(stationed.any{it.id==movingUnit})Color(0xFFFFD16F)else if(stationed.first().owner==home)Color(0xFF91F2D2)else Color(0xFFF2AA96),radius=4.dp.toPx(),center=at)}}}
 }
}
