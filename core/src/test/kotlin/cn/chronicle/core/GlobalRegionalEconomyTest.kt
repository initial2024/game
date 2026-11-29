package cn.chronicle.core
import kotlin.test.*

class GlobalRegionalEconomyTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0),square(2.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0))),AtlasRegion("rc","C","b",listOf(square(2.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun npcInvestmentUsesRealBudgetAndSkipsContestedRegions(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries.mapValues{(_,n)->n.copy(treasury=500,stability=80)})
  assertEquals(c,GlobalRegionalEconomy.advanceNpc(atlas,c))
  c=c.copy(autonomousWorld=true)
  val next=GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb"))
  assertEquals(mapOf("rc" to 1),next.regionalDevelopment)
  assertEquals(485L,next.countries.getValue("b").treasury)
  assertEquals(c.countries.getValue("a"),next.countries.getValue("a"))
  assertEquals(next,GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb")))
  assertEquals(c,GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb","rc")))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun investmentAndAnnualIncomeFollowCurrentOwner(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000)))
  val p=GlobalRegionalEconomy.profile(c.seed,"ra")
  assertEquals(p,GlobalRegionalEconomy.profile(c.seed,"ra"))
  assertFails{GlobalRegionalEconomy.invest(atlas,c,"rb")}
  val invested=GlobalRegionalEconomy.invest(atlas,c,"ra")
  assertEquals(c.countries.getValue("a").treasury-15,invested.countries.getValue("a").treasury)
  val income=GlobalRegionalEconomy.net(p,1,false)
  assertEquals(income,GlobalRegionalEconomy.income(invested,GlobalCampaignEngine.owners(atlas,invested))["a"])
  val captured=invested.copy(warOwners=mapOf("ra" to "b"))
  assertEquals(income,GlobalRegionalEconomy.income(captured,GlobalCampaignEngine.owners(atlas,captured))["b"])
  val normal=GlobalCampaignEngine.advance(atlas,c)
  val developed=GlobalCampaignEngine.advance(atlas,invested)
  assertEquals(normal.countries.getValue("a").treasury-15+income,developed.countries.getValue("a").treasury)
  val blocked=invested.copy(wars=listOf(GlobalWar("b","a","ra",1000)))
  assertTrue(GlobalRegionalEconomy.income(blocked,GlobalCampaignEngine.owners(atlas,blocked)).getValue("a")<income)
  GlobalCampaignEngine.verify(atlas,developed,hash)
 }
 @Test fun regionalEstimatesPartitionCurrentOwnerPopulation(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42).copy(regionalDevelopment=mapOf("rb" to 3))
  val b=GlobalRegionalEconomy.localEstimate(atlas,c,"rb")
  val d=GlobalRegionalEconomy.localEstimate(atlas,c,"rc")
  assertEquals(c.countries.getValue("b").population,b.population+d.population)
  assertTrue(b.population>d.population)
  assertTrue(b.population<c.countries.getValue("b").population)
  val captured=c.copy(warOwners=mapOf("rb" to "a"))
  assertEquals(captured.countries.getValue("b").population,GlobalRegionalEconomy.localEstimate(atlas,captured,"rc").population)
 }

}
