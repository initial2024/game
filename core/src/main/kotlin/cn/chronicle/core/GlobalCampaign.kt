package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

// Separate global campaign; no changes to the original four-region World.
@Serializable data class GlobalCountryState(val name:String,val population:Long,val treasury:Long,val tax:Int=15,val stability:Int=60,val prosperity:Int=40)
@Serializable data class GlobalCityState(val development:Int=1)
@Serializable data class GlobalCampaign(val mapHash:String,val home:String,val era:String,val year:Int,val seed:Long,
 val countries:Map<String,GlobalCountryState>,val cities:Map<String,GlobalCityState>,
 val diplomacy:Map<String,Int> = emptyMap(),val notes:List<String> = emptyList())
object GlobalCampaignEngine {
 val eras=listOf("古代","中世纪","近代","现代","架空")
 fun create(atlas:GlobalAtlas,hash:String,home:String,era:String,year:Int,seed:Long):GlobalCampaign {
  require(hash.matches(Regex("[0-9a-f]{64}"))&&home in atlas.countries.map{it.id}&&era in eras&&year in -5000..3000)
  val counts=atlas.regions.groupingBy{it.sourceOwner}.eachCount()
  val countries=atlas.countries.associate{c->
   val count=counts[c.id]?:0
   // Synthetic scenario starting parameters, NOT current or historical census data.
   c.id to GlobalCountryState(c.sourceName.ifBlank{c.id},10000L+count*20000L,100L+count*15L)
  }
  return GlobalCampaign(hash,home,era,year,seed,countries,atlas.cities.associate{it.id to GlobalCityState()},notes=listOf("架空初始国情：来源地图的疆域与名称，不代表真实历史人口和经济。"))
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign,hash:String) {
  require(c.mapHash==hash&&hash.matches(Regex("[0-9a-f]{64}"))&&c.home in c.countries&&c.era in eras&&c.year in -5000..9999)
  require(c.countries.keys==atlas.countries.map{it.id}.toSet()&&c.cities.keys==atlas.cities.map{it.id}.toSet())
  require(c.countries.values.all{it.name.length in 1..120&&it.population in 1..100000000000L&&it.treasury in 0..100000000000L&&it.tax in 5..35&&it.stability in 0..100&&it.prosperity in 0..100})
  require(c.cities.values.all{it.development in 1..10}&&c.diplomacy.keys.all{it!=c.home&&it in c.countries}&&c.diplomacy.values.all{it in 0..100}&&c.notes.size<=32)
 }
 private fun note(c:GlobalCampaign,text:String)=c.copy(notes=(c.notes+text).takeLast(32))
 private fun updateHome(c:GlobalCampaign,n:GlobalCountryState)=c.copy(countries=c.countries+(c.home to n))
 fun setTax(c:GlobalCampaign,delta:Int):GlobalCampaign {
  require(delta in listOf(-2,2));val n=c.countries.getValue(c.home);val tax=n.tax+delta;require(tax in 5..35){"税率须在5%至35%"}
  return note(updateHome(c,n.copy(tax=tax)),"第${c.year}年：本国税率调整至$tax%。")
 }
 fun renameHome(c:GlobalCampaign,name:String):GlobalCampaign {
  require(name.isNotBlank()&&name.length<=50&&name.none{it.isISOControl()}){"国名无效"}
  return note(updateHome(c,c.countries.getValue(c.home).copy(name=name)),"第${c.year}年：本国更名为$name。")
 }
 fun invest(atlas:GlobalAtlas,c:GlobalCampaign,cityId:String):GlobalCampaign {
  val city=atlas.cities.find{it.id==cityId}?:error("城市不存在")
  require(atlas.regions.any{it.id==city.regionId&&it.sourceOwner==c.home}){"仅可建设当前本国且归属已确认的城市"}
  val old=c.cities.getValue(cityId);val n=c.countries.getValue(c.home)
  require(old.development<10){"已达建设上限"}
  val cost=20L*old.development;require(n.treasury>=cost){"国库不足"}
  return note(updateHome(c,n.copy(treasury=n.treasury-cost)).copy(cities=c.cities+(cityId to old.copy(development=old.development+1))),"第${c.year}年：${city.name}建设投入$cost，发展等级+1。")
 }
 fun envoy(c:GlobalCampaign,target:String):GlobalCampaign {
  require(target!=c.home&&target in c.countries){"请选择外国"}
  val n=c.countries.getValue(c.home);require(n.treasury>=15){"国库不足"}
  val previous=c.diplomacy[target]?:50;require(previous<100){"关系已达上限"}
  return note(updateHome(c,n.copy(treasury=n.treasury-15)).copy(diplomacy=c.diplomacy+(target to (previous+5).coerceAtMost(100))),"第${c.year}年：向${c.countries.getValue(target).name}派使，支出15。")
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign {
  require(c.year<9999){"达到模拟年份上限"}
  val owners=atlas.regions.associate{it.id to it.sourceOwner}
  val urban=atlas.cities.mapNotNull{city->owners[city.regionId]?.let{it to c.cities.getValue(city.id).development}}.groupingBy{it.first}.fold(0){acc,item->acc+item.second}
  val next=c.countries.mapValues{(id,n)->
   val rng=Random(c.seed xor (c.year.toLong()*1000003L) xor id.hashCode().toLong())
   val income=(n.population/1000*n.tax/100+(urban[id]?:0)).coerceAtLeast(1)
   val expense=(n.population/6000+5).coerceAtLeast(1)
   val growth=if(n.stability>=40)rng.nextInt(0,3) else -1
   val stability=(n.stability+(if(n.tax>25)-2 else if(n.tax<12)1 else 0)+if(n.treasury+income<expense)-2 else 0).coerceIn(0,100)
   n.copy(population=(n.population+n.population*growth/100).coerceIn(1,100000000000L),treasury=(n.treasury+income-expense).coerceIn(0,100000000000L),stability=stability,prosperity=(n.prosperity+if(income>=expense)1 else -1).coerceIn(0,100))
  }
  return note(c.copy(year=c.year+1,countries=next),"第${c.year+1}年：${next.size}国财政、人口与稳定独立结算；本国国库${next.getValue(c.home).treasury}。")
 }
}
