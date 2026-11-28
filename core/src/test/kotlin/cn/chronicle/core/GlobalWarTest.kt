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
 @Test fun nonRulerAndPopulationPerk(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,true)
  val doubled=GlobalCampaignEngine.powerUp(c,"POPULATION");assertEquals(c.countries.getValue("a").population*2,doubled.countries.getValue("a").population)
  val civilian=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,false,"甲","平民",25)
  assertFails{GlobalWarEngine.declare(atlas,civilian,"rb")}
  val skilled=civilian.copy(actor=civilian.actor!!.copy(ability=60,reputation=20))
  val promoted=GlobalLifeEngine.promote(skilled);assertEquals("官员",promoted.actor!!.role);assertFalse(GlobalLifeEngine.canGovern(promoted))
 }
}
