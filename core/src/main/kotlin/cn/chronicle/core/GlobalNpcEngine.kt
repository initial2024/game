package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalForeignRelation(val first:String,val second:String,val affinity:Int=50)
object GlobalNpcEngine {
 private const val limit=256
 fun pair(a:String,b:String)=minOf(a,b) to maxOf(a,b)
 fun relation(c:GlobalCampaign,a:String,b:String):Int{
  if(a==b)return 100
  if(a==c.home)return c.diplomacy[b]?:50
  if(b==c.home)return c.diplomacy[a]?:50
  val key=pair(a,b)
  return c.foreignRelations.firstOrNull{it.first==key.first&&it.second==key.second}?.affinity?:50
 }
 fun setAutonomy(c:GlobalCampaign,enabled:Boolean)=c.copy(autonomousWorld=enabled,notes=(c.notes+if(enabled)"【世界】已启用扩展NPC自主发展。" else "【世界】已暂停扩展NPC自主发展。").takeLast(32))
 private fun write(c:GlobalCampaign,a:String,b:String,affinity:Int):GlobalCampaign{
  if(a==b||a==c.home||b==c.home)return c
  val key=pair(a,b)
  val kept=c.foreignRelations.filterNot{it.first==key.first&&it.second==key.second}
  if(kept.size==limit)return c
  return c.copy(foreignRelations=(kept+GlobalForeignRelation(key.first,key.second,affinity.coerceIn(0,100))).sortedWith(compareBy<GlobalForeignRelation>{it.first}.thenBy{it.second}))
 }
 internal fun recordPeace(c:GlobalCampaign,a:String,b:String)=write(c,a,b,maxOf(30,relation(c,a,b)))
 internal fun recordRestoration(c:GlobalCampaign,sponsor:String,original:String)=write(c,sponsor,original,60)
 fun recordConflict(c:GlobalCampaign,a:String,b:String)=if(c.autonomousWorld)write(c,a,b,0)else c
 private fun busy(c:GlobalCampaign,a:String,b:String)=c.wars.any{pair(it.attacker,it.defender)==pair(a,b)}||c.seaConflict?.let{pair(it.attacker,it.defender)==pair(a,b)}==true
 private fun recruit(c:GlobalCampaign,frontier:Map<String,Set<String>>,owned:Map<String,List<String>>):GlobalCampaign{
  val states=c.countries.toMutableMap();val units=c.units.toMutableList();var nextId=c.nextUnitId
  var recruited=0
  val ids=states.keys.sorted()
  val offset=if(ids.isEmpty())0 else Math.floorMod(c.year.toLong()*12+c.month,ids.size.toLong()).toInt()
  for(id in ids.drop(offset)+ids.take(offset)){
   if(id==c.home||id in c.fallenStates||recruited>=4||units.size>=256||units.count{it.owner!=c.home}>=236||nextId==Int.MAX_VALUE)continue
   val state=states.getValue(id);val regions=owned[id].orEmpty();val count=units.count{it.owner==id}
   if(state.stability<55||state.treasury<GlobalUnitEngine.cost+60||count>=minOf(4,regions.size))continue
   val safe=regions.filterNot{GlobalConstruction.blocked(c,it)}
   val preferred=safe.filter{it in frontier[id].orEmpty()}.ifEmpty{safe}
   val station=preferred.sorted().minByOrNull{region->units.count{it.owner==id&&it.region==region}}?:continue
   val suffix=if(c.era in listOf("现代","近代"))"旅"else"营"
   units.add(GlobalUnit(nextId,id,GlobalAppointments.name(c.seed xor nextId.toLong())+suffix,station,50))
   nextId++;states[id]=state.copy(treasury=state.treasury-GlobalUnitEngine.cost);recruited++
  }
  return c.copy(countries=states,units=units,nextUnitId=nextId)
 }
 fun advanceMilitary(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.autonomousWorld)return c
  val owners=GlobalCampaignEngine.owners(atlas,c);val owned=owners.entries.groupBy({it.value},{it.key})
  var x=recruit(c,emptyMap(),owned)
  var supplied=0
  for(unit in c.units.sortedWith(compareBy<GlobalUnit>{it.readiness}.thenBy{it.id})){
   if(supplied>=4)break
   if(unit.owner==c.home||unit.owner in c.fallenStates||unit.readiness>=70)continue
   val plan=GlobalUnitEngine.supplyPlan(atlas,x,unit.id,20,unit.owner)
   if(plan.problem==null&&x.countries.getValue(unit.owner).treasury>=plan.cost+60){
    x=GlobalUnitEngine.supplyFor(atlas,x,unit.id,20,unit.owner);supplied++
   }
  }
  val newCount=x.units.size-c.units.size
  return if(newCount>0)x.copy(notes=(x.notes+"【世界】外国新建编制${newCount}支。").takeLast(32))else x
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign,blockedTradePairs:Set<Pair<String,String>> = emptySet()):GlobalCampaign{
  if(!c.autonomousWorld)return c
  val owners=GlobalCampaignEngine.owners(atlas,c);val index=GlobalBorderIndex(atlas)
  val owned=owners.entries.groupBy({it.value},{it.key})
  val pairs=linkedSetOf<Pair<String,String>>()
  val frontier=mutableMapOf<String,MutableSet<String>>()
  for((region,owner) in owners.toSortedMap())for(neighbor in index.neighbors(region)){
   val other=owners[neighbor]?:continue
   if(other==owner)continue
   frontier.getOrPut(owner){linkedSetOf()}.add(region)
   if(owner!=c.home&&other!=c.home)pairs.add(pair(owner,other))
  }
  var x=recruit(c,frontier,owned)
  val states=x.countries.toMutableMap()
  val units=x.units.toMutableList();val nextId=x.nextUnitId
  val recruitment=units.size-c.units.size
  var trades=0;var diplomacy=0;var total=0L
  val sortedPairs=pairs.sortedWith(compareBy<Pair<String,String>>{it.first}.thenBy{it.second})
  val start=if(sortedPairs.isEmpty())0 else Math.floorMod(c.year,sortedPairs.size)
  for(key in (sortedPairs.drop(start)+sortedPairs.take(start)).take(24)){
   val (a,b)=key
   if(key in blockedTradePairs||busy(c,a,b))continue
   val an=states.getValue(a);val bn=states.getValue(b)
   if(an.stability<45||bn.stability<45)continue
   val old=relation(x,a,b)
   val new=(old+2).coerceAtMost(100)
   val before=x.foreignRelations
   x=write(x,a,b,new);if(x.foreignRelations!=before)diplomacy++
   if(relation(x,a,b)<60||trades>=12)continue
   val gain=2L+minOf(an.prosperity,bn.prosperity)/20
   states[a]=an.copy(treasury=(an.treasury+gain).coerceAtMost(100000000000L))
   states[b]=bn.copy(treasury=(bn.treasury+gain).coerceAtMost(100000000000L))
   trades++;total+=gain*2
  }
  x=x.copy(countries=states,units=units,nextUnitId=nextId)
  var redeployed=0
  if(c.year<9999)for(unit in units.sortedBy{it.id}){
   if(redeployed>=4||x.marches.size>=128)break
   if(unit.owner==c.home||unit.readiness<30||GlobalMarchEngine.locked(x,unit.id)||owners[unit.region]!=unit.owner)continue
   val edges=frontier[unit.owner].orEmpty()
   if(unit.region in edges||edges.isEmpty())continue
   val target=edges.sorted().take(8).mapNotNull{dest->GlobalMarchEngine.route(atlas,x,unit.id,dest,index,unit.owner).takeIf{it.isNotEmpty()}?.let{dest to it}}.minByOrNull{it.second.size}?:continue
   x=x.copy(marches=x.marches+GlobalMarch(unit.id,target.second));redeployed++
  }
  if(recruitment==0&&diplomacy==0&&trades==0&&redeployed==0)return x
  return x.copy(notes=(x.notes+"【世界】NPC新建编制$recruitment，调防$redeployed，外交变化$diplomacy，跨境贸易${trades}项，合计收益$total。").takeLast(32))
 }
 fun verify(c:GlobalCampaign){
  require(c.foreignRelations.size<=limit&&c.foreignRelations.map{it.first to it.second}.distinct().size==c.foreignRelations.size)
  require(c.foreignRelations.all{it.first<it.second&&it.first!=c.home&&it.second!=c.home&&it.first in c.countries&&it.second in c.countries&&it.affinity in 0..100})
 }
}
