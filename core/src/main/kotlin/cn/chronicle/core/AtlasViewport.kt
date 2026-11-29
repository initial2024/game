package cn.chronicle.core

import kotlin.math.max
import kotlin.math.min

/** Equirectangular projection with one scale for both axes, bounded pan and focal zoom. */
data class AtlasCamera(val zoom:Double=1.0,val centerX:Double=180.0,val centerY:Double=90.0)
class AtlasViewport(val width:Double,val height:Double){
 init{require(width.isFinite()&&height.isFinite()&&width>0&&height>0)}
 private val cover=max(width/360.0,height/180.0)
 val minZoom=min(width/360.0,height/180.0)/cover
 fun scale(camera:AtlasCamera)=cover*camera.zoom.coerceIn(minZoom,24.0)
 fun clamp(camera:AtlasCamera):AtlasCamera{
  require(camera.zoom.isFinite()&&camera.centerX.isFinite()&&camera.centerY.isFinite())
  val z=camera.zoom.coerceIn(minZoom,24.0)
  val s=cover*z
  val hx=min(180.0,width/(2*s));val hy=min(90.0,height/(2*s))
  return AtlasCamera(z,camera.centerX.coerceIn(hx,360.0-hx),camera.centerY.coerceIn(hy,180.0-hy))
 }
 fun fit(bounds:AtlasFocusBounds):AtlasCamera{
  val spanX=(bounds.right-bounds.left).coerceAtLeast(6.0)
  val spanY=(bounds.bottom-bounds.top).coerceAtLeast(6.0)
  val targetScale=min(width/(spanX*1.40+8.0),height/(spanY*1.40+8.0))
  return clamp(AtlasCamera(targetScale/cover,(bounds.left+bounds.right)/2,(bounds.top+bounds.bottom)/2))
 }
 fun origin(camera:AtlasCamera):Pair<Double,Double>{val c=clamp(camera);val s=scale(c);return width/2-c.centerX*s to height/2-c.centerY*s}
 fun screen(camera:AtlasCamera,point:AtlasPoint):Pair<Double,Double>{val (x,y)=origin(camera);val s=scale(camera);return x+(point.lon+180)*s to y+(90-point.lat)*s}
 fun point(camera:AtlasCamera,x:Double,y:Double):AtlasPoint?{val (ox,oy)=origin(camera);val s=scale(camera);val lon=(x-ox)/s-180;val lat=90-(y-oy)/s;return if(lon in -180.000001..180.000001&&lat in -90.000001..90.000001)AtlasPoint(lon.coerceIn(-180.0,180.0),lat.coerceIn(-90.0,90.0))else null}
 fun move(camera:AtlasCamera,x:Double,y:Double,dx:Double,dy:Double,factor:Double):AtlasCamera{
  val old=clamp(camera);val oldScale=scale(old);val z=(old.zoom*factor).coerceIn(minZoom,24.0);val nextScale=cover*z
  val wx=old.centerX+(x-width/2)/oldScale;val wy=old.centerY+(y-height/2)/oldScale
  return clamp(AtlasCamera(z,wx-(x+dx-width/2)/nextScale,wy-(y+dy-height/2)/nextScale))
 }
}
