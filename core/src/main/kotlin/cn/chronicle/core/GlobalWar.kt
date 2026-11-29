package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalWar(val attacker:String,val defender:String,val target:String,val startedYear:Int,val seaRoute:GlobalSeaRoute?=null,val unitId:Int?=null,val additionalUnitIds:List<Int> = emptyList(),val monthsRemaining:Int?=null) {
 val participantIds:List<Int> get()=listOfNotNull(unitId)+additionalUnitIds
}
@Serializable data class GlobalWarRecord(val attacker:String,val defender:String,val target:String,val year:Int,val result:String)

// Conservative topology: only exact nonzero shared boundary segments. No invented sea routes.
class GlobalBorderIndex(atlas:GlobalAtlas){
 private data class Edge(val a:AtlasPoint,val b:AtlasPoint)
 private val adjacent:Map<String,Set<String>>
 init{
  val edges=HashMap<Edge,MutableSet<String>>()
  fun canonical(p:AtlasPoint)=AtlasPoint(if(p.lon==0.0)0.0 else p.lon,if(p.lat==0.0)0.0 else p.lat)
  for(r in atlas.regions)for(poly in r.polygons)for(ring in poly.rings)for(i in 0 until ring.lastIndex){
   val x=canonical(ring[i]);val y=canonical(ring[i+1]);if(x==y)continue
   val edge=if(x.lon<y.lon||x.lon==y.lon&&x.lat<y.lat)Edge(x,y)else Edge(y,x)
   edges.getOrPut(edge){linkedSetOf()}.add(r.id)
  }
  val result=HashMap<String,MutableSet<String>>()
  for(ids in edges.values)if(ids.size==2){
   val (x,y)=ids.toList();result.getOrPut(x){linkedSetOf()}.add(y);result.getOrPut(y){linkedSetOf()}.add(x)
  }
  adjacent=result.mapValues{it.value.toSet()}
 }
 fun neighbors(region:String):Set<String> = adjacent[region].orEmpty()
 fun reaches(owners:Map<String,String>,attacker:String,target:String)=neighbors(target).any{owners[it]==attacker}
}

