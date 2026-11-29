package cn.chronicle.core

data class AtlasFocusBounds(val left:Double,val top:Double,val right:Double,val bottom:Double){
 init{require(listOf(left,top,right,bottom).all{it.isFinite()}&&left in 0.0..360.0&&right in left..360.0&&top in 0.0..180.0&&bottom in top..180.0)}
}
object AtlasCountryFocus{
 fun neighbors(owners:Map<String,String>,country:String,index:GlobalBorderIndex):List<String> = owners.asSequence().filter{it.value==country}.flatMap{index.neighbors(it.key).asSequence()}.mapNotNull{owners[it]}.filter{it!=country}.distinct().sorted().toList()
 fun bounds(atlas:GlobalAtlas,owners:Map<String,String>,country:String):AtlasFocusBounds?{
  val owned=atlas.regions.filter{owners[it.id]==country}
  if(owned.isEmpty())return null
  val components=owned.flatMap{r->r.polygons.map{p->
   val ring=p.rings.first()
   AtlasFocusBounds(ring.minOf{it.lon}+180,90-ring.maxOf{it.lat},ring.maxOf{it.lon}+180,90-ring.minOf{it.lat})
  }}
  if(components.isEmpty())return null
  val union=AtlasFocusBounds(components.minOf{it.left},components.minOf{it.top},components.maxOf{it.right},components.maxOf{it.bottom})
  // Equirectangular map cannot wrap the date line. Focus the largest visible component
  // for very dispersed countries; full-world mode retains every component.
  return if(union.right-union.left>180.0)components.maxByOrNull{(it.right-it.left)*(it.bottom-it.top)} else union
 }
}
