package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlin.math.abs

@Serializable data class AtlasPoint(val lon:Double,val lat:Double)
@Serializable data class AtlasPolygon(val rings:List<List<AtlasPoint>>)
@Serializable data class AtlasCountry(val id:String,val sourceName:String,val polygons:List<AtlasPolygon>)
@Serializable data class AtlasRegion(val id:String,val sourceName:String,val sourceOwner:String,val polygons:List<AtlasPolygon>)
@Serializable data class AtlasCity(val id:String,val name:String,val point:AtlasPoint,val regionId:String?=null)
@Serializable data class AtlasWater(val id:String,val name:String,val point:AtlasPoint)
@Serializable data class GlobalAtlas(val countries:List<AtlasCountry>,val regions:List<AtlasRegion>,val cities:List<AtlasCity>,val waters:List<AtlasWater>,val countryLevel:Boolean) {
 val vertexCount:Int get()=regions.sumOf{r->r.polygons.sumOf{p->p.rings.sumOf{it.size}}}
}
object GlobalAtlasImport {
 private fun prop(f:JsonObject,key:String)=f["properties"]?.jsonObject?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
 private fun featureId(f:JsonObject)=f.getValue("id").jsonPrimitive.content.also{require(it.matches(Regex("[A-Za-z0-9_.:-]{1,80}"))){"地图要素 ID 无效"}}
 private fun label(s:String)=s.also{require(it.length<=120&&it.none{c->c.isISOControl()}){"地图名称无效"}}
 private fun point(a:JsonArray):AtlasPoint{
  require(a.size==2){"不支持的坐标维度"}
  val x=a[0].jsonPrimitive.double;val y=a[1].jsonPrimitive.double
  require(x.isFinite()&&y.isFinite()&&x in -180.0..180.0&&y in -90.0..90.0){"经纬度超限"}
  return AtlasPoint(x,y)
 }
 fun parse(source:ByteArray):GlobalAtlas {
  val layers=APlusMapImport.read(source)
  val preview=APlusMapImport.preview(layers)
  require(preview.countries in 1..512&&preview.regions in 1..12000&&preview.cities<=30000&&preview.waters<=5000){"图层规模超限"}
  var vertices=0
  fun polygon(a:JsonArray):AtlasPolygon {
   require(a.size in 1..1024)
   return AtlasPolygon(a.map{r->
    val arr=r.jsonArray;require(arr.size in 4..12000)
    vertices+=arr.size;require(vertices<=350000){"地图顶点数量超限"}
    val ring=arr.map{point(it.jsonArray)}
    require(ring.first()==ring.last()&&ring.dropLast(1).distinct().size>=3){"多边形边界无效"}
    ring
   })
  }
  fun geometry(f:JsonObject):List<AtlasPolygon>{
   val g=f.getValue("geometry").jsonObject
   val coordinates=g.getValue("coordinates").jsonArray
   return when(g.getValue("type").jsonPrimitive.content){
    "Polygon"->listOf(polygon(coordinates))
    "MultiPolygon"->coordinates.map{polygon(it.jsonArray)}.also{require(it.isNotEmpty()&&it.size<=2000)}
    else->error("区域必须为多边形")
   }
  }
  fun <T> layer(name:String,convert:(JsonObject)->T)=layers[name]?.map{convert(it.jsonObject)}.orEmpty()
  val countries=layer("country_simple.json"){f->
   val id=prop(f,"cid");require(id.matches(Regex("[A-Za-z0-9_.:-]{1,80}")))
   AtlasCountry(id,label(prop(f,"name")),geometry(f))
  }
  val owners=countries.map{it.id}.toSet();require(owners.size==countries.size){"重复国家 ID"}
  val regions=layer("region_simple.json"){f->
   val owner=prop(f,"cid");require(owner in owners){"区域所属国家无效"}
   AtlasRegion("r-"+featureId(f),label(prop(f,"name")),owner,geometry(f))
  }
  require(regions.map{it.id}.toSet().size==regions.size){"重复区域 ID"}
  val index=regions.flatMap{r->r.polygons.map{p->IndexedPolygon(r.id,p)}}
  fun place(f:JsonObject)=point(f.getValue("geometry").jsonObject.getValue("coordinates").jsonArray)
  val cities=layer("city.json"){f->
   val p=place(f)
   // Source city records may not specify ownership. Only a unique geometric match is accepted.
   val hits=index.asSequence().filter{it.contains(p)}.map{it.id}.distinct().take(2).toList()
   AtlasCity("c-"+featureId(f),label(prop(f,"label")),p,hits.singleOrNull())
  }
  require(cities.map{it.id}.toSet().size==cities.size)
  val waters=layer("water.json"){f->AtlasWater("w-"+featureId(f),label(prop(f,"label")),place(f))}
  require(waters.map{it.id}.toSet().size==waters.size)
  return GlobalAtlas(countries,regions,cities,waters,preview.countryLevel)
 }
 internal class IndexedPolygon(val id:String,val shape:AtlasPolygon){
  private val outer=shape.rings.first()
  private val minX=outer.minOf{it.lon};private val maxX=outer.maxOf{it.lon}
  private val minY=outer.minOf{it.lat};private val maxY=outer.maxOf{it.lat}
  fun contains(p:AtlasPoint):Boolean{
   if(p.lon !in minX..maxX||p.lat !in minY..maxY)return false
   // Strict interior only. A point on any ring is left unassigned for manual review.
   return ring(p,outer)==1&&shape.rings.drop(1).all{ring(p,it)==0}
  }
 }
 private fun ring(p:AtlasPoint,points:List<AtlasPoint>):Int{
  var inside=false
  for(i in 0 until points.lastIndex){
   val a=points[i];val b=points[i+1]
   val cross=(p.lon-a.lon)*(b.lat-a.lat)-(p.lat-a.lat)*(b.lon-a.lon)
   if(abs(cross)<1e-10&&p.lon in minOf(a.lon,b.lon)..maxOf(a.lon,b.lon)&&p.lat in minOf(a.lat,b.lat)..maxOf(a.lat,b.lat))return -1
   if((a.lat>p.lat)!=(b.lat>p.lat)&&p.lon<(b.lon-a.lon)*(p.lat-a.lat)/(b.lat-a.lat)+a.lon)inside=!inside
  }
  return if(inside)1 else 0
 }
}
