package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalReunification(val country:String,val parent:String,val year:Int,val month:Int,val regions:Set<String>)
object GlobalReunificationEngine{
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,subject:String):String?=problemFor(atlas,c,subject,c.home)
 private fun problemFor(atlas:GlobalAtlas,c:GlobalCampaign,subject:String,parent:String):String?{
  if(!c.stateSuccession||c.year>=9999||subject==c.home||parent in c.fallenStates||subject in c.fallenStates)return "当前不可归并"
  if(c.dynamicCountries[subject]?.parent!=parent)return "仅支持新国家与其原国家协商归并"
  if(parent==c.home&&!GlobalLifeEngine.canGovern(c))return "当前无统治权"
  if(GlobalNpcEngine.relation(c,parent,subject)<90)return "双方外交关系须达到90"
  if(!GlobalAllianceEngine.active(c,parent,subject))return "双方须存在有效盟约"
  if(c.wars.any{it.attacker in listOf(parent,subject)||it.defender in listOf(parent,subject)}||c.seaConflict?.let{it.attacker in listOf(parent,subject)||it.defender in listOf(parent,subject)}==true)return "交战期间不可归并"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val land=owners.filterValues{it==subject}.keys
  if(land.isEmpty()||subject !in AtlasCountryFocus.neighbors(owners,parent,GlobalBorderIndex(atlas)))return "双方须有现有陆地接壤"
  if(c.units.any{it.owner==subject}||c.marches.any{m->m.remaining.any{it in land}})return "须先解除归并国军队及相关行军"
  val a=c.countries.getValue(parent);val b=c.countries.getValue(subject)
  if(a.population>100000000000L-b.population+1||a.treasury>100000000000L-b.treasury)return "原国家人口或国库容量不足"
  return null
 }
 fun merge(atlas:GlobalAtlas,c:GlobalCampaign,subject:String)=mergeFor(atlas,c,subject,c.home)
 internal fun mergeFor(atlas:GlobalAtlas,c:GlobalCampaign,subject:String,parent:String):GlobalCampaign{
  val reason=problemFor(atlas,c,subject,parent);require(reason==null){reason.orEmpty()}
  val land=GlobalCampaignEngine.owners(atlas,c).filterValues{it==subject}.keys.toSet()
  val a=c.countries.getValue(parent);val b=c.countries.getValue(subject)
  val next=c.copy(warOwners=c.warOwners+land.associateWith{parent},regionOwners=c.regionOwners-land,
   countries=c.countries+(parent to a.copy(population=a.population+b.population-1,treasury=a.treasury+b.treasury))+(subject to b.copy(population=1,treasury=0)),
   reunifications=(c.reunifications+GlobalReunification(subject,parent,c.year,c.month,land)).takeLast(64))
  val merged=GlobalStateSuccession.reconcile(atlas,c,next)
  return GlobalTerritoryHistory.record(c,merged.copy(notes=(merged.notes+"【天下】${b.name}与${a.name}和平归并；国家历史身份保留。").takeLast(32)))
 }
 internal fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.autonomousWorld||!c.stateSuccession)return c
  for((id,record) in c.dynamicCountries.toSortedMap()){
   if(record.parent==c.home||id==c.home||c.year-record.year<3)continue
   if(Random(c.seed xor c.year.toLong()*65537L xor id.hashCode().toLong()).nextInt(100)>=10)continue
   if(problemFor(atlas,c,id,record.parent)==null)return mergeFor(atlas,c,id,record.parent)
  }
  return c
 }
 fun verify(c:GlobalCampaign){
  require(c.reunifications.size<=64)
  require(c.reunifications.all{it.country in c.dynamicCountries&&c.dynamicCountries.getValue(it.country).parent==it.parent&&it.regions.isNotEmpty()&&it.year in -5000..c.year&&it.month in 0..11&&(it.year<c.year||it.month<=c.month)})
 }
}
