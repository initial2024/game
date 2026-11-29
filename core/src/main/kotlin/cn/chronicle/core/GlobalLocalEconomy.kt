package cn.chronicle.core

import kotlinx.serialization.Serializable

/** Local trends persist independently of the national balance. Census is a partition, not additional population. */
@Serializable data class GlobalLocalTrend(val weight:Int=1000,val prosperity:Int=40,val lastIncome:Long=0)
object GlobalLocalEconomy {
 data class Census(val regions:Map<String,Long>,val cities:Map<String,Long>,val unallocated:Map<String,Long>)
 internal fun distribute(total:Long,weights:Map<String,Long>):Map<String,Long>{
  if(weights.isEmpty())return emptyMap()
  val sum=weights.values.sum()
  require(total>=0&&weights.values.all{it>0}&&sum>0)
  val result=weights.mapValues{(_,w)->
   if(total<=Long.MAX_VALUE/w)total*w/sum else java.math.BigInteger.valueOf(total).multiply(java.math.BigInteger.valueOf(w)).divide(java.math.BigInteger.valueOf(sum)).longValueExact()
  }.toMutableMap()
  val remaining=(total-result.values.sum()).toInt()
  for(id in weights.keys.sorted().take(remaining))result[id]=result.getValue(id)+1
  return result
 }
 fun census(atlas:GlobalAtlas,c:GlobalCampaign):Census{
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val byOwner=owners.entries.groupBy({it.value},{it.key})
  val byRegion=atlas.cities.filter{it.regionId!=null}.groupBy{it.regionId}
  val regional=mutableMapOf<String,Long>();val urban=mutableMapOf<String,Long>();val unallocated=mutableMapOf<String,Long>()
  for((owner,n) in c.countries){
   val ids=byOwner[owner].orEmpty()
   if(ids.isEmpty()){unallocated[owner]=n.population;continue}
   regional+=distribute(n.population,ids.associateWith{id->
    (1L+byRegion[id].orEmpty().size+(c.regionalDevelopment[id]?:0))*(c.regionTrends[id]?.weight?:1000)
   })
  }
  for((id,pop) in regional){
   val cities=byRegion[id].orEmpty()
   if(cities.isEmpty())continue
   val mean=cities.sumOf{c.cities.getValue(it.id).development}/cities.size
   val share=(20+mean*5).coerceIn(25,70)
   urban+=distribute(pop*share/100,cities.associate{it.id to (c.cities.getValue(it.id).development.toLong()*(c.cityTrends[it.id]?.weight?:1000))})
  }
  return Census(regional,urban,unallocated)
 }
 /** Replaces the previous fixed city-development income, never adds a second copy. */
 fun cityIncome(c:GlobalCampaign,id:String,region:String?):Long{
  if(region==null)return 0
  val dev=c.cities.getValue(id).development.toLong()
  val trend=c.cityTrends[id]?:GlobalLocalTrend()
  val gross=dev*(60+trend.prosperity)/100
  return if(region in c.annualContested||c.wars.any{it.target==region})gross/2 else gross
 }
 fun evolve(atlas:GlobalAtlas,closing:GlobalCampaign,next:GlobalCampaign):GlobalCampaign{
  val oldOwners=GlobalCampaignEngine.owners(atlas,closing)
  val owners=GlobalCampaignEngine.owners(atlas,next)
  val closingContested=closing.annualContested+closing.wars.map{it.target}
  val contested=closingContested+next.wars.map{it.target}
  fun step(old:GlobalLocalTrend,owner:String?,region:String?,development:Int,buildings:Int,last:Long):GlobalLocalTrend{
   if(owner==null||region==null)return old.copy(lastIncome=0)
   val state=next.countries.getValue(owner)
   val damage=region in contested||oldOwners[region]!=owner
   val delta=if(damage)-8 else if(state.stability<40)-3 else (1+development/3+buildings/5).coerceAtMost(6)
   val prosperity=(old.prosperity+delta).coerceIn(0,100)
   val movement=if(damage)-8 else if(state.stability<40)-3 else ((prosperity-40)/10+development/3).coerceIn(-4,8)
   val weight=(old.weight.toLong()*(100+movement)/100).coerceIn(100,100000).toInt()
   return GlobalLocalTrend(weight,prosperity,last)
  }
  val regions=atlas.regions.associate{r->
   val level=next.regionalDevelopment[r.id]?:0
   val net=GlobalRegionalEconomy.net(GlobalRegionalEconomy.profile(closing.seed,r.id),closing.regionalDevelopment[r.id]?:0,r.id in closingContested)
   r.id to step(closing.regionTrends[r.id]?:GlobalLocalTrend(),owners[r.id],r.id,level,next.construction["region:"+r.id]?.values?.sum()?:0,net)
  }
  val cities=atlas.cities.associate{city->
   city.id to step(closing.cityTrends[city.id]?:GlobalLocalTrend(),owners[city.regionId],city.regionId,next.cities.getValue(city.id).development,next.construction["city:"+city.id]?.values?.sum()?:0,cityIncome(closing,city.id,city.regionId))
  }
  return next.copy(regionTrends=regions,cityTrends=cities)
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val regionIds=atlas.regions.map{it.id}.toHashSet();val cityIds=atlas.cities.map{it.id}.toHashSet()
  require(c.regionTrends.keys.all{it in regionIds}&&c.cityTrends.keys.all{it in cityIds})
  require((c.regionTrends.values+c.cityTrends.values).all{it.weight in 100..100000&&it.prosperity in 0..100&&it.lastIncome in 0..100})
 }
}
