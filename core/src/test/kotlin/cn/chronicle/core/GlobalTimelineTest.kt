package cn.chronicle.core
import kotlin.test.*

class GlobalTimelineTest {
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0),square(2.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0))),AtlasRegion("rc","C","b",listOf(square(2.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(continuousWars=true,countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000,population=10000000,stability=100,prosperity=100)))
 }
 @Test fun monthlyWarResolvesAtThirdTickAndHistoryIsReadOnly(){
  val c=GlobalUnitEngine.create(atlas,game(),"ra","前锋")
  val war=GlobalWarEngine.declare(atlas,c,"rb",c.units.single().id)
  val one=GlobalCampaignEngine.advanceMonth(atlas,war)
  val two=GlobalCampaignEngine.advanceMonth(atlas,one)
  assertEquals(2,one.wars.single().monthsRemaining);assertEquals(1,two.wars.single().monthsRemaining)
  assertFalse(GlobalClockPolicy.shouldPause(war,one))
  assertEquals("b",GlobalCampaignEngine.owners(atlas,two)["rb"])
  val three=GlobalCampaignEngine.advanceMonth(atlas,two)
  assertTrue(three.wars.isEmpty());assertEquals("a",GlobalCampaignEngine.owners(atlas,three)["rb"])
  assertEquals("rb",three.units.single().region)
  assertTrue(GlobalClockPolicy.shouldPause(two,three))
  assertEquals("b",GlobalTerritoryHistory.owners(atlas,three.territoryHistory.first())["rb"])
  assertEquals("a",GlobalTerritoryHistory.owners(atlas,three.territoryHistory.last())["rb"])
  assertTrue(GlobalNpcEngine.pair("a","b") in GlobalConflictYear.pairs(three))
  GlobalCampaignEngine.verify(atlas,three,hash)
  val decoded=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),three))
  assertEquals(three,decoded)
 }
 @Test fun lateYearWarCarriesAcrossBoundary(){
  val war=GlobalWarEngine.declare(atlas,game().copy(month=10),"rb")
  val next=GlobalCampaignEngine.advance(atlas,war)
  assertEquals(1001,next.year);assertEquals(0,next.month)
  assertEquals(1,next.wars.single().monthsRemaining)
  GlobalCampaignEngine.verify(atlas,next,hash)
  val done=GlobalCampaignEngine.advanceMonth(atlas,next)
  assertEquals("a",GlobalCampaignEngine.owners(atlas,done)["rb"])
  GlobalCampaignEngine.verify(atlas,done,hash)
 }
 @Test fun annualAndMonthlyPathsAgreeWithCrossMonthWar(){
  val war=GlobalWarEngine.declare(atlas,game(),"rb")
  var x=war
  repeat(12){x=GlobalCampaignEngine.advanceMonth(atlas,x)}
  assertEquals(GlobalCampaignEngine.advance(atlas,war),x)
  assertTrue(x.annualConflicts.isEmpty())
  GlobalCampaignEngine.verify(atlas,x,hash)
 }
 @Test fun territoryOverviewPreservesIdentityAfterTotalSandboxAnnexation(){
  val c=game().copy(powerFantasy=true)
  val initial=GlobalCountryOverview.summarize(atlas,c)
  assertEquals(2,initial.first{it.id=="b"}.currentRegions)
  val annex=GlobalCampaignEngine.annexRegion(atlas,GlobalCampaignEngine.annexRegion(atlas,c,"rb"),"rc")
  val summary=GlobalCountryOverview.summarize(atlas,annex)
  assertEquals(3,summary.first{it.id=="a"}.currentRegions)
  assertEquals("失去全部领地",summary.first{it.id=="b"}.territorialStatus)
  assertEquals(c.countries.keys,annex.countries.keys)
  GlobalCampaignEngine.verify(atlas,annex,hash)
 }
 @Test fun peaceDoesNotEraseCurrentYearTradeImpact(){
  var c=game()
  c=GlobalCampaignEngine.envoy(GlobalCampaignEngine.envoy(c,"b"),"b")
  c=GlobalTradeEngine.open(c,"b")
  val war=GlobalWarEngine.declare(atlas,c,"rb")
  var peace=GlobalPeaceEngine.negotiate(war,"b")
  repeat(6){peace=GlobalCampaignEngine.envoy(peace,"b")}
  assertTrue(GlobalTradeEngine.active(peace,"b"))
  assertEquals(peace.countries,GlobalTradeEngine.settle(peace,GlobalConflictYear.pairs(peace)).countries)
  assertTrue(GlobalTradeEngine.settle(peace).countries.getValue("a").treasury>peace.countries.getValue("a").treasury)
  GlobalCampaignEngine.verify(atlas,peace,hash)
 }
 @Test fun annexSnapshotsDoNotMutatePreviousState(){
  val c=game().copy(powerFantasy=true)
  val annex=GlobalCampaignEngine.annexRegion(atlas,c,"rb")
  assertEquals(2,annex.territoryHistory.size)
  assertEquals("b",GlobalTerritoryHistory.owners(atlas,annex.territoryHistory.first())["rb"])
  assertEquals("a",GlobalTerritoryHistory.owners(atlas,annex.territoryHistory.last())["rb"])
  GlobalCampaignEngine.verify(atlas,annex,hash)
 }
}
