package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalMinister(val office:String,val name:String,val ability:Int,val loyalty:Int=60,val appointedYear:Int,val faction:String="务实")
@Serializable data class GlobalCivicEvent(val city:String,val kind:String,val year:Int)
@Serializable data class GlobalCivicState(val ministers:Map<String,GlobalMinister> = emptyMap(),val changed:Map<String,Int> = emptyMap(),val pending:GlobalCivicEvent?=null,val lastVisitYear:Int?=null,val policy:String="均衡",val lastPolicyYear:Int?=null)
object GlobalCivicEngine {
 val offices=listOf("财政","民政","文教")
 val factions=listOf("务实","财赋","民生","文教")
 val policies=listOf("均衡","财赋","民生","文教")
 val kinds=listOf("歉收","商贸集会","书院筹建")
 fun officeName(era:String,office:String)=when(era){
  "古代","中世纪"->when(office){"财政"->"户部";"民政"->"内政";else->"礼学"}
  else->office
 }
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 fun enable(c:GlobalCampaign):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c);require(c.civic==null){"朝堂已经启用"}
  return note(c.copy(civic=GlobalCivicState()),"【政务】启用独立朝堂与年度民生事件。")
 }
 fun appoint(c:GlobalCampaign,office:String,name:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val civic=c.civic?:error("须先启用朝堂")
  val n=c.countries.getValue(c.home)
  require(office in offices&&GlobalLifeEngine.nameValid(name)&&civic.changed[office]!=c.year&&n.treasury>=10){"无效官职、姓名、资金或年度任免限制"}
  require(civic.ministers.values.none{it.name==name&&it.office!=office}){"同一名称不能兼任其他职位"}
  val ability=Random(c.seed xor c.year.toLong()*1009L xor office.hashCode().toLong()).nextInt(40,81)
  val faction=factions[Random(c.seed xor c.year.toLong()*7919L xor office.hashCode().toLong()).nextInt(factions.size)]
  val minister=GlobalMinister(office,name,ability,appointedYear=c.year,faction=faction)
  return note(c.copy(civic=civic.copy(ministers=civic.ministers+(office to minister),changed=civic.changed+(office to c.year)),countries=c.countries+(c.home to n.copy(treasury=n.treasury-10))),"【朝堂】任命$name 担任${officeName(c.era,office)}职务。")
 }
 fun setPolicy(c:GlobalCampaign,policy:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val s=c.civic?:error("朝堂未启用")
  require(policy in policies&&policy!=s.policy&&s.lastPolicyYear!=c.year){"每年最多调整一次政策"}
  return note(c.copy(civic=s.copy(policy=policy,lastPolicyYear=c.year)),"【朝议】年度政策调整为$policy。")
 }
 fun remove(c:GlobalCampaign,office:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val civic=c.civic?:error("朝堂未启用")
  require(office in civic.ministers&&civic.changed[office]!=c.year){"官职不存在或本年度已任免"}
  return note(c.copy(civic=civic.copy(ministers=civic.ministers-office,changed=civic.changed+(office to c.year))),"【朝堂】${officeName(c.era,office)}职位空缺。")
 }
 private fun owner(atlas:GlobalAtlas,c:GlobalCampaign,city:String)=atlas.cities.firstOrNull{it.id==city}?.regionId?.let{GlobalCampaignEngine.owners(atlas,c)[it]}
 fun visit(atlas:GlobalAtlas,c:GlobalCampaign,city:String):GlobalCampaign{
  val p=c.actor?:error("尚未建立人物")
  val civic=c.civic?:error("须先启用朝堂")
  require(p.alive&&!p.retired&&p.yearlyActions<3&&p.wealth>=3&&civic.lastVisitYear!=c.year&&owner(atlas,c,city)==c.home){"需要本国有效城市、个人资金及年度巡游额度"}
  val name=atlas.cities.first{it.id==city}.name
  return note(c.copy(actor=p.copy(wealth=p.wealth-3,yearlyActions=p.yearlyActions+1,reputation=(p.reputation+2).coerceAtMost(100)),civic=civic.copy(lastVisitYear=c.year)),"【巡游】${p.name}访问$name，了解当地民情；未自动获得腐败证据。")
 }
 fun eventCost(kind:String)=when(kind){"歉收"->20L;"商贸集会"->15L;"书院筹建"->25L;else->error("未知事件")}
 private fun resolve(atlas:GlobalAtlas,c:GlobalCampaign,support:Boolean):GlobalCampaign{
  val civic=c.civic?:error("朝堂未启用");val e=civic.pending?:error("没有待处理事件")
  val n=c.countries.getValue(c.home)
  val base=c.copy(civic=civic.copy(pending=null))
  if(owner(atlas,c,e.city)!=c.home)return note(base,"【民生】原事件城市归属变化，事件结束。")
  val cost=if(support)eventCost(e.kind)else 0L
  require(n.treasury>=cost){"国库不足"}
  val updated=when(e.kind){
   "歉收"->n.copy(treasury=n.treasury-cost,stability=(n.stability+if(support)2 else -3).coerceIn(0,100))
   "商贸集会"->n.copy(treasury=n.treasury-cost,prosperity=(n.prosperity+if(support)3 else 0).coerceAtMost(100))
   else->n.copy(treasury=n.treasury-cost,prosperity=(n.prosperity+if(support)1 else 0).coerceAtMost(100))
  }
  return note(base.copy(countries=c.countries+(c.home to updated)),"【民生】${e.kind}：${if(support)"拨款处理"else"未拨款"}；支出$cost。")
 }
 fun respond(atlas:GlobalAtlas,c:GlobalCampaign,support:Boolean):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  require(c.civic?.pending?.year==c.year){"事件已失效"}
  return resolve(atlas,c,support)
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  val civic=c.civic?:return c
  var next=if(civic.pending!=null)resolve(atlas,c,false)else c
  val now=next.civic!!
  var n=next.countries.getValue(c.home)
  val ministers=now.ministers.toSortedMap().mapValues{(_,m)->
   val paid=n.treasury>=4
   if(paid)n=n.copy(treasury=n.treasury-4)
   val alignment=if(now.policy=="均衡"||m.faction=="务实")0 else if(m.faction==now.policy)3 else -2
   val loyalty=(m.loyalty+(if(paid)2 else -8)+alignment).coerceIn(0,100)
   if(paid&&loyalty>=50&&m.ability>=60){
    n=when(m.office){
     "财政"->n.copy(treasury=(n.treasury+2).coerceAtMost(100000000000L))
     "民政"->n.copy(stability=(n.stability+1).coerceAtMost(100))
     else->n.copy(prosperity=(n.prosperity+1).coerceAtMost(100))
    }
   }
   m.copy(loyalty=loyalty)
  }
  if(ministers.values.count{it.loyalty<25}>=2)n=n.copy(stability=(n.stability-2).coerceAtLeast(0))
  val owners=GlobalCampaignEngine.owners(atlas,next)
  val cities=atlas.cities.filter{owners[it.regionId]==c.home}.sortedBy{it.id}
  val rng=Random(c.seed xor c.year.toLong()*1223L)
  val event=if(GlobalLifeEngine.canGovern(c)&&cities.isNotEmpty()&&rng.nextInt(100)<35)GlobalCivicEvent(cities[rng.nextInt(cities.size)].id,kinds[rng.nextInt(kinds.size)],c.year)else null
  next=next.copy(civic=now.copy(ministers=ministers,pending=event),countries=next.countries+(c.home to n))
  return if(event==null)next else note(next,"【民生】本年度出现${event.kind}事件，等待决定。")
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val s=c.civic?:return
  require(s.ministers.keys.all{it in offices}&&s.changed.keys.all{it in offices}&&s.changed.values.all{it<=c.year})
  require(s.ministers.all{(k,m)->k==m.office&&GlobalLifeEngine.nameValid(m.name)&&m.ability in 40..80&&m.faction in factions&&m.loyalty in 0..100&&m.appointedYear<=c.year&&s.changed[k]==m.appointedYear})
  require(s.ministers.values.map{it.name}.distinct().size==s.ministers.size)
  require(s.lastVisitYear==null||s.lastVisitYear<=c.year)
  require(s.policy in policies&&(s.lastPolicyYear==null||s.lastPolicyYear<=c.year))
  s.pending?.let{require(it.year==c.year&&it.kind in kinds&&atlas.cities.any{city->city.id==it.city})}
 }
}
