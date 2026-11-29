package cn.chronicle.core
import kotlin.test.*

class GlobalNpcPeaceTest {
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0))),AtlasCountry("c","C",listOf(square(2.0),square(3.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0))),AtlasRegion("rc","C","c",listOf(square(2.0))),AtlasRegion("rd","D","c",listOf(square(3.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(autonomousWorld=true,month=5,countries=c.countries.mapValues{(_,n)->n.copy(treasury=500,stability=50)},wars=listOf(GlobalWar("b","c","rc",1000,monthsRemaining=2)))
 }
 @Test fun autonomousPeacePreservesOwnershipAndPlayerTreasury(){
  val c=game()
  val next=(0L..200L).asSequence().map{GlobalPeaceEngine.advanceNpc(atlas,c.copy(seed=it))}.first{it.wars.isEmpty()}
  assertTrue(GlobalPeaceEngine.active(next,"b","c"))
  assertEquals(c.countries.getValue("a"),next.countries.getValue("a"))
  assertEquals(c.countries.values.sumOf{it.treasury},next.countries.values.sumOf{it.treasury})
  assertEquals(GlobalCampaignEngine.owners(atlas,c),GlobalCampaignEngine.owners(atlas,next))
  assertTrue(GlobalNpcEngine.pair("b","c") in GlobalConflictYear.pairs(next))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun playerWarAndDisabledAutonomyRemainUntouched(){
  val c=game().copy(wars=listOf(GlobalWar("a","b","rb",1000,monthsRemaining=2)))
  assertEquals(c,GlobalPeaceEngine.advanceNpc(atlas,c))
  val off=game().copy(autonomousWorld=false)
  assertEquals(off,GlobalPeaceEngine.advanceNpc(atlas,off))
 }
 @Test fun thirdPartyMediationRecordsIdentityWithoutChargingMediator(){
  val c=game()
  val next=GlobalPeaceEngine.negotiateFor(c,"b","c","a")
  assertEquals("a",next.truces.single().mediator)
  assertEquals(c.countries.getValue("a"),next.countries.getValue("a"))
  assertEquals(460L,next.countries.getValue("b").treasury)
  assertEquals(540L,next.countries.getValue("c").treasury)
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
}
