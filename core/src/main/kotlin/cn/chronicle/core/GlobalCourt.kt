package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalLocalOffice(val owner:String,val generation:Int=1,val misconduct:Int,val evidence:Int=0,val inspectedYear:Int?=null,val reliefYear:Int?=null)
object GlobalCourtEngine {
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 private fun cityOwner(atlas:GlobalAtlas,c:GlobalCampaign,id:String):String?{
  val city=atlas.cities.firstOrNull{it.id==id}?:return null
  return city.regionId?.let{GlobalCampaignEngine.owners(atlas,c)[it]}
 }
 private fun initial(c:GlobalCampaign,id:String,owner:String)=GlobalLocalOffice(owner,misconduct=Random(c.seed xor id.hashCode().toLong() xor owner.hashCode().toLong()).nextInt(0,26))
 fun office(atlas:GlobalAtlas,c:GlobalCampaign,id:String):GlobalLocalOffice?{
  val owner=cityOwner(atlas,c,id)?:return null
  return c.localOffices[id]?.takeIf{it.owner==owner}?:initial(c,id,owner)
 }
 private fun domestic(atlas:GlobalAtlas,c:GlobalCampaign,id:String):GlobalLocalOffice {
  GlobalLifeEngine.requireGovern(c)
  val office=office(atlas,c,id)?:error("城市归属不明")
  require(office.owner==c.home){"只能治理当前本国城市"}
  return office
 }
 fun inspect(atlas:GlobalAtlas,c:GlobalCampaign,id:String):GlobalCampaign{
  val office=domestic(atlas,c,id);val n=c.countries.getValue(c.home)
  require(office.inspectedYear!=c.year&&n.treasury>=5){"每城每年最多巡查一次，需要5资金"}
  return note(c.copy(localOffices=c.localOffices+(id to office.copy(evidence=office.misconduct,inspectedYear=c.year)),countries=c.countries+(c.home to n.copy(treasury=n.treasury-5))),"【巡查】地方账目已核验，发现可追缴款${office.misconduct}。")
 }
 fun rectify(atlas:GlobalAtlas,c:GlobalCampaign,id:String):GlobalCampaign{
  val office=domestic(atlas,c,id);val n=c.countries.getValue(c.home)
  require(office.evidence>0&&office.evidence==office.misconduct&&office.inspectedYear==c.year&&office.generation<10000){"须先取得本年度有效账目证据"}
  val replacement=office.copy(generation=office.generation+1,misconduct=0,evidence=0)
  return note(c.copy(localOffices=c.localOffices+(id to replacement),appointees=c.appointees-("city:"+id),countries=c.countries+(c.home to n.copy(treasury=(n.treasury+office.evidence).coerceAtMost(100000000000L),stability=(n.stability+1).coerceAtMost(100)))),"【整饬】按游戏账目追回${office.evidence}，更换地方官。")
 }
 fun relief(atlas:GlobalAtlas,c:GlobalCampaign,id:String):GlobalCampaign{
  val office=domestic(atlas,c,id);val n=c.countries.getValue(c.home)
  require(office.reliefYear!=c.year&&n.treasury>=15){"每城每年最多赈济一次，需要15资金"}
  return note(c.copy(localOffices=c.localOffices+(id to office.copy(reliefYear=c.year)),countries=c.countries+(c.home to n.copy(treasury=n.treasury-15,stability=(n.stability+2).coerceAtMost(100)))),"【赈济】地方救济支出15，改善本国稳定。")
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val cityOwners=atlas.cities.associate{it.id to owners[it.regionId]}
  // Clear stale office data following a transfer. Uninspected offices remain implicit.
  val offices=c.localOffices.filter{(id,o)->cityOwners[id]==o.owner}.mapValues{(id,o)->
   val drift=Random(c.seed xor c.year.toLong()*1013L xor id.hashCode().toLong()).nextInt(0,4)
   val official=c.appointees["city:"+id]?.takeIf{it.owner==o.owner}
   val prevention=if(official!=null&&official.loyalty>=80)2 else if(official!=null&&official.loyalty>=60)1 else 0
   o.copy(misconduct=(o.misconduct+(drift-prevention).coerceAtLeast(0)).coerceAtMost(100),evidence=0)
  }
  return GlobalAppointments.prune(atlas,c.copy(localOffices=offices))
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.cities.map{it.id}.toSet()
  require(c.localOffices.keys.all{it in ids})
  require(c.localOffices.values.all{it.owner in c.countries&&it.generation in 1..10000&&it.misconduct in 0..100&&it.evidence in 0..it.misconduct&&(it.inspectedYear==null||it.inspectedYear<=c.year)&&(it.reliefYear==null||it.reliefYear<=c.year)})
 }
}
