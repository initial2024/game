package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalFoundedState(val parent:String,val region:String,val year:Int,val month:Int)
object GlobalIndependenceEngine{
 private const val maxFounded=32
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,region:String):String?=problemFor(atlas,c,region,c.home)
 private fun problemFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,parent:String):String?{
  if(!c.stateSuccession||c.year>=9999)return "未开启国家兴衰或达到年份上限"
  if(parent !in c.countries||parent in c.fallenStates)return "原国家不存在"
  if(parent==c.home&&!GlobalLifeEngine.canGovern(c))return "当前无统治权"
  if(c.dynamicCountries.size>=maxFounded||(1..maxFounded).none{"dyn-state-$it" !in c.countries})return "动态国家已达上限"
  if(c.dynamicCountries.values.any{it.region==region})return "该区域已有独立国家身份，请使用复国机制"
  if(GlobalStateSuccession.restorationTarget(atlas,c,region)!=null)return "该区域存在亡国复国资格"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(owners[region]!=parent||owners.values.count{it==parent}<2)return "须保留原国家至少一块领地"
  if(c.wars.any{it.attacker==parent||it.defender==parent}||c.seaConflict?.let{it.attacker==parent||it.defender==parent}==true)return "交战期间不可释放独立地区"
  if(c.units.any{it.region==region}||c.marches.any{region in it.remaining})return "须先撤出驻军及相关行军"
  if(c.countries.getValue(parent).population<2)return "人口不足"
  return null
 }
 fun release(atlas:GlobalAtlas,c:GlobalCampaign,region:String):GlobalCampaign=releaseFor(atlas,c,region,c.home)
 internal fun releaseFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,parent:String):GlobalCampaign{
  val reason=problemFor(atlas,c,region,parent);require(reason==null){reason.orEmpty()}
  val index=(1..maxFounded).first{"dyn-state-$it" !in c.countries}
  val id="dyn-state-$index"
  val regionData=atlas.regions.first{it.id==region}
  val old=c.countries.getValue(parent)
  val count=GlobalCampaignEngine.owners(atlas,c).values.count{it==parent}
  val population=(old.population/count).coerceIn(1,old.population-1)
  val treasury=old.treasury/count
  val name=(regionData.sourceName.ifBlank{region}.take(100)+"独立国").take(120)
  val fresh=GlobalCountryState(name,population,treasury,tax=old.tax,stability=50,prosperity=old.prosperity,technology=old.technology.toMap())
  val result=c.copy(countries=c.countries+(parent to old.copy(population=old.population-population,treasury=old.treasury-treasury))+(id to fresh),
   dynamicCountries=c.dynamicCountries+(id to GlobalFoundedState(parent,region,c.year,c.month)),
   warOwners=c.warOwners+(region to id),regionOwners=c.regionOwners-region,
   diplomacy=if(parent==c.home)c.diplomacy+(id to 60)else c.diplomacy,
   notes=(c.notes+"【天下】${old.name}的${regionData.sourceName}地区建立$name，人口$population，财政$treasury。").takeLast(32))
  return GlobalTerritoryHistory.record(c,GlobalNpcEngine.recordRestoration(result,parent,id))
 }
 internal fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.stateSuccession||!c.autonomousWorld||c.year>=9999||c.dynamicCountries.size>=maxFounded)return c
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val grouped=owners.entries.groupBy({it.value},{it.key})
  for(id in grouped.keys.sorted()){
   if(id==c.home||id in c.fallenStates)continue
   val n=c.countries.getValue(id)
   if(n.stability>25||grouped.getValue(id).size<2)continue
   val rng=Random(c.seed xor c.year.toLong()*12289L xor id.hashCode().toLong())
   if(rng.nextInt(100)>=15)continue
   val available=grouped.getValue(id).sorted().filter{problemFor(atlas,c,it,id)==null}
   if(available.isNotEmpty())return releaseFor(atlas,c,available[rng.nextInt(available.size)],id)
  }
  return c
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val base=atlas.countries.map{it.id}.toSet()
  val d=c.dynamicCountries
  val regions=atlas.regions.map{it.id}.toSet()
  require(d.size<=maxFounded&&d.keys.none{it in base}&&d.keys.all{it.startsWith("dyn-state-")&&(it.removePrefix("dyn-state-").toIntOrNull()?:0) in 1..maxFounded})
  require(d.values.map{it.region}.distinct().size==d.size)
  for((id,v) in d){
   require(v.parent in c.countries&&v.parent!=id&&v.region in regions&&v.year in -5000..c.year&&v.month in 0..11&&(v.year<c.year||v.month<=c.month))
   var ancestor=v.parent;val visited=mutableSetOf(id)
   while(ancestor in d){require(visited.add(ancestor));ancestor=d.getValue(ancestor).parent}
   require(ancestor in base)
  }
 }
}
