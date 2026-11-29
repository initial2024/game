package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalSeaRoute(val homeCity:String,val foreignCity:String,val water:String)
@Serializable data class GlobalSeaConflict(val route:GlobalSeaRoute,val attacker:String,val defender:String,val year:Int)
@Serializable data class GlobalSeaAccess(val route:GlobalSeaRoute,val defender:String,val grantedYear:Int)
object GlobalSeaEngine {
 const val maxRoutes=32
 fun owners(atlas:GlobalAtlas,c:GlobalCampaign,route:GlobalSeaRoute):Pair<String,String>?{
  val ownership=GlobalCampaignEngine.owners(atlas,c)
  val a=atlas.cities.firstOrNull{it.id==route.homeCity}?.regionId?.let{ownership[it]}?:return null
  val b=atlas.cities.firstOrNull{it.id==route.foreignCity}?.regionId?.let{ownership[it]}?:return null
  return a to b
 }
 private fun note(c:GlobalCampaign,text:String)=c.copy(notes=(c.notes+text).takeLast(32))
 fun register(atlas:GlobalAtlas,c:GlobalCampaign,route:GlobalSeaRoute):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  val pair=owners(atlas,c,route)
  require(pair!=null&&pair.first==c.home&&pair.second!=c.home){"须指定本国与外国各一座归属明确的城市"}
  require(atlas.waters.any{it.id==route.water}){"水域标记不存在"}
  require(c.seaRoutes.size<maxRoutes&&c.seaRoutes.none{it.homeCity==route.homeCity&&it.foreignCity==route.foreignCity&&it.water==route.water}){"航线重复或超过上限"}
  return note(c.copy(seaRoutes=c.seaRoutes+route),"【架空海图】已登记模拟航线；不代表真实海上通航条件。")
 }
 fun build(c:GlobalCampaign):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val n=c.countries.getValue(c.home);require(n.fleet<20){"舰队达到上限"}
  val cost=if(GlobalCampaignEngine.perk(c,"FREE_BUILD"))0L else 40L
  require(n.treasury>=cost){"国库不足"}
  return note(c.copy(countries=c.countries+(c.home to n.copy(fleet=n.fleet+1,treasury=n.treasury-cost))),"【海军】舰队规模+1，支出$cost。")
 }
 fun challenge(atlas:GlobalAtlas,c:GlobalCampaign,route:GlobalSeaRoute):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  require(route in c.seaRoutes)
  val pair=owners(atlas,c,route)?:error("航线归属不明")
  require(pair.first==c.home&&pair.second!=c.home){"航线归属已变更"}
  val n=c.countries.getValue(c.home)
  require(c.seaConflict==null&&c.year<9999&&n.fleet>0&&n.treasury>=30){"需要可用舰队、30资金及空闲战事"}
  require(!GlobalPeaceEngine.active(c,pair.first,pair.second)){"停战协议尚未到期"}
  require(!GlobalAllianceEngine.active(c,pair.first,pair.second)){"双方存在盟约"}
  val protection=GlobalProtectionEngine.attackProblem(c,pair.first,pair.second);require(protection==null){protection.orEmpty()}
  require((c.diplomacy[pair.second]?:50)<80){"友好关系不允许海上争端"}
  require(c.wars.none{it.attacker in listOf(pair.first,pair.second)||it.defender in listOf(pair.first,pair.second)}){"相关国家已有陆地战事"}
  return note(GlobalConflictYear.remember(c.copy(seaConflict=GlobalSeaConflict(route,pair.first,pair.second,c.year),countries=c.countries+(c.home to n.copy(treasury=n.treasury-30)),diplomacy=c.diplomacy+(pair.second to 0))),"【海战】模拟舰队争端已动员，下一年结算。")
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign,blockedTradePairs:Set<Pair<String,String>> = emptySet()):GlobalCampaign{
  var x=c;val conflict=c.seaConflict
  val states=c.countries.toMutableMap()
  // Autonomous fleet investment is limited to registered fictional maritime participants.
  val participants=c.seaRoutes.mapNotNull{owners(atlas,c,it)?.second}.distinct().sorted()
  for(id in participants){if(id==c.home)continue;val n=states.getValue(id);if(n.fleet<5&&n.treasury>=100&&n.stability>=50)states[id]=n.copy(fleet=n.fleet+1,treasury=n.treasury-40)}
  var income=0L
  for(route in c.seaRoutes){
   val pair=owners(atlas,c,route)?:continue
   if(pair.first!=c.home||pair.second==c.home||(c.diplomacy[pair.second]?:50)<50||GlobalNpcEngine.pair(pair.first,pair.second) in blockedTradePairs||conflict?.let{it.attacker==pair.first&&it.defender==pair.second||it.attacker==pair.second&&it.defender==pair.first}==true||c.wars.any{it.attacker==pair.first&&it.defender==pair.second||it.attacker==pair.second&&it.defender==pair.first})continue
   val a=states.getValue(pair.first);val b=states.getValue(pair.second)
   val gain=5L+minOf(a.fleet,b.fleet).toLong()+minOf(a.technology["航运"]?:0,b.technology["航运"]?:0)
   states[pair.first]=a.copy(treasury=(a.treasury+gain).coerceAtMost(100000000000L))
   states[pair.second]=b.copy(treasury=(b.treasury+gain).coerceAtMost(100000000000L))
   income+=gain
  }
  x=x.copy(countries=states.toMap(),seaConflict=null,seaAccess=c.seaAccess?.takeIf{it.grantedYear==c.year})
  if(income>0)x=note(x,"【海贸】本年架空航线收益 $income。")
  if(conflict!=null){
   val pair=owners(atlas,c,conflict.route)
   if(pair==null||pair.first!=conflict.attacker||pair.second!=conflict.defender)return note(x,"【海战】航线归属变化，争端终止。")
   val a=x.countries.getValue(conflict.attacker);val b=x.countries.getValue(conflict.defender)
   val rng=Random(c.seed xor c.year.toLong()*65537L xor conflict.route.water.hashCode().toLong())
   val won=a.fleet*10+rng.nextInt(-5,6)>b.fleet*10
   val loser=if(won)conflict.defender else conflict.attacker
   val n=x.countries.getValue(loser)
   x=note(x.copy(countries=x.countries+(loser to n.copy(fleet=(n.fleet-1).coerceAtLeast(0),prosperity=(n.prosperity-2).coerceAtLeast(0)))),"【海战】${if(won)"本国获胜"else"对方获胜"}；败方舰队规模减1，不直接转移陆地。")
   if(won)x=note(x.copy(seaAccess=GlobalSeaAccess(conflict.route,conflict.defender,c.year)),"【海图】本年度获得架空航线登陆资格；须另行支付陆战费用并结算。")
  }
  return x
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val cityIds=atlas.cities.map{it.id}.toSet();val waters=atlas.waters.map{it.id}.toSet()
  require(c.seaRoutes.size<=maxRoutes&&c.seaRoutes.distinct().size==c.seaRoutes.size)
  require(c.seaRoutes.all{it.homeCity!=it.foreignCity&&it.homeCity in cityIds&&it.foreignCity in cityIds&&it.water in waters})
  c.seaAccess?.let{require(it.route in c.seaRoutes&&it.defender!=c.home&&it.defender in c.countries&&it.grantedYear==c.year)}
  c.seaConflict?.let{require(it.route in c.seaRoutes&&it.attacker==c.home&&it.defender!=c.home&&it.defender in c.countries&&it.year==c.year)}
 }
}
