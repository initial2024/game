package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

// Separate global campaign; no changes to the original four-region World.
@Serializable data class GlobalCountryState(val name:String,val population:Long,val treasury:Long,val tax:Int=15,val stability:Int=60,val prosperity:Int=40,val fleet:Int=0,val technology:Map<String,Int> = emptyMap(),val research:GlobalResearch?=null,val identity:GlobalEraIdentity?=null)
@Serializable data class GlobalCityState(val development:Int=1)
@Serializable data class GlobalCampaign(val mapHash:String,val home:String,val era:String,val year:Int,val seed:Long,
 val countries:Map<String,GlobalCountryState>,val cities:Map<String,GlobalCityState>,
 val diplomacy:Map<String,Int> = emptyMap(),val notes:List<String> = emptyList(),val powerFantasy:Boolean=false,val regionOwners:Map<String,String> = emptyMap(),val disabledPerks:Set<String> = setOf("LONG_LIFE"),val actor:GlobalPerson?=null,val lifeRecords:List<GlobalLifeRecord> = emptyList(),val warOwners:Map<String,String> = emptyMap(),val wars:List<GlobalWar> = emptyList(),val warHistory:List<GlobalWarRecord> = emptyList(),val seaRoutes:List<GlobalSeaRoute> = emptyList(),val seaConflict:GlobalSeaConflict?=null,val seaAccess:GlobalSeaAccess?=null,val marriages:List<GlobalMarriage> = emptyList(),val children:List<GlobalChild> = emptyList(),val localOffices:Map<String,GlobalLocalOffice> = emptyMap(),val units:List<GlobalUnit> = emptyList(),val nextUnitId:Int=1,val civic:GlobalCivicState?=null,val social:GlobalSocialState=GlobalSocialState(),val autonomousFamilies:Set<Int> = emptySet(),val nominatedHeirs:Map<Int,Int> = emptyMap(),val tradePartners:Set<String> = emptySet(),val month:Int=0,val marches:List<GlobalMarch> = emptyList(),val truces:List<GlobalTruce> = emptyList(),val autonomousWorld:Boolean=false,val foreignRelations:List<GlobalForeignRelation> = emptyList(),val regionalDevelopment:Map<String,Int> = emptyMap(),val continuousWars:Boolean=false,val territoryHistory:List<GlobalTerritoryFrame> = emptyList(),val annualConflicts:List<GlobalConflictPair> = emptyList(),val annualContested:Set<String> = emptySet(),val stateSuccession:Boolean=false,val fallenStates:Set<String> = emptySet(),val stateHistory:List<GlobalStateRecord> = emptyList(),val restorationPledges:List<GlobalRestorationPledge> = emptyList(),val alliances:List<GlobalAlliance> = emptyList(),val protectorates:List<GlobalProtectorate> = emptyList(),val livingEconomy:Boolean=false,val market:Map<String,GlobalMarketState> = emptyMap(),val migrationHistory:List<GlobalMigration> = emptyList(),val dynamicCountries:Map<String,GlobalFoundedState> = emptyMap(),val historicalEvents:Boolean=false,val worldEvents:List<GlobalWorldEvent> = emptyList(),val reunifications:List<GlobalReunification> = emptyList(),val reigns:List<GlobalReign> = emptyList(),val annualDefenseClaims:List<GlobalProtectorate> = emptyList(),val regionalFunds:Map<String,GlobalRegionalFund> = emptyMap(),val construction:Map<String,Map<String,Int>> = emptyMap(),val appointees:Map<String,GlobalAppointee> = emptyMap(),val conversations:Map<String,List<GlobalChatTurn>> = emptyMap(),val regionTrends:Map<String,GlobalLocalTrend> = emptyMap(),val cityTrends:Map<String,GlobalLocalTrend> = emptyMap())
