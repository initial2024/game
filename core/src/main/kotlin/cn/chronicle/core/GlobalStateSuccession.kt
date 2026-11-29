package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalStateRecord(val country:String,val year:Int,val month:Int,val restored:Boolean)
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
   seaConflict=after.seaConflict?.takeUnless{it.attacker in fallen||it.defender in fallen},
   seaAccess=after.seaAccess?.takeUnless{it.defender in fallen},
   notes=(after.notes+lost.map{"【天下】${states.getValue(it).name}失去全部领地；国家身份留档，财政与研究暂停。"}).takeLast(32))
 }
 fun restoreProblem(atlas:GlobalAtlas,c:GlobalCampaign,region:String):String?{
  if(!c.stateSuccession||!GlobalLifeEngine.canGovern(c))return "未启用兴衰或当前无统治权"
  val original=atlas.regions.firstOrNull{it.id==region}?.sourceOwner?:return "区域不存在"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(original !in c.fallenStates||owners[region]!=c.home)return "仅可释放本国掌控的亡国原属领地"
  if(owners.values.count{it==c.home}<=1)return "不能释放本国最后领地"
  if(c.year>=9999)return "达到年份上限"
  if(c.wars.any{it.attacker==c.home||it.defender==c.home}||c.seaConflict!=null)return "本国交战期间不可复国"
  if(c.units.any{it.region==region}||c.marches.any{region in it.remaining})return "须先撤出驻军或取消相关行军"
  if(c.countries.getValue(c.home).treasury<restoreFee)return "国库不足"
  return null
 }
 fun restore(atlas:GlobalAtlas,c:GlobalCampaign,region:String):GlobalCampaign{
  val reason=restoreProblem(atlas,c,region);require(reason==null){reason.orEmpty()}
  val original=atlas.regions.first{it.id==region}.sourceOwner
  val home=c.countries.getValue(c.home);val other=c.countries.getValue(original)
  val count=GlobalCampaignEngine.owners(atlas,c).values.count{it==c.home}
  val transfer=minOf(home.population/count,home.population-1,100000000000L-other.population)
  val grant=minOf(restoreFee,100000000000L-other.treasury)
  val next=c.copy(fallenStates=c.fallenStates-original,
   stateHistory=(c.stateHistory+GlobalStateRecord(original,c.year,c.month,true)).takeLast(historyLimit),
   warOwners=c.warOwners-region,regionOwners=c.regionOwners-region,
   countries=c.countries+(c.home to home.copy(treasury=home.treasury-grant,population=home.population-transfer))+
     (original to other.copy(treasury=other.treasury+grant,population=other.population+transfer,stability=maxOf(40,other.stability))),
   diplomacy=c.diplomacy+(original to 60),
   notes=(c.notes+"【天下】释放原属区域，${other.name}复国；转移人口$transfer、资金$grant，原历史身份延续。").takeLast(32))
  return GlobalTerritoryHistory.record(c,next)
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
  require(c.stateHistory.all{it.country!=c.home&&it.country in c.countries&&it.year in -5000..c.year&&it.month in 0..11&&(it.year<c.year||it.month<=c.month)})
 }
}
