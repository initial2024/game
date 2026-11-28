package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalTruce(val first:String,val second:String,val untilYear:Int)
object GlobalPeaceEngine {
 const val fee=40L
 private fun between(a:String,b:String,x:String,y:String)=a==x&&b==y||a==y&&b==x
 fun active(c:GlobalCampaign,a:String,b:String)=c.truces.any{between(a,b,it.first,it.second)&&c.year<it.untilYear}
 fun problem(c:GlobalCampaign,target:String):String?=when{
  !GlobalLifeEngine.canGovern(c)->"当前人物无权议和"
  target==c.home||target !in c.countries->"请选择交战外国"
  c.year>=9999->"达到年份上限"
  c.wars.none{between(c.home,target,it.attacker,it.defender)}&&c.seaConflict?.let{between(c.home,target,it.attacker,it.defender)}!=true->"双方没有待结算战事"
  c.countries.getValue(c.home).treasury<fee->"国库不足"
  c.truces.size>=64->"停战协议达到上限"
  else->null
 }
 fun negotiate(c:GlobalCampaign,target:String):GlobalCampaign{
  val error=problem(c,target);require(error==null){error.orEmpty()}
  val fronts=c.wars.filter{between(c.home,target,it.attacker,it.defender)}
  val naval=c.seaConflict?.takeIf{between(c.home,target,it.attacker,it.defender)}
  val home=c.countries.getValue(c.home);val other=c.countries.getValue(target)
  val truce=GlobalTruce(minOf(c.home,target),maxOf(c.home,target),minOf(9999,c.year+2))
  val history=fronts.map{GlobalWarRecord(it.attacker,it.defender,it.target,c.year,"议和停战 · 领地不变，动员费不退")}
  return GlobalConflictYear.remember(c).copy(wars=c.wars-fronts.toSet(),seaConflict=if(naval!=null)null else c.seaConflict,seaAccess=c.seaAccess?.takeUnless{it.defender==target},warHistory=(c.warHistory+history).takeLast(128),truces=c.truces+truce,
   countries=c.countries+(c.home to home.copy(treasury=home.treasury-fee))+(target to other.copy(treasury=(other.treasury+fee).coerceAtMost(100000000000L))),
   diplomacy=c.diplomacy+(target to maxOf(30,c.diplomacy[target]?:50)),notes=(c.notes+"【外交】与${other.name}达成架空停战协议，支付$fee，至${truce.untilYear}年初到期；现有领土不变。").takeLast(32))
 }
 internal fun expire(c:GlobalCampaign):GlobalCampaign{
  val remaining=c.truces.filter{it.untilYear>c.year}
  return if(remaining.size==c.truces.size)c else c.copy(truces=remaining,notes=(c.notes+"【外交】部分停战协议到期。").takeLast(32))
 }
 fun verify(c:GlobalCampaign){
  require(c.truces.size<=64&&c.truces.map{it.first to it.second}.distinct().size==c.truces.size)
  require(c.truces.all{it.first<it.second&&it.first in c.countries&&it.second in c.countries&&it.untilYear>c.year&&it.untilYear<=9999&&c.wars.none{w->between(it.first,it.second,w.attacker,w.defender)}&&c.seaConflict?.let{w->between(it.first,it.second,w.attacker,w.defender)}!=true})
 }
}
