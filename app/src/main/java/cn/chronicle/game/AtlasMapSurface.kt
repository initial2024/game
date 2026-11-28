package cn.chronicle.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

private data class AtlasShape(val region:String,val path:Path)
@Composable internal fun AtlasMapSurface(atlas:GlobalAtlas,regionOwner:Map<String,String>,home:String,selected:String,showCities:Boolean,showUnits:Boolean,warTargets:Set<String>,units:List<GlobalUnit>,camera:MutableState<AtlasCamera>,onPick:(AtlasSelection)->Unit,modifier:Modifier=Modifier){
 val index=remember(atlas,regionOwner){AtlasHitIndex(atlas,regionOwner)}
 val shapes=remember(atlas){atlas.regions.flatMap{r->r.polygons.map{poly->
  val path=Path().apply{fillType=PathFillType.EvenOdd;poly.rings.forEach{ring->val first=ring.first();moveTo((first.lon+180).toFloat(),(90-first.lat).toFloat());ring.drop(1).forEach{lineTo((it.lon+180).toFloat(),(90-it.lat).toFloat())};close()}}
  AtlasShape(r.id,path)
 }}}
 val colors=remember(atlas){atlas.countries.mapIndexed{i,c->c.id to Color.hsv((i*137.508f)%360f,.38f,.78f)}.toMap()}
 val markers=remember(atlas){val firstCity=atlas.cities.filter{it.regionId!=null}.groupBy{it.regionId};atlas.regions.associate{r->r.id to (firstCity[r.id]?.firstOrNull()?.point?:r.polygons.first().rings.first().first())}}
 val livePick by rememberUpdatedState(onPick)
 val liveCities by rememberUpdatedState(showCities)
 val liveSelected by rememberUpdatedState(selected)
 Canvas(modifier.clipToBounds().testTag("global-atlas-map")
  .pointerInput(atlas){detectTransformGestures{center,drag,factor,_->if(size.width>0&&size.height>0){val view=AtlasViewport(size.width.toDouble(),size.height.toDouble());camera.value=view.move(camera.value,center.x.toDouble(),center.y.toDouble(),drag.x.toDouble(),drag.y.toDouble(),factor.toDouble())}}}
  .pointerInput(atlas,regionOwner){detectTapGestures{pos->if(size.width>0&&size.height>0){
   val view=AtlasViewport(size.width.toDouble(),size.height.toDouble());val cam=view.clamp(camera.value)
   val visible=liveCities&&(cam.zoom>=1.0||liveSelected.isNotEmpty())
   val radius=if(visible)9.dp.toPx()/view.scale(cam)else 0.0
   view.point(cam,pos.x.toDouble(),pos.y.toDouble())?.let{point->index.at(point,radius,if(cam.zoom<1.0)liveSelected.takeIf{it.isNotEmpty()}else null)?.let(livePick)}
  }}}){
  if(size.width<=0||size.height<=0)return@Canvas
  drawRect(Color(0xFF243D50))
  val view=AtlasViewport(size.width.toDouble(),size.height.toDouble());val cam=view.clamp(camera.value);val s=view.scale(cam).toFloat();val (ox,oy)=view.origin(cam)
  val left=(-ox/s).toFloat();val right=((size.width-ox)/s).toFloat();val top=(-oy/s).toFloat();val bottom=((size.height-oy)/s).toFloat()
  withTransform({translate(ox.toFloat(),oy.toFloat());scale(s,s,Offset.Zero)}){
   for(shape in shapes){
    val b=shape.path.getBounds();if(b.right<left||b.left>right||b.bottom<top||b.top>bottom)continue
    val owner=regionOwner[shape.region]
    val tint=when{shape.region in warTargets->Color(0xFFC85C43);owner==selected->Color(0xFFF2C56D);owner==home->Color(0xFF399F84);else->colors[owner]?:Color.Gray}
    drawPath(shape.path,tint)
    drawPath(shape.path,Color(0xFF172D31).copy(alpha=.6f),style=Stroke(width=.65f/s))
   }
  }
  fun xy(point:AtlasPoint):Offset{val (x,y)=view.screen(cam,point);return Offset(x.toFloat(),y.toFloat())}
  if(showCities&&(cam.zoom>=1.0||selected.isNotEmpty()))atlas.cities.asSequence().filter{cam.zoom>=1.0||regionOwner[it.regionId]==selected}.forEach{val at=xy(it.point);if(at.x in 0f..size.width&&at.y in 0f..size.height){drawCircle(Color(0xFF263239),radius=2.2.dp.toPx(),center=at);drawCircle(Color(0xFFFFE2AD),radius=1.1.dp.toPx(),center=at)}}
  if(showUnits)units.filter{it.owner==home}.groupBy{it.region}.forEach{(region,_)->markers[region]?.let{p->val at=xy(p);if(at.x in 0f..size.width&&at.y in 0f..size.height){drawCircle(Color(0xFF132C32),radius=6.dp.toPx(),center=at);drawCircle(Color(0xFF91F2D2),radius=4.dp.toPx(),center=at)}}}
 }
}
