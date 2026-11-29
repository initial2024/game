package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalUnit(val id:Int,val owner:String,val name:String,val region:String,val readiness:Int=50)
@Serializable data class GlobalResearch(val field:String,val dueYear:Int)
object GlobalDevelopmentEngine {
 val fields=listOf("农业","工艺","航运","教育")
 fun fieldName(era:String,field:String)=when(field){
  "工艺"->if(era in listOf("近代","现代"))"工业"else"工艺"
  "航运"->if(era=="现代")"现代交通"else"航运"
  else->field
 }
 fun researchCost(n:GlobalCountryState,field:String)=30L*(1+(n.technology[field]?:0))
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 fun research(c:GlobalCampaign,field:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val n=c.countries.getValue(c.home)
  require(field in fields&&n.research==null&&c.year<9999&&(n.technology[field]?:0)<5){"项目无效、已有研究或达到上限"}
  val cost=researchCost(n,field)
  require(n.treasury>=cost){"国库不足"}
  return note(c.copy(countries=c.countries+(c.home to n.copy(treasury=n.treasury-cost,research=GlobalResearch(field,c.year+1)))),"【发展】启动${fieldName(c.era,field)}研究，下一年完成。")
 }
 fun technologyIncome(n:GlobalCountryState)=((n.technology["农业"]?:0)*3L+(n.technology["工艺"]?:0)*4L)
 fun advance(c:GlobalCampaign):GlobalCampaign{
  var completed=0
  val next=c.countries.mapValues{(id,old)->
   if(id in c.fallenStates)return@mapValues old
   var n=old
   old.research?.let{r->if(r.dueYear<=c.year){
    n=n.copy(technology=n.technology+(r.field to ((n.technology[r.field]?:0)+1).coerceAtMost(5)),research=null)
    completed++
   }}
   if((id!=c.home||!GlobalLifeEngine.canGovern(c))&&n.research==null&&c.year<9999&&n.stability>=55){
    val field=fields.minByOrNull{n.technology[it]?:0}!!
    val cost=researchCost(n,field)
    if((n.technology[field]?:0)<5&&n.treasury>=cost+100)n=n.copy(treasury=n.treasury-cost,research=GlobalResearch(field,c.year+1))
   }
   n
  }
  val result=c.copy(countries=next)
  return if(completed>0)note(result,"【发展】本年度全球完成${completed}项研究。")else result
 }
 fun verify(c:GlobalCampaign){
  require(c.countries.values.all{n->n.technology.keys.all{it in fields}&&n.technology.values.all{it in 0..5}&&(n.research==null||n.research.field in fields&&n.research.dueYear==c.year+1&&(n.technology[n.research.field]?:0)<5)})
 }
}
object GlobalUnitEngine {
 const val cost=30L
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 private fun domestic(atlas:GlobalAtlas,c:GlobalCampaign,region:String)=GlobalCampaignEngine.owners(atlas,c)[region]==c.home
 fun create(atlas:GlobalAtlas,c:GlobalCampaign,region:String,name:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val n=c.countries.getValue(c.home)
  require(domestic(atlas,c,region)&&!GlobalConstruction.blocked(c,region)&&GlobalLifeEngine.nameValid(name)){"须选择本国区域与有效名称"}
  require(c.units.size<256&&c.units.count{it.owner==c.home}<20&&c.nextUnitId<Int.MAX_VALUE){"编制达到上限"}
  val fee=if(GlobalCampaignEngine.perk(c,"FREE_BUILD"))0L else cost
  require(n.treasury>=fee){"国库不足"}
  val unit=GlobalUnit(c.nextUnitId,c.home,name,region)
  return note(c.copy(units=c.units+unit,nextUnitId=c.nextUnitId+1,countries=c.countries+(c.home to n.copy(treasury=n.treasury-fee))),"【军政】建立虚构编制$name，支出$fee。")
 }
 data class Supply(val gain:Int,val cost:Long,val problem:String?)
 fun supplyPlan(atlas:GlobalAtlas,c:GlobalCampaign,id:Int,amount:Int=20,owner:String=c.home):Supply{
  val unit=c.units.firstOrNull{it.id==id&&it.owner==owner}?:return Supply(0,0,"编制不存在或无权操作")
  val gain=minOf(amount.coerceIn(0,100),100-unit.readiness);val fee=(gain+1L)/2L
  val problem=when{
   owner==c.home&&!GlobalLifeEngine.canGovern(c)->"当前人物无军政权限"
   GlobalCampaignEngine.owners(atlas,c)[unit.region]!=owner->"驻地已易主"
   GlobalMarchEngine.locked(c,id)->"参战或行军中不能补充"
   GlobalConstruction.blocked(c,unit.region)->"驻地仍在交战"
   gain==0->"战备已满或数量无效"
   c.countries.getValue(owner).treasury<fee->"国库不足"
   else->null
  }
  return Supply(gain,fee,problem)
 }
 fun supply(atlas:GlobalAtlas,c:GlobalCampaign,id:Int,amount:Int=20):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  return supplyFor(atlas,c,id,amount,c.home)
 }
 internal fun supplyFor(atlas:GlobalAtlas,c:GlobalCampaign,id:Int,amount:Int,owner:String):GlobalCampaign{
  val plan=supplyPlan(atlas,c,id,amount,owner);require(plan.problem==null){plan.problem.orEmpty()}
  val n=c.countries.getValue(owner);val unit=c.units.first{it.id==id}
  return note(c.copy(units=c.units.map{if(it.id==id)it.copy(readiness=it.readiness+plan.gain)else it},countries=c.countries+(owner to n.copy(treasury=n.treasury-plan.cost))),"【军政】${unit.name}补充战备${plan.gain}，支出${plan.cost}。")
 }
 fun relocate(atlas:GlobalAtlas,c:GlobalCampaign,id:Int,region:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val unit=c.units.firstOrNull{it.id==id}?:error("编制不存在")
  require(c.wars.none{id in it.participantIds}&&c.marches.none{it.unitId==id}){"参战或行军编制须等待完成或撤销行军"}
  require(unit.owner==c.home&&domestic(atlas,c,unit.region)&&domestic(atlas,c,region)&&unit.region!=region){"仅允许在本国有效区域间调整驻地"}
  return note(c.copy(units=c.units.map{if(it.id==id)it.copy(region=region)else it}),"【军政】${unit.name}调整游戏驻地。")
 }
 fun dismiss(c:GlobalCampaign,id:Int):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  require(c.wars.none{id in it.participantIds}&&c.marches.none{it.unitId==id}){"参战或行军编制须等待完成或撤销行军"}
  require(c.units.any{it.id==id&&it.owner==c.home}){"编制不存在或无权操作"}
  return note(c.copy(units=c.units.filterNot{it.id==id}),"【军政】解除一项虚构编制。")
 }
 fun pruneDisplaced(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val locked=c.wars.flatMap{it.participantIds}.toSet()
  val kept=c.units.filter{owners[it.region]==it.owner||it.id in locked}
  if(kept.size==c.units.size)return c
  return note(c.copy(units=kept,marches=c.marches.filter{m->kept.any{it.id==m.unitId}}),"【军政】驻地易主的非参战编制已解除。")
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val states=c.countries.toMutableMap()
  val locked=c.wars.flatMap{it.participantIds}.toSet()
  val kept=c.units.filter{owners[it.region]==it.owner||it.id in locked}.sortedBy{it.id}
  val updated=kept.map{u->
   if(owners[u.region]!=u.owner)return@map u
   val n=states.getValue(u.owner)
   val funded=n.treasury>=2L
   if(funded)states[u.owner]=n.copy(treasury=n.treasury-2)
   u.copy(readiness=(u.readiness+if(funded)2 else -10).coerceIn(0,100))
  }
  val result=c.copy(countries=states,units=updated,marches=c.marches.filter{m->updated.any{it.id==m.unitId}})
  return if(kept.size<c.units.size)note(result,"【军政】驻地易主的编制已解除。")else result
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val regions=atlas.regions.map{it.id}.toSet()
  require(c.units.size<=256&&c.units.map{it.id}.distinct().size==c.units.size&&c.nextUnitId>0)
  require(c.units.all{it.id in 1 until c.nextUnitId&&it.owner in c.countries&&it.region in regions&&GlobalLifeEngine.nameValid(it.name)&&it.readiness in 0..100})
  require(c.units.groupingBy{it.owner}.eachCount().values.all{it<=20})
 }
}
