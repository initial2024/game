package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalAlliance(val first:String,val second:String,val untilYear:Int)
object GlobalAllianceEngine{
 const val fee=15L
 private fun pair(a:String,b:String)=GlobalNpcEngine.pair(a,b)
 private fun conflict(c:GlobalCampaign,a:String,b:String)=c.wars.any{pair(it.attacker,it.defender)==pair(a,b)}||c.seaConflict?.let{pair(it.attacker,it.defender)==pair(a,b)}==true
 fun active(c:GlobalCampaign,a:String,b:String)=c.alliances.any{pair(it.first,it.second)==pair(a,b)&&it.untilYear>c.year}
 fun problem(c:GlobalCampaign,a:String,b:String):String?=when{
  a==b||a !in c.countries||b !in c.countries||a in c.fallenStates||b in c.fallenStates->"须选择两个存续国家"
  a==c.home&&!GlobalLifeEngine.canGovern(c)->"当前无统治权"
  c.year>=9999->"达到年份上限"
  active(c,a,b)->"已有盟约"
  c.alliances.size>=64||listOf(a,b).any{id->c.alliances.count{it.first==id||it.second==id}>=4}->"盟约达到上限"
  conflict(c,a,b)->"双方存在战事"
  GlobalNpcEngine.relation(c,a,b)<80->"外交关系须达到80"
  c.countries.getValue(a).treasury<fee||c.countries.getValue(b).treasury<fee->"双方均须具备15资金"
  else->null
 }
 fun sign(c:GlobalCampaign,b:String)=signFor(c,c.home,b)
 internal fun signFor(c:GlobalCampaign,a:String,b:String):GlobalCampaign{
  val reason=problem(c,a,b);require(reason==null){reason.orEmpty()}
  val (first,second)=pair(a,b);val an=c.countries.getValue(a);val bn=c.countries.getValue(b)
  return c.copy(alliances=c.alliances+GlobalAlliance(first,second,minOf(9999,c.year+5)),countries=c.countries+(a to an.copy(treasury=an.treasury-fee))+(b to bn.copy(treasury=bn.treasury-fee)),notes=(c.notes+"【外交】${an.name}与${bn.name}建立五年互不侵犯盟约。").takeLast(32))
 }
 fun leave(c:GlobalCampaign,b:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c);require(active(c,c.home,b))
  return c.copy(alliances=c.alliances.filterNot{pair(it.first,it.second)==pair(c.home,b)},notes=(c.notes+"【外交】已退出盟约。").takeLast(32))
 }
 internal fun expire(c:GlobalCampaign)=c.copy(alliances=c.alliances.filter{it.untilYear>c.year})
 internal fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign,blocked:Set<Pair<String,String>>):GlobalCampaign{
  if(!c.autonomousWorld||c.year>=9999)return c
  val owners=GlobalCampaignEngine.owners(atlas,c);val borders=GlobalBorderIndex(atlas)
  var x=c;var signed=0
  for(r in c.foreignRelations.filter{it.affinity>=80}.sortedWith(compareBy<GlobalForeignRelation>{it.first}.thenBy{it.second})){
   if(signed>=2)break
   if(pair(r.first,r.second) in blocked||r.second !in AtlasCountryFocus.neighbors(owners,r.first,borders)||problem(x,r.first,r.second)!=null)continue
   if(x.countries.getValue(r.first).treasury<100||x.countries.getValue(r.second).treasury<100)continue
   x=signFor(x,r.first,r.second);signed++
  }
  return x
 }
 fun verify(c:GlobalCampaign){
  require(c.alliances.size<=64&&c.alliances.map{it.first to it.second}.distinct().size==c.alliances.size)
  require(c.alliances.flatMap{listOf(it.first,it.second)}.groupingBy{it}.eachCount().values.all{it<=4})
  require(c.alliances.all{it.first<it.second&&it.first in c.countries&&it.second in c.countries&&it.first !in c.fallenStates&&it.second !in c.fallenStates&&it.untilYear>c.year&&it.untilYear<=9999&&!conflict(c,it.first,it.second)})
 }
}
