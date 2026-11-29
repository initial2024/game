package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalStateRecord(val country:String,val year:Int,val month:Int,val restored:Boolean,val sponsor:String?=null)
object GlobalStateSuccession {
 const val restoreFee=50L
 private const val historyLimit=128
 fun canEliminate(c:GlobalCampaign,id:String)=c.stateSuccession&&id!=c.home
 fun setEnabled(atlas:GlobalAtlas,c:GlobalCampaign,enabled:Boolean):GlobalCampaign{
  require(c.home in atlas.countries.map{it.id})
  require(enabled||c.fallenStates.isEmpty()){"存在亡国记录的国家须先复国"}
  if(enabled==c.stateSuccession)return c
  val next=c.copy(stateSuccession=enabled,notes=(c.notes+if(enabled)"【天下】启用国家兴衰；玩家最后领地仍受保护。"else"【天下】关闭新增亡国规则。").takeLast(32))
  // Do not invent past events for old saves: only observe future territory transitions.
  return next
 }
 internal fun reconcile(atlas:GlobalAtlas,before:GlobalCampaign,after:GlobalCampaign):GlobalCampaign{
  if(!after.stateSuccession)return after
  val previously=GlobalCampaignEngine.owners(atlas,before).values.toSet()
  val now=GlobalCampaignEngine.owners(atlas,after).values.toSet()
  val lost=(previously-now-after.home-after.fallenStates).sorted()
  if(lost.isEmpty())return after
  val fallen=after.fallenStates+lost
  val stopped=after.wars.filter{it.attacker in fallen||it.defender in fallen}
  val units=after.units.filter{it.owner !in fallen}
  val unitIds=units.map{it.id}.toSet()
  val records=lost.map{GlobalStateRecord(it,after.year,after.month,false)}
  val states=after.countries.mapValues{(id,n)->if(id in lost)n.copy(research=null,fleet=0)else n}
  val history=stopped.map{GlobalWarRecord(it.attacker,it.defender,it.target,after.year,"因国家失去全部领地而终止")}
  return after.copy(fallenStates=fallen,stateHistory=(after.stateHistory+records).takeLast(historyLimit),
   countries=states,wars=after.wars-stopped.toSet(),warHistory=(after.warHistory+history).takeLast(128),
   units=units,marches=after.marches.filter{it.unitId in unitIds},tradePartners=after.tradePartners-fallen,
   alliances=after.alliances.filterNot{it.first in fallen||it.second in fallen},restorationPledges=after.restorationPledges.filterNot{it.donor in fallen},
   protectorates=after.protectorates.filterNot{it.protector in fallen||it.subject in fallen},annualDefenseClaims=after.annualDefenseClaims.filterNot{it.protector in fallen||it.subject in fallen},market=after.market.filterKeys{it !in fallen},
   seaConflict=after.seaConflict?.takeUnless{it.attacker in fallen||it.defender in fallen},
   seaAccess=after.seaAccess?.takeUnless{it.defender in fallen},
   notes=(after.notes+lost.map{"【天下】${states.getValue(it).name}失去全部领地；国家身份留档，财政与研究暂停。"}).takeLast(32))
 }
 fun restorationTarget(atlas:GlobalAtlas,c:GlobalCampaign,region:String):String?{
  val source=atlas.regions.firstOrNull{it.id==region}?.sourceOwner?:return null
  if(source in c.fallenStates)return source
  return c.dynamicCountries.entries.firstOrNull{region in it.value.foundingRegions&&it.key in c.fallenStates}?.key
 }
 fun restoreProblem(atlas:GlobalAtlas,c:GlobalCampaign,region:String):String?=restoreProblemFor(atlas,c,region,c.home)
 internal fun restoreProblemFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,sponsor:String):String?{
  if(!c.stateSuccession||sponsor !in c.countries||sponsor in c.fallenStates)return "未启用兴衰或援助国不存在"
  if(sponsor==c.home&&!GlobalLifeEngine.canGovern(c))return "当前无统治权"
  val original=restorationTarget(atlas,c,region)?:return "没有符合条件的亡国原属领地"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(original !in c.fallenStates||owners[region]!=sponsor)return "仅可释放援助国掌控的亡国原属领地"
  if(owners.values.count{it==sponsor}<=1)return "不能释放援助国最后领地"
  if(c.year>=9999)return "达到年份上限"
  if(c.wars.any{it.attacker==sponsor||it.defender==sponsor}||c.seaConflict?.let{it.attacker==sponsor||it.defender==sponsor}==true)return "本国交战期间不可复国"
  if(c.units.any{it.region==region}||c.marches.any{region in it.remaining})return "须先撤出驻军或取消相关行军"
  if(c.countries.getValue(sponsor).treasury<restoreFee)return "国库不足"
  if(c.countries.getValue(original).treasury>100000000000L-restoreFee)return "受援国资金达到上限"
  return null
 }
 fun restore(atlas:GlobalAtlas,c:GlobalCampaign,region:String):GlobalCampaign=restoreFor(atlas,c,region,c.home)
 internal fun restoreFor(atlas:GlobalAtlas,c:GlobalCampaign,region:String,sponsor:String):GlobalCampaign{
  val reason=restoreProblemFor(atlas,c,region,sponsor);require(reason==null){reason.orEmpty()}
  val original=restorationTarget(atlas,c,region)?:error("亡国身份不存在")
  val home=c.countries.getValue(sponsor);val other=c.countries.getValue(original)
  val count=GlobalCampaignEngine.owners(atlas,c).values.count{it==sponsor}
  val transfer=minOf(home.population/count,home.population-1,100000000000L-other.population)
  val grant=restoreFee
  val next=c.copy(fallenStates=c.fallenStates-original,
   stateHistory=(c.stateHistory+GlobalStateRecord(original,c.year,c.month,true,sponsor)).takeLast(historyLimit),
   warOwners=if(atlas.regions.first{it.id==region}.sourceOwner==original)c.warOwners-region else c.warOwners+(region to original),regionOwners=c.regionOwners-region,
   countries=c.countries+(sponsor to home.copy(treasury=home.treasury-grant,population=home.population-transfer))+
     (original to other.copy(treasury=other.treasury+grant,population=other.population+transfer,stability=maxOf(40,other.stability))),
   diplomacy=if(sponsor==c.home)c.diplomacy+(original to 60)else c.diplomacy,
   notes=(c.notes+"【天下】${home.name}释放原属区域，支持${other.name}复国；转移人口$transfer、资金$grant，原历史身份延续。").takeLast(32))
  val restored=GlobalNpcEngine.recordRestoration(next,sponsor,original)
  return GlobalTerritoryHistory.record(c,GlobalRestorationAid.fulfill(restored,original,sponsor))
 }
 internal fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.stateSuccession||!c.autonomousWorld||c.fallenStates.isEmpty()||c.year>=9999)return c
  var x=c;var restored=0;val used=mutableSetOf<String>()
  val candidates=atlas.regions.filter{restorationTarget(atlas,c,it.id)!=null}.sortedBy{it.id}
  val offset=if(candidates.isEmpty())0 else Math.floorMod(c.year,candidates.size)
  for(region in candidates.drop(offset)+candidates.take(offset)){
   if(restored>=2)break
   val original=restorationTarget(atlas,x,region.id)?:continue
   if(original !in x.fallenStates)continue
   val recent=x.stateHistory.lastOrNull{it.country==original}
   if(recent!=null&&recent.year>=x.year)continue
   val sponsor=GlobalCampaignEngine.owners(atlas,x)[region.id]?:continue
   if(sponsor==x.home||sponsor in used)continue
   val n=x.countries.getValue(sponsor)
   if(n.stability<65||n.treasury<250L||restoreProblemFor(atlas,x,region.id,sponsor)!=null)continue
   val affinity=GlobalNpcEngine.relation(x,sponsor,original)
   val chance=(when{affinity>=60->25;affinity>=40->15;else->8}+10*GlobalRestorationAid.eligibleDonors(x,original,sponsor).size).coerceAtMost(65)
   val rng=Random(x.seed xor (x.year.toLong()*6700417L) xor region.id.hashCode().toLong())
   if(rng.nextInt(100)>=chance)continue
   x=restoreFor(atlas,x,region.id,sponsor);used.add(sponsor);restored++
  }
  return x
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  require(c.stateHistory.size<=historyLimit)
  require(c.stateSuccession||c.fallenStates.isEmpty())
  val owned=GlobalCampaignEngine.owners(atlas,c).values.toSet()
  require(c.fallenStates.all{it!=c.home&&it in c.countries&&it !in owned&&c.countries.getValue(it).research==null&&c.countries.getValue(it).fleet==0})
  require(c.units.none{it.owner in c.fallenStates}&&c.tradePartners.none{it in c.fallenStates})
  require(c.wars.none{it.attacker in c.fallenStates||it.defender in c.fallenStates})
  require(c.seaConflict?.let{it.attacker in c.fallenStates||it.defender in c.fallenStates}!=true)
  require(c.seaAccess?.let{it.defender in c.fallenStates}!=true)
  require(c.stateHistory.all{it.country!=c.home&&it.country in c.countries&&it.year in -5000..c.year&&it.month in 0..11&&(it.year<c.year||it.month<=c.month)&&(it.sponsor==null||it.restored&&it.sponsor in c.countries&&it.sponsor!=it.country)})
 }
}
