package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalMarch(val unitId:Int,val remaining:List<String>)
object GlobalMarchEngine {
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 fun locked(c:GlobalCampaign,id:Int)=c.marches.any{it.unitId==id}||c.wars.any{id in it.participantIds}
 fun route(atlas:GlobalAtlas,c:GlobalCampaign,id:Int,destination:String,index:GlobalBorderIndex=GlobalBorderIndex(atlas),owner:String=c.home):List<String>{
  val unit=c.units.firstOrNull{it.id==id}?:return emptyList()
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(unit.owner!=owner||owners[unit.region]!=owner||owners[destination]!=owner||unit.region==destination)return emptyList()
  val previous=mutableMapOf<String,String?>(unit.region to null)
  val queue=ArrayDeque<String>();queue.add(unit.region)
  while(queue.isNotEmpty()){
   val here=queue.removeFirst();if(here==destination)break
   for(next in index.neighbors(here).sorted())if(owners[next]==owner&&next !in previous){previous[next]=here;queue.add(next)}
  }
  if(destination !in previous)return emptyList()
  val path=mutableListOf<String>();var here=destination
  while(here!=unit.region){path.add(here);here=previous.getValue(here)?:return emptyList()}
  return path.asReversed().takeIf{it.size<=512}.orEmpty()
 }
 fun order(atlas:GlobalAtlas,c:GlobalCampaign,id:Int,destination:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  require(c.year<9999&&!locked(c,id)){"编制已受命或达到年份上限"}
  require(c.marches.size<128){"全球行军任务已达上限"}
  val path=route(atlas,c,id,destination);require(path.isNotEmpty()){"没有连续的本国陆地通路"}
  return note(c.copy(marches=c.marches+GlobalMarch(id,path)),"【军政】已安排分段行军，每月通过一个相邻区域，预计${path.size}个月。")
 }
 fun cancel(c:GlobalCampaign,id:Int):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  require(c.marches.any{it.unitId==id}&&c.units.any{it.id==id&&it.owner==c.home})
  return note(c.copy(marches=c.marches.filterNot{it.unitId==id}),"【军政】撤销剩余行军，保留当前驻地。")
 }
 private fun stepWithIndex(c:GlobalCampaign,owners:Map<String,String>,index:GlobalBorderIndex):GlobalCampaign{
  if(c.marches.isEmpty())return c
  val units=c.units.associateBy{it.id}.toMutableMap();val pending=mutableListOf<GlobalMarch>();var x=c
  for(m in c.marches.sortedBy{it.unitId}){
   val u=units[m.unitId];val dest=m.remaining.first()
   if(u==null||owners[u.region]!=u.owner||owners[dest]!=u.owner||dest !in index.neighbors(u.region)){
    x=note(x,"【军政】行军因通路或归属变化中止。");continue
   }
   units[u.id]=u.copy(region=dest)
   if(m.remaining.size>1)pending.add(m.copy(remaining=m.remaining.drop(1))) else x=note(x,"【军政】${u.name}抵达预定驻地。")
  }
  return x.copy(units=c.units.map{units.getValue(it.id)},marches=pending)
 }
 internal fun step(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign=
  if(c.marches.isEmpty())c else stepWithIndex(c,GlobalCampaignEngine.owners(atlas,c),GlobalBorderIndex(atlas))
 internal fun finishYear(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(c.marches.isEmpty())return c
  val owners=GlobalCampaignEngine.owners(atlas,c);val index=GlobalBorderIndex(atlas);var x=c
  repeat(12-c.month){if(x.marches.isNotEmpty())x=stepWithIndex(x,owners,index)}
  return x
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  require(c.month in 0..11)
  val regions=atlas.regions.map{it.id}.toSet()
  require(c.marches.size<=128&&c.marches.map{it.unitId}.distinct().size==c.marches.size)
  require(c.marches.all{m->c.units.any{it.id==m.unitId}&&c.wars.none{m.unitId in it.participantIds}&&m.remaining.size in 1..512&&m.remaining.distinct().size==m.remaining.size&&m.remaining.all{it in regions}})
 }
}
