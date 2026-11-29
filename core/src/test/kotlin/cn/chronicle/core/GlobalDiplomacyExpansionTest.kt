package cn.chronicle.core
import kotlin.test.*

class GlobalDiplomacyExpansionTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0))),AtlasCountry("c","C",listOf(square(2.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0))),AtlasRegion("rc","C","c",listOf(square(2.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(stateSuccession=true,countries=c.countries.mapValues{(_,n)->n.copy(treasury=1000,stability=80)})
 }
 @Test fun thirdPartyPledgeIsConditionalAndConservesFunds(){
  val c=game().copy(fallenStates=setOf("b"),warOwners=mapOf("rb" to "c"))
  val pledged=GlobalRestorationAid.pledge(c,"b")
  assertEquals(c.countries,pledged.countries)
  assertFails{GlobalRestorationAid.pledge(pledged,"b")}
  val restored=GlobalStateSuccession.restoreFor(atlas,pledged,"rb","c")
  assertEquals(970L,restored.countries.getValue("a").treasury)
  assertEquals(950L,restored.countries.getValue("c").treasury)
  assertEquals(1080L,restored.countries.getValue("b").treasury)
  assertEquals(3000L,restored.countries.values.sumOf{it.treasury})
  assertTrue(restored.restorationPledges.isEmpty())
  GlobalCampaignEngine.verify(atlas,restored,hash)
  val expired=GlobalRestorationAid.expire(pledged.copy(year=1003))
  assertTrue(expired.restorationPledges.isEmpty())
  assertEquals(c.countries,expired.countries)
 }
 @Test fun allianceBlocksWarIndependentlyOfFriendship(){
  val c=game().copy(diplomacy=mapOf("b" to 80))
  val signed=GlobalAllianceEngine.sign(c,"b")
  assertTrue(GlobalAllianceEngine.active(signed,"a","b"))
  assertEquals(985L,signed.countries.getValue("a").treasury)
  val low=signed.copy(diplomacy=mapOf("b" to 0))
  assertEquals("双方存在盟约",GlobalWarEngine.problem(atlas,low,"rb"))
  val left=GlobalAllianceEngine.leave(low,"b")
  assertNull(GlobalWarEngine.problem(atlas,left,"rb"))
  GlobalCampaignEngine.verify(atlas,signed,hash)
  assertTrue(GlobalAllianceEngine.expire(signed.copy(year=1005)).alliances.isEmpty())
 }
 @Test fun neighborsFollowCurrentOwnership(){
  val c=game()
  val index=GlobalBorderIndex(atlas)
  val owners=GlobalCampaignEngine.owners(atlas,c)
  assertEquals(listOf("b"),AtlasCountryFocus.neighbors(owners,"a",index))
  assertEquals(listOf("c"),AtlasCountryFocus.neighbors(owners+("rb" to "a"),"a",index))
 }
 @Test fun npcAllianceDoesNotChargePlayer(){
  val c=game().copy(autonomousWorld=true,foreignRelations=listOf(GlobalForeignRelation("b","c",85)))
  val next=GlobalAllianceEngine.advanceNpc(atlas,c,emptySet())
  assertTrue(GlobalAllianceEngine.active(next,"b","c"))
  assertEquals(c.countries.getValue("a"),next.countries.getValue("a"))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
}
