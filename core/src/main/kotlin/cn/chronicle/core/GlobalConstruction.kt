package cn.chronicle.core
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Shared persistent rules for map and central construction. */
object GlobalConstruction {
 data class Target(val key:String,val name:String,val region:String)
 data class Building(val id:String,val ancient:String,val modern:String,val price:Long,val annualIncome:Long)
 val buildings=listOf(Building("FARM","农田","农业设施",12,2),Building("WORKSHOP","工坊","工业设施",20,4),Building("MARKET","商市","商业设施",18,3),Building("ROAD","驿道","道路网络",15,2),Building("GRANARY","常平仓","仓储设施",14,1))
 fun label(c:GlobalCampaign,b:Building)=if(c.era in listOf("近代","现代"))b.modern else b.ancient
 fun targets(atlas:GlobalAtlas)=atlas.regions.map{Target("region:"+it.id,it.sourceName.ifBlank{it.id},it.id)}+atlas.cities.mapNotNull{city->city.regionId?.let{Target("city:"+city.id,city.name,it)}}
 fun level(c:GlobalCampaign,key:String,building:String)=c.construction[key]?.get(building)?:0
 fun cost(c:GlobalCampaign,key:String,b:Building)=if(GlobalCampaignEngine.perk(c,"FREE_BUILD"))0L else b.price*(1+level(c,key,b.id))
 fun blocked(c:GlobalCampaign,region:String)=c.wars.any{it.target==region}
 data class Plan(val targets:List<Target>,val cost:Long,val problem:String?)
 fun plan(atlas:GlobalAtlas,c:GlobalCampaign,keys:Set<String>,building:String,local:Boolean=false):Plan{
  val b=buildings.firstOrNull{it.id==building}?:return Plan(emptyList(),0,"建筑无效")
  if(keys.isEmpty()||keys.size>100)return Plan(emptyList(),0,"每次选择1至100处")
  val ts=targets(atlas).filter{it.key in keys}
  if(ts.size!=keys.size)return Plan(ts,0,"地点不存在或归属未确认")
  val owners=GlobalCampaignEngine.owners(atlas,c);val fee=ts.sumOf{cost(c,it.key,b)}
  val reason=when{
   !GlobalLifeEngine.canGovern(c)->"当前人物无权建设"
   ts.any{owners[it.region]!=c.home}->"只能建设本国地点"
   ts.any{blocked(c,it.region)}->"战区暂不可建设"
   ts.any{level(c,it.key,b.id)>=5}->"包含已满级地点"
   c.construction.keys.union(keys).size>4096->"建筑记录达到上限"
   local&&ts.groupBy{it.region}.any{(id,group)->GlobalRegionalFinance.balance(c,id)<group.sumOf{cost(c,it.key,b)}}->"部分地方金库不足"
   !local&&c.countries.getValue(c.home).treasury<fee->"中央国库不足"
   else->null
  }
  return Plan(ts,fee,reason)
 }
 fun build(atlas:GlobalAtlas,c:GlobalCampaign,keys:Set<String>,building:String,local:Boolean=false):GlobalCampaign{
  val plan=plan(atlas,c,keys,building,local);require(plan.problem==null){plan.problem.orEmpty()}
  val b=buildings.first{it.id==building};val n=c.countries.getValue(c.home)
  var next=if(local)c else c.copy(countries=c.countries+(c.home to n.copy(treasury=n.treasury-plan.cost)))
  if(local)for((region,ts) in plan.targets.groupBy{it.region})next=GlobalRegionalFinance.spend(next,region,ts.sumOf{cost(c,it.key,b)})
  val levels=c.construction.toMutableMap()
  for(t in plan.targets)levels[t.key]=levels[t.key].orEmpty()+(building to (level(c,t.key,building)+1))
  return next.copy(construction=levels,notes=(c.notes+"【建设】${plan.targets.size}处${label(c,b)}升级，支出${plan.cost}。").takeLast(32))
 }
 fun baseIncome(c:GlobalCampaign,key:String)=buildings.sumOf{it.annualIncome*level(c,key,it.id)}
 fun income(atlas:GlobalAtlas,c:GlobalCampaign,owners:Map<String,String>):Map<String,Long>{
  if(c.construction.isEmpty())return emptyMap()
  val byKey=targets(atlas).associateBy{it.key};val totals=mutableMapOf<String,Long>()
  for((key,levels) in c.construction){val t=byKey[key]?:continue;val owner=owners[t.region]?:continue
   if(owner in c.fallenStates)continue
   val base=baseIncome(c,key);val full=base+GlobalAppointments.managementBonus(c,key,owner,base);val value=if(blocked(c,t.region)||t.region in c.annualContested)full/2 else full
   totals[owner]=(totals[owner]?:0L)+value
  }
  return totals
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  if(c.construction.isEmpty())return
  val ids=targets(atlas).map{it.key}.toSet();val kinds=buildings.map{it.id}.toSet()
  require(c.construction.size<=4096&&c.construction.keys.all{it in ids}&&c.construction.values.all{it.isNotEmpty()&&it.keys.all{key->key in kinds}&&it.values.all{level->level in 1..5}})
 }
}
@Serializable data class GlobalAppointee(val owner:String,val generation:Int,val name:String,val age:Int,val ability:Int,val loyalty:Int,val appointedYear:Int)
object GlobalAppointments {
 private val surnames=listOf("李","王","张","陈","刘","赵","周","沈","陆","顾","林","许")
 private val given=listOf("明远","文博","景行","承安","修齐","彦清","怀瑾","致远","子衡","景川","知行","思源")
 fun name(seed:Long):String{val r=Random(seed);return surnames[r.nextInt(surnames.size)]+given[r.nextInt(given.size)]}
 fun candidates(c:GlobalCampaign,t:GlobalConstruction.Target):List<GlobalAppointee>{
  val generation=(c.appointees[t.key]?.generation?:0)+1
  return (0..11).map{i->val seed=c.seed xor t.key.hashCode().toLong()*1000003L xor generation.toLong()*7919L xor i.toLong()*15485863L;val r=Random(seed)
   GlobalAppointee(c.home,generation,name(seed),r.nextInt(22,61),r.nextInt(35,96),r.nextInt(30,96),c.year)
  }.distinct()
 }
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,t:GlobalConstruction.Target):String?=when{
  !GlobalLifeEngine.canGovern(c)->"当前人物无权任命"
  GlobalCampaignEngine.owners(atlas,c)[t.region]!=c.home->"仅可任命本国地方官"
  GlobalConstruction.blocked(c,t.region)->"战区暂不可任命"
  c.appointees[t.key]?.let{it.owner==c.home&&it.appointedYear==c.year}==true->"每处每年限任命一次"
  (c.appointees[t.key]?.generation?:0)>=10000->"任次达到上限"
  t.key.startsWith("city:")&&GlobalCourtEngine.office(atlas,c,t.key.removePrefix("city:"))?.let{it.inspectedYear==c.year&&it.evidence>0}==true->"请先处理本年已核验账目"
  t.key !in c.appointees&&c.appointees.size>=4096->"任命记录达到上限"
  c.countries.getValue(c.home).treasury<10->"任命需10资金"
  else->null
 }
 fun appoint(atlas:GlobalAtlas,c:GlobalCampaign,key:String,candidate:GlobalAppointee):GlobalCampaign{
  val t=GlobalConstruction.targets(atlas).firstOrNull{it.key==key}?:error("地点不存在")
  val reason=problem(atlas,c,t);require(reason==null){reason.orEmpty()}
  require(candidate in candidates(c,t)&&candidate.ability>=50){"候选人不符合任职要求"}
  val n=c.countries.getValue(c.home)
  val office=if(key.startsWith("city:"))GlobalCourtEngine.office(atlas,c,key.removePrefix("city:"))else null
  require(office==null||office.generation<10000){"地方官任次达到上限"}
  val offices=if(office==null)c.localOffices else c.localOffices+(key.removePrefix("city:") to office.copy(generation=office.generation+1))
  return c.copy(localOffices=offices,appointees=c.appointees+(key to candidate),countries=c.countries+(c.home to n.copy(treasury=n.treasury-10)),notes=(c.notes+"【任官】${t.name}：任命${candidate.name}，支出10。").takeLast(32))
 }
 /** Higher ability and loyalty increase revenue at this location only. */
 fun managementPercent(p:GlobalAppointee)=((p.ability+p.loyalty-100).coerceIn(0,100))/4
 fun managementBonus(c:GlobalCampaign,key:String,owner:String,base:Long):Long{
  val p=c.appointees[key]?.takeIf{it.owner==owner}?:return 0
  return base*managementPercent(p)/100
 }
 fun prune(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(c.appointees.isEmpty())return c
  val owners=GlobalCampaignEngine.owners(atlas,c);val ts=GlobalConstruction.targets(atlas).associateBy{it.key}
  return c.copy(appointees=c.appointees.filter{(key,p)->ts[key]?.region?.let{owners[it]}==p.owner})
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  if(c.appointees.isEmpty())return
  val ids=GlobalConstruction.targets(atlas).map{it.key}.toSet()
  require(c.appointees.size<=4096&&c.appointees.keys.all{it in ids}&&c.appointees.values.all{it.owner in c.countries&&it.generation in 1..10000&&GlobalLifeEngine.nameValid(it.name)&&it.age in 22..60&&it.ability in 50..95&&it.loyalty in 30..95&&it.appointedYear in -5000..c.year})
 }
}
