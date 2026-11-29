package cn.chronicle.core

import kotlin.random.Random

/** Stable synthetic settlements for source maps with no city layer. Keep this v1 algorithm
 * unchanged for old saves: coordinates and IDs are derived solely from the original atlas hash. */
object GlobalSyntheticCities {
 const val prefix="sim-city-v1-"
 fun generated(id:String)=id.startsWith(prefix)
 fun enrich(source:GlobalAtlas,hash:String):GlobalAtlas{
  if(source.cities.isNotEmpty())return source
  require(hash.matches(Regex("[a-f0-9]{64}")))
  val seed=hash.take(15).toLong(16)
  val groups=source.regions.sortedBy{it.id}.groupBy{it.sourceOwner}.toSortedMap().values
  val ordered=groups.flatMap{it.take(1)}+groups.flatMap{it.drop(1)}
  val result=mutableListOf<AtlasCity>()
  val all=source.regions.flatMap{r->r.polygons.map{GlobalAtlasImport.IndexedPolygon(r.id,it)}}
  val stems=listOf("青","云","安","明","景","平","宁","沧","岚","远","昭","永")
  val endings=listOf("川","原","城","邑","关","镇","阳","泽","谷","岭","泉","台")
  val used=mutableSetOf<String>()
  for(region in ordered.take(512)){
   val random=Random(seed xor region.id.fold(17L){a,ch->a*1000003L+ch.code})
   val point=region.polygons.sortedByDescending{p->val r=p.rings.first();(r.maxOf{it.lon}-r.minOf{it.lon})*(r.maxOf{it.lat}-r.minOf{it.lat})}.take(4).firstNotNullOfOrNull{p->
    val ring=p.rings.first();val left=ring.minOf{it.lon};val right=ring.maxOf{it.lon};val bottom=ring.minOf{it.lat};val top=ring.maxOf{it.lat}
    if(right-left>180||right<=left||top<=bottom)null else{
     val polygon=GlobalAtlasImport.IndexedPolygon(region.id,p)
     (0..64).asSequence().map{i->if(i==0)AtlasPoint((left+right)/2,(bottom+top)/2)else AtlasPoint(left+(right-left)*random.nextDouble(),bottom+(top-bottom)*random.nextDouble())}
      .firstOrNull{candidate->polygon.contains(candidate)&&all.asSequence().filter{it.contains(candidate)}.map{it.id}.distinct().take(2).toList()==listOf(region.id)}
    }
   }?:continue
   val base=stems[random.nextInt(stems.size)]+endings[random.nextInt(endings.size)]
   var name=base;var suffix=2;while(!used.add(name)){name=base+suffix;suffix++}
   result+=AtlasCity(prefix+region.id,name,point,region.id)
  }
  return source.copy(cities=result)
 }
 /** Only add city states to a legacy save previously validated against the unmodified atlas. */
 fun migrate(source:GlobalAtlas,enriched:GlobalAtlas,c:GlobalCampaign,hash:String):GlobalCampaign{
  if(c.cities.keys==enriched.cities.map{it.id}.toSet())return c
  require(source.cities.isEmpty()&&enriched.cities.all{generated(it.id)})
  GlobalCampaignEngine.verify(source,c,hash)
  return c.copy(cities=enriched.cities.associate{it.id to GlobalCityState()},notes=(c.notes+"【城邑】补全架空城邑，原疆域及历史不变。").takeLast(32))
 }
}
