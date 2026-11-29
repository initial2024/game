package cn.chronicle.core
import kotlin.test.*

class GlobalIndependenceEventTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0),square(1.0))),AtlasCountry("b","B",listOf(square(2.0),square(3.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","a",listOf(square(1.0))),AtlasRegion("rc","C","b",listOf(square(2.0))),AtlasRegion("rd","D","b",listOf(square(3.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(stateSuccession=true,countries=c.countries.mapValues{(_,n)->n.copy(treasury=1000,population=1000000)})
 }
 @Test fun releasedStateHasPersistentIdentityAndConservesPopulationAndMoney(){
  val c=game();val next=GlobalIndependenceEngine.release(atlas,c,"rb")
  val id=next.dynamicCountries.keys.single()
  assertEquals(id,GlobalCampaignEngine.owners(atlas,next)["rb"])
  assertEquals("a",next.dynamicCountries.getValue(id).parent)
  assertEquals(500000L,next.countries.getValue(id).population)
  assertEquals(c.countries.values.sumOf{it.population},next.countries.values.sumOf{it.population})
  assertEquals(c.countries.values.sumOf{it.treasury},next.countries.values.sumOf{it.treasury})
  assertNotNull(GlobalIndependenceEngine.problem(atlas,next,"ra"))
  assertEquals(1,GlobalCountryOverview.summarize(atlas,next).first{it.id==id}.currentRegions)
  GlobalCampaignEngine.verify(atlas,next,hash)
  assertEquals(next,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),next)))
 }
 @Test fun dynamicStateCanFallAndRestore(){
  val c=GlobalIndependenceEngine.release(atlas,game().copy(powerFantasy=true),"rb")
  val id=c.dynamicCountries.keys.single()
  val annex=GlobalCampaignEngine.annexRegion(atlas,c,"rb")
  assertEquals(setOf(id),annex.fallenStates)
  assertEquals(id,GlobalStateSuccession.restorationTarget(atlas,annex,"rb"))
  val restored=GlobalStateSuccession.restore(atlas,annex,"rb")
  assertEquals(id,GlobalCampaignEngine.owners(atlas,restored)["rb"])
  assertEquals(c.dynamicCountries,restored.dynamicCountries)
  GlobalCampaignEngine.verify(atlas,restored,hash)
 }
 @Test fun npcIndependenceDoesNotSeizePlayerTerritory(){
  val c=game().copy(autonomousWorld=true,countries=game().countries.mapValues{(_,n)->n.copy(stability=20)})
  val next=(0L..200L).asSequence().map{GlobalIndependenceEngine.advanceNpc(atlas,c.copy(seed=it))}.first{it.dynamicCountries.isNotEmpty()}
  assertEquals("b",next.dynamicCountries.values.single().parent)
  assertEquals(c.countries.getValue("a"),next.countries.getValue("a"))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun historicalEventsAreOptionalBoundedAndDeterministic(){
  val c=game()
  assertEquals(c,GlobalWorldEvents.advance(atlas,c))
  val enabled=c.copy(historicalEvents=true)
  val next=(0L..200L).asSequence().map{GlobalWorldEvents.advance(atlas,enabled.copy(seed=it))}.first{it.worldEvents.isNotEmpty()}
  assertTrue(next.worldEvents.size in 1..2)
  assertEquals(next,GlobalWorldEvents.advance(atlas,enabled.copy(seed=next.seed)))
  assertEquals(c.countries.values.sumOf{it.population},next.countries.values.sumOf{it.population})
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
}
