package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalFoundedState(val parent:String,val region:String,val year:Int,val month:Int,val additionalRegions:Set<String> = emptySet()){
 val foundingRegions:Set<String> get()=additionalRegions+region
}
object GlobalIndependenceEngine{
 private const val maxFounded=32
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,region:String):String?=problemFor(atlas,c,region,c.home)
 private fun problemFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,parent:String):String?{
  if(!c.stateSuccession||c.year>=9999)return "未开启国家兴衰或达到年份上限"
  if(parent !in c.countries||parent in c.fallenStates)return "原国家不存在"
  if(parent==c.home&&!GlobalLifeEngine.canGovern(c))return "当前无统治权"
  if(c.dynamicCountries.size>=maxFounded||(1..maxFounded).none{"dyn-state-$it" !in c.countries})return "动态国家已达上限"
  if(c.dynamicCountries.values.any{region in it.foundingRegions})return "该区域已有独立国家身份，请使用复国机制"
  if(GlobalStateSuccession.restorationTarget(atlas,c,region)!=null)return "该区域存在亡国复国资格"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(owners[region]!=parent||owners.values.count{it==parent}<2)return "须保留原国家至少一块领地"
  if(c.wars.any{it.attacker==parent||it.defender==parent}||c.seaConflict?.let{it.attacker==parent||it.defender==parent}==true)return "交战期间不可释放独立地区"
  if(c.units.any{it.region==region}||c.marches.any{region in it.remaining})return "须先撤出驻军及相关行军"
  if(c.countries.getValue(parent).population<2)return "人口不足"
  return null
 }
 fun release(atlas:GlobalAtlas,c:GlobalCampaign,region:String):GlobalCampaign=releaseFor(atlas,c,region,c.home)
 fun candidates(atlas:GlobalAtlas,c:GlobalCampaign,anchor:String,selected:Set<String>):List<String>{
  if(anchor !in selected||selected.size>=4)return emptyList()
  val borders=GlobalBorderIndex(atlas)
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(owners.values.count{it==c.home}<=selected.size+1)return emptyList()
  return selected.flatMap{borders.neighbors(it)}.distinct().filter{it !in selected&&problemFor(atlas,c,it,c.home)==null}.sorted()
 }
 fun groupProblem(atlas:GlobalAtlas,c:GlobalCampaign,anchor:String,group:Set<String>,parent:String=c.home):String?{
  if(anchor !in group||group.size !in 1..4)return "请选择1至4个区域且包含起始区域"
  for(region in group){val reason=problemFor(atlas,c,region,parent);if(reason!=null)return reason}
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(owners.values.count{it==parent}<=group.size)return "须保留原国家至少一块领地"
  val index=GlobalBorderIndex(atlas)
  val reached=mutableSetOf(anchor)
  while(true){val more=reached.flatMap{index.neighbors(it)}.filter{it in group}.toSet()-reached;if(more.isEmpty())break;reached.addAll(more)}
  if(reached!=group)return "独立区域须连续接壤"
  return null
 }
 fun releaseGroup(atlas:GlobalAtlas,c:GlobalCampaign,anchor:String,group:Set<String>):GlobalCampaign=releaseGroupFor(atlas,c,anchor,group,c.home)
 internal fun releaseFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,parent:String):GlobalCampaign=releaseGroupFor(atlas,c,region,setOf(region),parent)
 internal fun releaseGroupFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,group:Set<String>,parent:String):GlobalCampaign{
  val reason=groupProblem(atlas,c,region,group,parent);require(reason==null){reason.orEmpty()}
  val index=(1..maxFounded).first{"dyn-state-$it" !in c.countries}
  val id="dyn-state-$index"
  val regionData=atlas.regions.first{it.id==region}
  val old=c.countries.getValue(parent)
  val count=GlobalCampaignEngine.owners(atlas,c).values.count{it==parent}
  val population=(old.population*group.size/count).coerceIn(1,old.population-1)
  val treasury=old.treasury*group.size/count
  val name=(regionData.sourceName.ifBlank{region}.take(100)+"独立国").take(120)
  val fresh=GlobalCountryState(name,population,treasury,tax=old.tax,stability=50,prosperity=old.prosperity,technology=old.technology.toMap(),identity=old.identity?.let{GlobalEraSociety.forNewState(c.era,c.seed,id)})
  val result=c.copy(countries=c.countries+(parent to old.copy(population=old.population-population,treasury=old.treasury-treasury))+(id to fresh),
   dynamicCountries=c.dynamicCountries+(id to GlobalFoundedState(parent,region,c.year,c.month,group-region)),
   warOwners=c.warOwners+group.associateWith{id},regionOwners=c.regionOwners-group,
   diplomacy=if(parent==c.home)c.diplomacy+(id to 60)else c.diplomacy,
   notes=(c.notes+"【天下】${old.name}的${regionData.sourceName}等${group.size}个地区建立$name，人口$population，财政$treasury。").takeLast(32))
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
   if(available.isNotEmpty()){
    val anchor=available[rng.nextInt(available.size)]
    val group=linkedSetOf(anchor);val borders=GlobalBorderIndex(atlas)
    val limit=minOf(4,grouped.getValue(id).size-1,if(n.stability<=15)3 else 1)
    while(group.size<limit){val candidates=group.flatMap{borders.neighbors(it)}.distinct().filter{it in available&&it !in group}.sorted();if(candidates.isEmpty())break;group.add(candidates[rng.nextInt(candidates.size)])}
    return releaseGroupFor(atlas,c,anchor,group,id)
   }
  }
  return c
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val base=atlas.countries.map{it.id}.toSet()
  val d=c.dynamicCountries
  val regions=atlas.regions.map{it.id}.toSet()
  require(d.size<=maxFounded&&d.keys.none{it in base}&&d.keys.all{it.startsWith("dyn-state-")&&(it.removePrefix("dyn-state-").toIntOrNull()?:0) in 1..maxFounded})
  require(d.values.flatMap{it.foundingRegions}.let{it.size==it.distinct().size})
  val index=if(d.isEmpty())null else GlobalBorderIndex(atlas)
  for((id,v) in d){
   require(v.additionalRegions.size<=3&&v.region !in v.additionalRegions&&v.foundingRegions.all{it in regions})
   val connected=mutableSetOf(v.region)
   while(true){val more=connected.flatMap{index!!.neighbors(it)}.filter{it in v.foundingRegions}.toSet()-connected;if(more.isEmpty())break;connected.addAll(more)}
   require(connected==v.foundingRegions)
   require(v.parent in c.countries&&v.parent!=id&&v.region in regions&&v.year in -5000..c.year&&v.month in 0..11&&(v.year<c.year||v.month<=c.month))
   var ancestor=v.parent;val visited=mutableSetOf(id)
   while(ancestor in d){require(visited.add(ancestor));ancestor=d.getValue(ancestor).parent}
   require(ancestor in base)
  }
 }
}
