package cn.chronicle.core

import kotlin.math.abs

data class AtlasSelection(val kind:String,val id:String)
class AtlasHitIndex(private val atlas:GlobalAtlas,private val owner:Map<String,String> = atlas.regions.associate{it.id to it.sourceOwner}) {
 private val regions=atlas.regions.flatMap{r->r.polygons.map{p->GlobalAtlasImport.IndexedPolygon(r.id,p)}}
 fun at(point:AtlasPoint,cityRadius:Double=0.0,visibleOwner:String?=null):AtlasSelection? {
  require(cityRadius.isFinite()&&cityRadius>=0)
  if(!point.lon.isFinite()||!point.lat.isFinite()||point.lon !in -180.0..180.0||point.lat !in -90.0..90.0)return null
  if(cityRadius>0){
   val hits=atlas.cities.asSequence().filter{visibleOwner==null||owner[it.regionId]==visibleOwner}.map{c->
    val x=c.point.lon-point.lon;val y=c.point.lat-point.lat;c to (x*x+y*y)
   }.filter{it.second<=cityRadius*cityRadius}.sortedBy{it.second}.take(2).toList()
   if(hits.isNotEmpty()&&(hits.size==1||abs(hits[0].second-hits[1].second)>1e-10))return AtlasSelection("city",hits.first().first.id)
  }
  val hits=regions.asSequence().filter{it.contains(point)}.map{it.id}.distinct().take(2).toList()
  return hits.singleOrNull()?.let{AtlasSelection("region",it)}
 }
}
