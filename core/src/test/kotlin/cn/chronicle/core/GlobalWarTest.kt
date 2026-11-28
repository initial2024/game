package cn.chronicle.core
import kotlin.test.*
class GlobalWarTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val p=square(0.0);private val q=square(1.0);private val r=square(2.0)
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(q,r))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(q)),AtlasRegion("rc","C","b",listOf(r))),listOf(AtlasCity("cb","B城",AtlasPoint(1.5,.5),"rb")),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun bordersAndOrdinaryWar(){
  val border=GlobalBorderIndex(atlas);assertEquals(setOf("rb"),border.neighbors("ra"))
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000,population=10000000,stability=100,prosperity=100)))
  assertFails{GlobalWarEngine.declare(atlas,c,"rc")}
  val war=GlobalWarEngine.declare(atlas,c,"rb")
  assertEquals(4940L,war.countries.getValue("a").treasury);assertEquals("b",GlobalCampaignEngine.owners(atlas,war)["rb"])
  assertFails{GlobalWarEngine.declare(atlas,war,"rb")}
  GlobalCampaignEngine.verify(atlas,war,hash)
  val next=GlobalCampaignEngine.advance(atlas,war)
  assertEquals("a",GlobalCampaignEngine.owners(atlas,next)["rb"])
  assertEquals(1,next.warHistory.size);assertEquals(0,next.wars.size)
  assertEquals(next,GlobalCampaignEngine.advance(atlas,war))
  val before=next.cities.getValue("cb").development // NPC may have invested before the annual war resolution.
  assertFails{GlobalCampaignEngine.invest(atlas,war,"cb")}
  val developed=GlobalCampaignEngine.invest(atlas,next,"cb")
  assertEquals(before+1,developed.cities.getValue("cb").development)
  assertEquals(next.countries.getValue("a").treasury-20L*before,developed.countries.getValue("a").treasury)
  assertFails{GlobalWarEngine.declare(atlas,next,"rc")}
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun frontLineUnitIsLockedAndOccupiesCapturedRegion(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000,population=10000000,stability=100,prosperity=100)))
  c=GlobalUnitEngine.create(atlas,c,"ra","前锋")
  val id=c.units.single().id
  assertEquals(listOf(id),GlobalWarEngine.eligibleUnits(atlas,c,"rb").map{it.id})
  assertNotNull(GlobalWarEngine.unitProblem(atlas,c,"rc",id))
  assertNotNull(GlobalWarEngine.unitProblem(atlas,c.copy(units=c.units.map{it.copy(readiness=29)}),"rb",id))
  assertFails{GlobalWarEngine.declare(atlas,c,"rb",999)}
  val war=GlobalWarEngine.declare(atlas,c,"rb",id)
  assertEquals(id,war.wars.single().unitId)
  assertFails{GlobalUnitEngine.dismiss(war,id)}
  assertFails{GlobalUnitEngine.relocate(atlas,war,id,"rb")}
  GlobalCampaignEngine.verify(atlas,war,hash)
  val next=GlobalCampaignEngine.advance(atlas,war)
  assertEquals("a",GlobalCampaignEngine.owners(atlas,next)["rb"])
  assertEquals("rb",next.units.single().region)
  assertEquals(37,next.units.single().readiness)
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun combinedArmyAndTrade(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000,population=10000000,stability=100,prosperity=100)))
  assertFails{GlobalTradeEngine.open(c,"b")}
  c=GlobalCampaignEngine.envoy(GlobalCampaignEngine.envoy(c,"b"),"b")
  c=GlobalTradeEngine.open(c,"b")
  assertTrue(GlobalTradeEngine.active(c,"b"))
  assertTrue(GlobalTradeEngine.settle(c).countries.getValue("a").treasury>c.countries.getValue("a").treasury)
  c=GlobalUnitEngine.create(atlas,c,"ra","前锋");c=GlobalUnitEngine.create(atlas,c,"ra","援军")
  val ids=c.units.map{it.id}
  assertFails{GlobalWarEngine.declareGroup(atlas,c,"rb",listOf(ids.first(),ids.first()))}
  val war=GlobalWarEngine.declareGroup(atlas,c,"rb",ids)
  assertEquals(ids,war.wars.single().participantIds)
  assertEquals(c.countries.getValue("a").treasury-70,war.countries.getValue("a").treasury)
  ids.forEach{assertFails{GlobalUnitEngine.dismiss(war,it)}}
  assertFalse(GlobalTradeEngine.active(war,"b"))
  assertEquals(war.countries,GlobalTradeEngine.settle(war).countries)
  GlobalCampaignEngine.verify(atlas,war,hash)
  val next=GlobalCampaignEngine.advance(atlas,war)
  assertTrue(next.units.all{it.region=="rb"&&it.readiness==37})
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun monthlyMarchProgressAndCancellation(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,true)
  c=GlobalCampaignEngine.annexRegion(atlas,c,"rb")
  c=GlobalCampaignEngine.annexRegion(atlas,c,"rc")
  c=GlobalUnitEngine.create(atlas,c,"ra","行军队")
  val id=c.units.single().id
  val order=GlobalMarchEngine.order(atlas,c,id,"rc")
  assertEquals(listOf("rb","rc"),order.marches.single().remaining)
  assertEquals("ra",order.units.single().region)
  assertFails{GlobalUnitEngine.dismiss(order,id)}
  val first=GlobalCampaignEngine.advanceMonth(atlas,order)
  assertEquals(1,first.month);assertEquals("rb",first.units.single().region)
  assertEquals(listOf("rc"),first.marches.single().remaining)
  assertEquals("rb",GlobalMarchEngine.cancel(first,id).units.single().region)
  val second=GlobalCampaignEngine.advanceMonth(atlas,first)
  assertEquals(2,second.month);assertEquals("rc",second.units.single().region);assertTrue(second.marches.isEmpty())
  GlobalCampaignEngine.verify(atlas,second,hash)
  var monthly=order
  repeat(12){monthly=GlobalCampaignEngine.advanceMonth(atlas,monthly)}
  assertEquals(GlobalCampaignEngine.advance(atlas,order),monthly)
  assertEquals(1001,monthly.year);assertEquals(0,monthly.month)
  GlobalCampaignEngine.verify(atlas,monthly,hash)
 }
 @Test fun nonRulerAndPopulationPerk(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,true)
  val doubled=GlobalCampaignEngine.powerUp(c,"POPULATION");assertEquals(c.countries.getValue("a").population*2,doubled.countries.getValue("a").population)
  val civilian=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,false,"甲","平民",25)
  assertFails{GlobalWarEngine.declare(atlas,civilian,"rb")}
  val skilled=civilian.copy(actor=civilian.actor!!.copy(ability=60,reputation=20))
  val promoted=GlobalLifeEngine.promote(skilled);assertEquals("官员",promoted.actor!!.role);assertFalse(GlobalLifeEngine.canGovern(promoted))
 }
}