object GlobalWarEngine{
 const val cost=60L
 private const val maxWars=16
 private const val historyLimit=128
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 private fun busy(c:GlobalCampaign,id:String)=c.wars.any{it.attacker==id||it.defender==id}||c.seaConflict?.let{it.attacker==id||it.defender==id}==true
 private fun relation(c:GlobalCampaign,a:String,b:String)=when{a==c.home->c.diplomacy[b]?:50;b==c.home->c.diplomacy[a]?:50;else->GlobalNpcEngine.relation(c,a,b)}
 private fun strength(n:GlobalCountryState)=n.stability+n.prosperity+(n.population/20000).coerceAtMost(100).toInt()+(n.treasury/20).coerceAtMost(100).toInt()
 fun unitProblem(atlas:GlobalAtlas,c:GlobalCampaign,target:String,unitId:Int,borders:GlobalBorderIndex=GlobalBorderIndex(atlas),attacker:String=c.home):String?{
  val u=c.units.firstOrNull{it.id==unitId}?:return "编制不存在"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  if(u.owner!=attacker||owners[u.region]!=attacker)return "无权调动或驻地已易主"
  if(c.wars.any{unitId in it.participantIds})return "该编制已动员"
  if(c.marches.any{it.unitId==unitId})return "该编制正在行军"
  if(u.readiness<30)return "战备不足30"
  if(u.region !in borders.neighbors(target))return "所选编制须驻扎在目标相邻的本国区域"
  return null
 }
 fun eligibleUnits(atlas:GlobalAtlas,c:GlobalCampaign,target:String,borders:GlobalBorderIndex=GlobalBorderIndex(atlas))=
  c.units.filter{unitProblem(atlas,c,target,it.id,borders)==null}
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,target:String,borders:GlobalBorderIndex=GlobalBorderIndex(atlas),attacker:String=c.home):String?{
  val owners=GlobalCampaignEngine.owners(atlas,c);val defender=owners[target]?:return "目标不存在"
  if(attacker !in c.countries||attacker==defender||attacker in c.fallenStates)return "须由存续国家选择外国领地"
  if(c.year>=9999||c.wars.size>=maxWars)return "达到战争或年份上限"
  if(GlobalPeaceEngine.active(c,attacker,defender))return "停战协议尚未到期"
  if(GlobalAllianceEngine.active(c,attacker,defender))return "双方存在盟约"
  GlobalProtectionEngine.attackProblem(c,attacker,defender)?.let{return it}
  if(c.wars.any{it.target==target})return "目标已有战事"
  if(c.seaConflict?.let{it.attacker in listOf(attacker,defender)||it.defender in listOf(attacker,defender)}==true)return "相关国家已有海上争端"
  val related=c.wars.filter{it.attacker in listOf(attacker,defender)||it.defender in listOf(attacker,defender)}
  if(related.any{it.attacker!=attacker||it.defender!=defender})return "相关国家已有其他战事"
  if(related.size>=3)return "同一交战双方最多3条战线"
  if(related.any{it.participantIds.isEmpty()||it.seaRoute!=null})return "国家动员或登陆战不能同时增设战线"
  val reserve=if(GlobalStateSuccession.canEliminate(c,defender))0 else 1
  if(related.size>=owners.values.count{it==defender}-reserve)return "没有可争夺的剩余领地（保护玩家或未开启灭国）"
  if(!borders.reaches(owners,attacker,target)&&landingRoute(atlas,c,attacker,target)==null)return "无陆地接壤或本年架空登陆资格"
  if(c.countries.getValue(attacker).treasury<cost)return "动员资金不足"
  if(relation(c,attacker,defender)>=80)return "当前友好关系不允许发动战争"
  return null
 }
 private fun landingRoute(atlas:GlobalAtlas,c:GlobalCampaign,attacker:String,target:String):GlobalSeaRoute?{
  val access=c.seaAccess?:return null
  if(attacker!=c.home||access.grantedYear!=c.year||c.countries.getValue(attacker).fleet<=0)return null
  val pair=GlobalSeaEngine.owners(atlas,c,access.route)?:return null
  if(pair.first!=attacker||pair.second!=access.defender)return null
  return access.route.takeIf{route->atlas.cities.any{it.id==route.foreignCity&&it.regionId==target}}
 }
 private fun validLanding(atlas:GlobalAtlas,c:GlobalCampaign,w:GlobalWar):Boolean{
  val route=w.seaRoute?:return false
  val pair=GlobalSeaEngine.owners(atlas,c,route)?:return false
  return route in c.seaRoutes&&pair.first==w.attacker&&pair.second==w.defender&&c.countries.getValue(w.attacker).fleet>0&&atlas.cities.any{it.id==route.foreignCity&&it.regionId==w.target}
 }
 fun groupCost(ids:List<Int>)=cost+10L*(ids.size-1).coerceAtLeast(0)
 fun groupProblem(atlas:GlobalAtlas,c:GlobalCampaign,target:String,ids:List<Int>,borders:GlobalBorderIndex=GlobalBorderIndex(atlas),attacker:String=c.home):String?{
  problem(atlas,c,target,borders,attacker)?.let{return it}
  if(ids.size>5||ids.distinct().size!=ids.size)return "参战编制须不重复且最多5支"
  if(ids.isEmpty()&&c.wars.any{it.attacker==attacker})return "新增战线须指定独立参战编制"
  if(c.countries.getValue(attacker).treasury<groupCost(ids))return "联合动员资金不足"
  for(id in ids)unitProblem(atlas,c,target,id,borders,attacker)?.let{return it}
  return null
 }
 private fun start(atlas:GlobalAtlas,c:GlobalCampaign,target:String,borders:GlobalBorderIndex,attacker:String,ids:List<Int> = emptyList()):GlobalCampaign{
  val error=groupProblem(atlas,c,target,ids,borders,attacker);require(error==null){error.orEmpty()}
  val fee=groupCost(ids)
  val defender=GlobalCampaignEngine.owners(atlas,c).getValue(target);val n=c.countries.getValue(attacker)
  val diplomacy=when{attacker==c.home->c.diplomacy+(defender to 0);defender==c.home->c.diplomacy+(attacker to 0);else->c.diplomacy}
  val route=if(borders.reaches(GlobalCampaignEngine.owners(atlas,c),attacker,target))null else landingRoute(atlas,c,attacker,target)
  val remaining=if(c.continuousWars&&route==null)3 else null
  val mobilized=c.copy(seaAccess=if(route!=null)null else c.seaAccess,wars=c.wars+GlobalWar(attacker,defender,target,c.year,route,ids.firstOrNull(),ids.drop(1),remaining),countries=c.countries+(attacker to n.copy(treasury=n.treasury-fee)),diplomacy=diplomacy)
  return note(GlobalNpcEngine.recordConflict(GlobalConflictYear.remember(mobilized),attacker,defender),"【战事】${n.name}已支付动员费$fee，"+if(remaining!=null)"预计3个月结算领地争夺。"else"年末结算领地争夺。")
 }
 fun declare(atlas:GlobalAtlas,c:GlobalCampaign,target:String,unitId:Int?=null):GlobalCampaign{
  return declareGroup(atlas,c,target,listOfNotNull(unitId))
 }
 fun declareGroup(atlas:GlobalAtlas,c:GlobalCampaign,target:String,ids:List<Int>):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c);return start(atlas,c,target,GlobalBorderIndex(atlas),c.home,ids)
 }
 fun advanceMonthly(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(c.wars.none{it.monthsRemaining!=null})return c
  val recorded=GlobalConflictYear.remember(c)
  val due=recorded.wars.filter{it.monthsRemaining==1}
  val pending=recorded.wars.filter{it.monthsRemaining!=1}.map{w->w.monthsRemaining?.let{w.copy(monthsRemaining=it-1)}?:w}
  val next=recorded.copy(wars=pending)
  return if(due.isEmpty())next else GlobalUnitEngine.pruneDisplaced(atlas,resolve(atlas,next,due,GlobalBorderIndex(atlas)))
 }
 private fun resolve(atlas:GlobalAtlas,c:GlobalCampaign,due:List<GlobalWar>,borders:GlobalBorderIndex):GlobalCampaign{
  var x=c
  for(w in due.sortedWith(compareBy<GlobalWar>{it.attacker}.thenBy{it.defender}.thenBy{it.target})){
   val owners=GlobalCampaignEngine.owners(atlas,x)
   val a=x.countries.getValue(w.attacker);val d=x.countries.getValue(w.defender)
   val participants=w.participantIds
   val attacking=x.units.filter{it.id in participants}
   val unitValid=attacking.size==participants.size&&attacking.all{it.owner==w.attacker&&owners[it.region]==w.attacker&&it.region in borders.neighbors(w.target)&&it.readiness>=30}
   val valid=unitValid&&owners[w.target]==w.defender&&(owners.values.count{it==w.defender}>1||GlobalStateSuccession.canEliminate(x,w.defender))&&(borders.reaches(owners,w.attacker,w.target)||validLanding(atlas,x,w))
   var result="战事因归属或通路变化中止"
   if(valid){
    val rng=Random(c.seed xor c.year.toLong()*32452843L xor w.target.hashCode().toLong())
    val attackBonus=attacking.sumOf{it.readiness*30/100}.coerceAtMost(90)
    val defending=x.units.filter{it.owner==w.defender&&it.region==w.target&&it.readiness>=30}
    val defendBonus=defending.sumOf{it.readiness*15/100}.coerceAtMost(30)
    val won=strength(a)+attackBonus+rng.nextInt(-20,21)>strength(d)+defendBonus
    if(attacking.isNotEmpty())x=x.copy(units=x.units.map{if(it.id in participants)it.copy(region=if(won)w.target else it.region,readiness=(it.readiness-if(won)15 else 25).coerceAtLeast(0))else it})
    if(!won&&defending.isNotEmpty()){val ids=defending.map{it.id}.toSet();x=x.copy(units=x.units.map{if(it.id in ids)it.copy(readiness=(it.readiness-10).coerceAtLeast(0))else it})}
    val defendCost=minOf(30L,d.treasury)
    val losing=d.copy(treasury=d.treasury-defendCost,stability=(d.stability-3).coerceAtLeast(0),prosperity=(d.prosperity-2).coerceAtLeast(0))
    if(won){
     val count=owners.values.count{it==w.defender}
     val transfer=minOf(d.population/count,d.population-1,100000000000L-a.population)
     x=x.copy(warOwners=x.warOwners+(w.target to w.attacker),regionOwners=x.regionOwners-w.target,
      countries=x.countries+(w.attacker to a.copy(population=a.population+transfer,stability=(a.stability+1).coerceAtMost(100)))+(w.defender to losing.copy(population=d.population-transfer)))
     result="进攻成功 · 领地与所属城市易主；人口按地区均分近似转移"
    }else{
     x=x.copy(countries=x.countries+(w.attacker to a.copy(stability=(a.stability-3).coerceAtLeast(0),prosperity=(a.prosperity-2).coerceAtLeast(0)))+(w.defender to d.copy(treasury=d.treasury-defendCost)))
     result="防守成功 · 领地不变"
    }
   }
   if(attacking.isNotEmpty()&&valid)result+="；参战编制战备下降，胜利后进驻目标"
   x=note(x.copy(warHistory=(x.warHistory+GlobalWarRecord(w.attacker,w.defender,w.target,c.year,result)).takeLast(historyLimit)),"【战事】${a.name} / ${d.name}：$result。")
  }
  return GlobalTerritoryHistory.record(c,GlobalStateSuccession.reconcile(atlas,c,x))
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  val borders=GlobalBorderIndex(atlas)
  val due=c.wars.filter{it.monthsRemaining==null}
  var x=resolve(atlas,c.copy(wars=c.wars.filter{it.monthsRemaining!=null}),due,borders)
  // At most two new NPC wars per year. Recheck live ownership and funds before each.
  val owners=GlobalCampaignEngine.owners(atlas,x)
  var started=0
  for(attacker in x.countries.keys.sorted()){
   if(started>=2||x.wars.size>=maxWars)break
   if(attacker in x.fallenStates||attacker==x.home&&GlobalLifeEngine.canGovern(x)||busy(x,attacker))continue
   val n=x.countries.getValue(attacker)
   if(n.stability<65||n.treasury<cost+60)continue
   val rng=Random(c.seed xor c.year.toLong()*49979687L xor attacker.hashCode().toLong())
   if(rng.nextInt(100)>=3)continue
   val targets=owners.asSequence().filter{it.value==attacker}.flatMap{borders.neighbors(it.key).asSequence()}.distinct().filter{target->
    val defender=owners[target];defender!=null&&defender!=attacker&&strength(n)>strength(x.countries.getValue(defender))+15&&problem(atlas,x,target,borders,attacker)==null
   }.sorted().toList()
   if(targets.isNotEmpty()){val target=targets[rng.nextInt(targets.size)];val ids=if(x.autonomousWorld)x.units.filter{unitProblem(atlas,x,target,it.id,borders,attacker)==null}.sortedByDescending{it.readiness}.take(2).map{it.id}else emptyList();x=start(atlas,x,target,borders,attacker,if(groupProblem(atlas,x,target,ids,borders,attacker)==null)ids else emptyList());started++}
  }
  return x
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.regions.map{it.id}.toSet()
  require(c.warOwners.keys.all{it in ids}&&c.warOwners.values.all{it in c.countries})
  require(c.wars.size<=maxWars&&c.warHistory.size<=historyLimit)
  require(c.wars.map{it.target}.distinct().size==c.wars.size)
  require(c.wars.flatMap{it.participantIds}.let{it.size==it.distinct().size})
  require(c.wars.groupBy{it.attacker to it.defender}.values.all{group->group.size<=3&&(group.size==1||group.all{it.participantIds.isNotEmpty()&&it.seaRoute==null})})
  require(c.wars.flatMap{listOf(it.attacker,it.defender)}.distinct().all{id->c.wars.filter{it.attacker==id||it.defender==id}.map{it.attacker to it.defender}.distinct().size==1})
  require(c.wars.all{it.attacker!=it.defender&&it.attacker in c.countries&&it.defender in c.countries&&it.target in ids&&(if(it.monthsRemaining==null)it.startedYear==c.year else it.monthsRemaining in 1..3&&it.startedYear in c.year-1..c.year&&it.seaRoute==null)&&(it.seaRoute==null||it.attacker==c.home&&it.seaRoute in c.seaRoutes&&atlas.cities.any{city->city.id==it.seaRoute.foreignCity&&city.regionId==it.target})})
  require(c.wars.all{w->val ids=w.participantIds;ids.size<=5&&ids.distinct().size==ids.size&&(w.additionalUnitIds.isEmpty()||w.unitId!=null)&&(ids.isEmpty()||w.seaRoute==null)&&ids.all{id->c.units.any{it.id==id&&it.owner==w.attacker}}})
  require(c.warHistory.all{it.attacker!=it.defender&&it.attacker in c.countries&&it.defender in c.countries&&it.target in ids&&it.year<=c.year&&it.result.length<=200})
 }
}
