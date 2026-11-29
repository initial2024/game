package cn.chronicle.core
import kotlin.test.*

class GlobalStateSuccessionTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(continuousWars=true,countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000,population=10000000,stability=100,prosperity=100)))
 }
 @Test fun optionalEliminationAndRestorationPreserveIdentity(){
  val c=game()
  assertFails{GlobalWarEngine.declare(atlas,c,"rb")}
  val enabled=GlobalStateSuccession.setEnabled(atlas,c,true)
  var war=GlobalWarEngine.declare(atlas,enabled,"rb")
  repeat(3){war=GlobalCampaignEngine.advanceMonth(atlas,war)}
  assertEquals(setOf("b"),war.fallenStates)
  assertEquals("a",GlobalCampaignEngine.owners(atlas,war)["rb"])
  assertEquals(c.countries.keys,war.countries.keys)
  assertFails{GlobalCampaignEngine.envoy(war,"b")}
  assertFails{GlobalStateSuccession.setEnabled(atlas,war,false)}
  assertEquals("亡国 · 身份保留",GlobalCountryOverview.summarize(atlas,war).first{it.id=="b"}.territorialStatus)
  GlobalCampaignEngine.verify(atlas,war,hash)
  val frozen=GlobalCampaignEngine.advance(atlas,war)
  assertEquals(war.countries.getValue("b"),frozen.countries.getValue("b"))
  val restored=GlobalStateSuccession.restore(atlas,frozen,"rb")
  assertTrue(restored.fallenStates.isEmpty())
  assertEquals("b",GlobalCampaignEngine.owners(atlas,restored)["rb"])
  assertEquals(listOf(false,true),restored.stateHistory.map{it.restored})
  assertEquals(frozen.countries.values.sumOf{it.population},restored.countries.values.sumOf{it.population})
  assertEquals(frozen.countries.values.sumOf{it.treasury},restored.countries.values.sumOf{it.treasury})
  GlobalCampaignEngine.verify(atlas,restored,hash)
  assertEquals(restored,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),restored)))
 }
 @Test fun playerLastRegionProtectedAndLegacyModeUnchanged(){
  val c=GlobalStateSuccession.setEnabled(atlas,game(),true)
  assertNotNull(GlobalWarEngine.problem(atlas,c,"ra",attacker="b"))
  assertFalse(GlobalStateSuccession.canEliminate(c,c.home))
  val old=game().copy(powerFantasy=true)
  val sandbox=GlobalCampaignEngine.annexRegion(atlas,old,"rb")
  assertTrue(sandbox.fallenStates.isEmpty())
  GlobalCampaignEngine.verify(atlas,sandbox,hash)
 }
 @Test fun restorationCannotReleaseOccupiedRegion(){
  val c=GlobalStateSuccession.setEnabled(atlas,game().copy(powerFantasy=true),true)
  val annex=GlobalCampaignEngine.annexRegion(atlas,c,"rb")
  assertEquals(setOf("b"),annex.fallenStates)
  val unit=GlobalUnitEngine.create(atlas,annex,"rb","守军")
  assertNotNull(GlobalStateSuccession.restoreProblem(atlas,unit,"rb"))
  assertFails{GlobalStateSuccession.restore(atlas,unit,"rb")}
  val restored=GlobalStateSuccession.restore(atlas,GlobalUnitEngine.dismiss(unit,unit.units.single().id),"rb")
  assertTrue(restored.fallenStates.isEmpty())
  GlobalCampaignEngine.verify(atlas,restored,hash)
 }
}