object GlobalCampaignEngine {
 val perks=linkedMapOf("TREASURY" to "国库补满","PROSPERITY" to "稳定繁荣强化","POPULATION" to "人口翻倍","FREE_BUILD" to "免费建设","FREE_ENVOY" to "免费使臣","MAX_CITIES" to "城市满级","MAX_RELATION" to "外交满值","ANNEX" to "领地接管","LONG_LIFE" to "长生不老","PERSON_BOOST" to "人物属性强化","PERSON_WEALTH" to "个人财富补满")
 fun perk(c:GlobalCampaign,id:String)=c.powerFantasy&&id in perks&&id !in c.disabledPerks
 fun setPerk(c:GlobalCampaign,id:String,enabled:Boolean):GlobalCampaign {require(c.powerFantasy&&id in perks);return c.copy(disabledPerks=if(enabled)c.disabledPerks-id else c.disabledPerks+id)}
 val eras=listOf("古代","中世纪","近代","现代","架空")
 fun create(atlas:GlobalAtlas,hash:String,home:String,era:String,year:Int,seed:Long,powerFantasy:Boolean=false,personName:String="无名君主",role:String="君主",age:Int=30):GlobalCampaign {
  require(hash.matches(Regex("[0-9a-f]{64}"))&&home in atlas.countries.map{it.id}&&era in eras&&year in -5000..3000)
  val counts=atlas.regions.groupingBy{it.sourceOwner}.eachCount()
  val countries=atlas.countries.associate{c->
   val count=counts[c.id]?:0
   // Synthetic scenario starting parameters, NOT current or historical census data.
   c.id to GlobalCountryState(c.sourceName.ifBlank{c.id},10000L+count*20000L,100L+count*15L)
  }
  val c=GlobalCampaign(hash,home,era,year,seed,countries,atlas.cities.associate{it.id to GlobalCityState()},notes=listOf("架空初始国情：来源地图的疆域与名称，不代表真实历史人口和经济。"),powerFantasy=powerFantasy)
  return GlobalLifeEngine.newPerson(c,personName,role,age)
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign,hash:String) {
  require(c.mapHash==hash&&hash.matches(Regex("[0-9a-f]{64}"))&&c.home in c.countries&&c.era in eras&&c.year in -5000..9999)
  require(c.countries.keys==atlas.countries.map{it.id}.toSet()+c.dynamicCountries.keys&&c.cities.keys==atlas.cities.map{it.id}.toSet())
  GlobalEraSociety.verify(c)
  GlobalIndependenceEngine.verify(atlas,c)
  GlobalReunificationEngine.verify(c)
  GlobalReignEngine.verify(c)
  GlobalWorldEvents.verify(c)
  require(c.countries.values.all{it.name.length in 1..120&&it.population in 1..100000000000L&&it.treasury in 0..100000000000L&&it.tax in 5..35&&it.stability in 0..100&&it.prosperity in 0..100&&it.fleet in 0..20})
  require(c.regionOwners.keys.all{key->atlas.regions.any{it.id==key}}&&c.regionOwners.values.all{it in c.countries})
  require(c.powerFantasy||c.regionOwners.isEmpty()){"普通模式不可包含爽文领地接管记录"}
  require(c.disabledPerks.all{it in perks})
  GlobalLifeEngine.verify(c)
  GlobalFamilyEngine.verify(c)
  GlobalCourtEngine.verify(atlas,c)
  GlobalConstruction.verify(atlas,c)
  GlobalAppointments.verify(atlas,c)
  GlobalDialogue.verify(c)
  GlobalWarEngine.verify(atlas,c)
  GlobalTradeEngine.verify(c)
  GlobalMarchEngine.verify(atlas,c)
  GlobalPeaceEngine.verify(c)
  GlobalNpcEngine.verify(c)
  GlobalRegionalEconomy.verify(atlas,c)
  GlobalLocalEconomy.verify(atlas,c)
  GlobalRegionalFinance.verify(atlas,c)
  GlobalStateSuccession.verify(atlas,c)
  GlobalRestorationAid.verify(c)
  GlobalAllianceEngine.verify(c)
  GlobalProtectionEngine.verify(c)
  GlobalLivingEconomy.verify(c)
  GlobalTerritoryHistory.verify(atlas,c)
  GlobalConflictYear.verify(atlas,c)
  GlobalSeaEngine.verify(atlas,c)
  GlobalDevelopmentEngine.verify(c)
  GlobalUnitEngine.verify(atlas,c)
  GlobalCivicEngine.verify(atlas,c)
  GlobalSocialEngine.verify(atlas,c)
  require(c.cities.values.all{it.development in 1..10}&&c.diplomacy.keys.all{it!=c.home&&it in c.countries}&&c.diplomacy.values.all{it in 0..100}&&c.notes.size<=32)
 }
 fun owners(atlas:GlobalAtlas,c:GlobalCampaign?)=atlas.regions.associate{it.id to (c?.regionOwners?.get(it.id)?:c?.warOwners?.get(it.id)?:it.sourceOwner)}
 private fun note(c:GlobalCampaign,text:String)=c.copy(notes=(c.notes+text).takeLast(32))
 private fun updateHome(c:GlobalCampaign,n:GlobalCountryState)=c.copy(countries=c.countries+(c.home to n))
 fun setTax(c:GlobalCampaign,delta:Int):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(delta in listOf(-2,2));val n=c.countries.getValue(c.home);val tax=n.tax+delta;require(tax in 5..35){"税率须在5%至35%"}
  return note(updateHome(c,n.copy(tax=tax)),"第${c.year}年：本国税率调整至$tax%。")
 }
 fun renameHome(c:GlobalCampaign,name:String):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(name.isNotBlank()&&name.length<=50&&name.none{it.isISOControl()}){"国名无效"}
  return note(updateHome(c,c.countries.getValue(c.home).copy(name=name)),"第${c.year}年：本国更名为$name。")
 }
 fun invest(atlas:GlobalAtlas,c:GlobalCampaign,cityId:String):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  val city=atlas.cities.find{it.id==cityId}?:error("城市不存在")
  require(city.regionId!=null&&owners(atlas,c)[city.regionId]==c.home){"仅可建设当前本国且归属已确认的城市"}
  val old=c.cities.getValue(cityId);val n=c.countries.getValue(c.home)
  require(old.development<10){"已达建设上限"}
  val cost=if(perk(c,"FREE_BUILD"))0L else 20L*old.development;require(n.treasury>=cost){"国库不足"}
  return note(updateHome(c,n.copy(treasury=n.treasury-cost)).copy(cities=c.cities+(cityId to old.copy(development=old.development+1))),"第${c.year}年：${city.name}建设投入$cost，发展等级+1。")
 }
 fun envoy(c:GlobalCampaign,target:String):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(target!=c.home&&target in c.countries&&target !in c.fallenStates){"请选择存续外国"}
  val n=c.countries.getValue(c.home);val cost=if(perk(c,"FREE_ENVOY"))0L else 15L;require(n.treasury>=cost){"国库不足"}
  val previous=c.diplomacy[target]?:50;require(previous<100){"关系已达上限"}
  return note(updateHome(c,n.copy(treasury=n.treasury-cost)).copy(diplomacy=c.diplomacy+(target to (previous+5).coerceAtMost(100))),"第${c.year}年：向${c.countries.getValue(target).name}派使，支出$cost。")
 }
 fun powerUp(c:GlobalCampaign,kind:String):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(perk(c,kind)){"此爽文特权未开启"}
  val n=c.countries.getValue(c.home)
  val updated=when(kind){
   "TREASURY"->n.copy(treasury=100000000000L)
   "PROSPERITY"->n.copy(stability=100,prosperity=100)
   "POPULATION"->n.copy(population=(n.population*2).coerceAtMost(100000000000L))
   else->error("未知爽文功能")
  }
  return note(updateHome(c,updated),"【爽文】第${c.year}年：${when(kind){"TREASURY"->"国库补满";"PROSPERITY"->"稳定与繁荣满值";else->"人口翻倍"}}。")
 }
 fun maxCities(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(perk(c,"MAX_CITIES")){"此爽文特权未开启"}
  val owners=owners(atlas,c);val ids=atlas.cities.filter{owners[it.regionId]==c.home}.map{it.id}.toSet()
  return note(c.copy(cities=c.cities.mapValues{(id,s)->if(id in ids)s.copy(development=10)else s}),"【爽文】本国${ids.size}座城市发展满级。")
 }
 fun maxRelation(c:GlobalCampaign,target:String):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(perk(c,"MAX_RELATION")&&target!=c.home&&target in c.countries&&target !in c.fallenStates){"须选择爽文模式的外国"}
  return note(c.copy(diplomacy=c.diplomacy+(target to 100)),"【爽文】与${c.countries.getValue(target).name}关系满值。")
 }
 fun annexRegion(atlas:GlobalAtlas,c:GlobalCampaign,id:String):GlobalCampaign {
  GlobalLifeEngine.requireGovern(c)
  require(perk(c,"ANNEX")){"此爽文特权未开启"}
  val region=atlas.regions.firstOrNull{it.id==id}?:error("领地不存在")
  require(owners(atlas,c)[id]!=c.home){"已经属于本国"}
  return GlobalTerritoryHistory.record(c,GlobalStateSuccession.reconcile(atlas,c,note(c.copy(regionOwners=c.regionOwners+(id to c.home)),"【爽文】${region.sourceName.ifBlank{id}}领土归属已变更；城市随行政区归属。")))
 }
 fun advanceMonth(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign {
  require(c.year<9999){"达到模拟年份上限"}
  val negotiated=GlobalPeaceEngine.advanceNpc(atlas,GlobalProtectionEngine.rememberDefense(c))
  val next=GlobalWarEngine.advanceMonthly(atlas,GlobalMarchEngine.step(atlas,negotiated).copy(month=(c.month+1).coerceAtMost(11)))
  return GlobalAppointments.prune(atlas,if(c.month==11)advanceYear(atlas,next) else GlobalSocialEngine.advanceEncounters(GlobalNpcEngine.advanceMilitary(atlas,next)))
 }
 fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign {
  require(c.year<9999){"达到模拟年份上限"}
  var x=c
  repeat(12-c.month){x=advanceMonth(atlas,x)}
  return x
 }
 private fun advanceYear(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign {
  require(c.year<9999){"达到模拟年份上限"}
  val owners=owners(atlas,c)
  val regionalSettlement=GlobalRegionalFinance.settle(c,owners)
  val regional=regionalSettlement.centralIncome
  val infrastructure=GlobalConstruction.income(atlas,c,owners)
  val urban=atlas.cities.mapNotNull{city->owners[city.regionId]?.let{it to GlobalLocalEconomy.cityIncome(c,city.id,city.regionId)}}.groupingBy{it.first}.fold(0L){acc,item->acc+item.second}
  val next=c.countries.mapValues{(id,n)->
   if(id in c.fallenStates)return@mapValues n
   val rng=Random(c.seed xor (c.year.toLong()*1000003L) xor id.hashCode().toLong())
   val tax=if(id==c.home&&GlobalLifeEngine.canGovern(c))n.tax else when{n.stability<40->(n.tax-2).coerceAtLeast(5);n.treasury<20&&n.stability>=55->(n.tax+2).coerceAtMost(35);else->n.tax}
   val income=(n.population/1000*tax/100+(urban[id]?:0)+GlobalDevelopmentEngine.technologyIncome(n)+(regional[id]?:0L)+(infrastructure[id]?:0L)).coerceAtLeast(1)
   val expense=(n.population/6000+5+(n.identity?.administrationCost?:0L)).coerceAtLeast(1)
   val growth=if(n.stability>=40)rng.nextInt(0,if(c.era in listOf("古代","中世纪"))2 else 3) else -1
   val stability=(n.stability+(if(tax>(n.identity?.taxTolerance?:25))-2 else if(tax<12)1 else 0)+if(n.treasury+income<expense)-2 else 0).coerceIn(0,100)
   n.copy(tax=tax,population=(n.population+n.population*growth/100).coerceIn(1,100000000000L),treasury=(n.treasury+income-expense).coerceIn(0,100000000000L),stability=stability,prosperity=(n.prosperity+if(income>=expense)1 else -1).coerceIn(0,100))
  }
  val states=next.toMutableMap();val cities=c.cities.toMutableMap()
  val cityGroups=atlas.cities.filter{owners[it.regionId]!=null}.groupBy{owners[it.regionId]!!}
  var built=0
  for((id,n) in next){
   if(id==c.home&&GlobalLifeEngine.canGovern(c))continue
   val eligible=cityGroups[id].orEmpty().filter{cities.getValue(it.id).development<10&&it.regionId !in c.annualContested&&!GlobalConstruction.blocked(c,it.regionId.orEmpty())}
   if(eligible.isEmpty()||n.stability<50)continue
   val choice=eligible.minWithOrNull(compareBy<AtlasCity>{cities.getValue(it.id).development}.thenBy{it.id})?:continue
   val old=cities.getValue(choice.id);val cost=20L*old.development
   if(n.treasury>=cost+50){cities[choice.id]=old.copy(development=old.development+1);states[id]=n.copy(treasury=n.treasury-cost);built++}
  }
  val updated=note(c.copy(year=c.year+1,month=0,countries=states,cities=cities,regionalFunds=regionalSettlement.funds),"第${c.year+1}年：${next.size}国财政、人口与稳定结算；自主城市建设${built}项；本国国库${states.getValue(c.home).treasury}。")
  val protectionPaid=GlobalProtectionEngine.settle(updated,closingYear=c.year)
  val peaceful=GlobalProtectionEngine.expire(GlobalAllianceEngine.expire(GlobalRestorationAid.expire(GlobalPeaceEngine.expire(protectionPaid))))
  val blockedSeaTrade=GlobalConflictYear.pairs(updated)
  val funded=GlobalTradeEngine.settle(peaceful,blockedSeaTrade).copy(annualConflicts=emptyList(),annualContested=emptySet())
  val land=GlobalWarEngine.advance(atlas,funded)
  val sea=GlobalSeaEngine.advance(atlas,land,blockedSeaTrade)
  val court=GlobalCourtEngine.advance(atlas,sea)
  val military=GlobalUnitEngine.advance(atlas,court)
  val development=GlobalDevelopmentEngine.advance(military)
  val civic=GlobalCivicEngine.advance(atlas,development)
  val society=GlobalSocialEngine.advance(civic)
  val family=GlobalFamilyEngine.advance(society)
  val life=GlobalLifeEngine.advance(family)
  val pledged=GlobalRestorationAid.advanceNpc(atlas,life)
  val restored=GlobalStateSuccession.advanceNpc(atlas,pledged)
  val autonomous=GlobalNpcEngine.advance(atlas,restored,blockedSeaTrade)
  val developed=GlobalRegionalEconomy.advanceNpc(atlas,autonomous,updated.annualContested+updated.wars.map{it.target})
  val allied=GlobalAllianceEngine.advanceNpc(atlas,developed,blockedSeaTrade)
  val protected=GlobalProtectionEngine.advance(atlas,allied,blockedSeaTrade)
  val market=GlobalLivingEconomy.advance(atlas,protected,blockedSeaTrade)
  val events=GlobalWorldEvents.advance(atlas,market)
  val independent=GlobalIndependenceEngine.advanceNpc(atlas,events)
  return GlobalEraSociety.advance(GlobalLocalEconomy.evolve(atlas,c,GlobalReunificationEngine.advanceNpc(atlas,independent)))
 }
}
