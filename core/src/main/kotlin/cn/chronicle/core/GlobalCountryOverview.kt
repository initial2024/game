package cn.chronicle.core

data class GlobalCountrySummary(val id:String,val name:String,val originalRegions:Int,val currentRegions:Int,val cities:Int,val units:Int,val population:Long,val treasury:Long,val stability:Int,val fallen:Boolean=false,val localTreasury:Long=0,val identity:GlobalEraIdentity?=null,val sourceName:String?=null){
 val territorialStatus:String get()=when{
  fallen->"亡国 · 身份保留"
  currentRegions==0&&originalRegions==0->"原图无明确领地"
  currentRegions==0->"失去全部领地"
  currentRegions>originalRegions->"疆域扩张"
  currentRegions<originalRegions->"疆域收缩"
  else->"领地数量持平"
 }
}
object GlobalCountryOverview{
 // Derived view only: does not remove country identities or modify save references.
 fun summarize(atlas:GlobalAtlas,c:GlobalCampaign):List<GlobalCountrySummary>{
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val original=atlas.regions.groupingBy{it.sourceOwner}.eachCount()+c.dynamicCountries.mapValues{it.value.foundingRegions.size}
  val current=owners.values.groupingBy{it}.eachCount()
  val cities=atlas.cities.mapNotNull{owners[it.regionId]}.groupingBy{it}.eachCount()
  val units=c.units.filter{owners[it.region]==it.owner}.groupingBy{it.owner}.eachCount()
  val local=GlobalRegionalFinance.totalByOwner(c,owners)
  val sourceNames=atlas.countries.associate{it.id to it.sourceName}
  return c.countries.map{(id,n)->GlobalCountrySummary(id,n.name,original[id]?:0,current[id]?:0,cities[id]?:0,units[id]?:0,n.population,n.treasury,n.stability,id in c.fallenStates,local[id]?:0L,n.identity,sourceNames[id])}
   .sortedWith(compareByDescending<GlobalCountrySummary>{it.currentRegions}.thenByDescending{it.treasury}.thenBy{it.id})
 }
}
