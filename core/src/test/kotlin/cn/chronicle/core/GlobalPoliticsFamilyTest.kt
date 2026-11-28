package cn.chronicle.core
import kotlin.test.*
class GlobalPoliticsFamilyTest{
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p))),listOf(AtlasCity("ca","甲城",AtlasPoint(.2,.2),"ra")),emptyList(),true)
 private val hash="a".repeat(64)
 private fun base()=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
 @Test fun politicalPolicy(){
  val c=GlobalCivicEngine.appoint(GlobalCivicEngine.enable(base()),"财政","甲官")
  val minister=c.civic!!.ministers.getValue("财政").copy(faction="财赋")
  val fixed=c.copy(civic=c.civic!!.copy(ministers=mapOf("财政" to minister)))
  val policy=GlobalCivicEngine.setPolicy(fixed,"财赋")
  assertFails{GlobalCivicEngine.setPolicy(policy,"民生")}
  val next=GlobalCampaignEngine.advance(atlas,policy)
  assertEquals(65,next.civic!!.ministers.getValue("财政").loyalty)
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun familyAutonomyAndNomination(){
  val married=GlobalFamilyEngine.marry(base(),"甲")
  val later=married.copy(year=1001)
  val first=GlobalFamilyEngine.addChild(later,"乙")
  val second=GlobalFamilyEngine.addChild(first.copy(year=1002),"丙")
  val kids=second.copy(year=1020)
  assertEquals(kids,GlobalFamilyEngine.advance(kids))
  val enabled=GlobalFamilyEngine.setAutonomy(kids,true)
  val developed=GlobalFamilyEngine.advance(enabled)
  assertNotNull(developed.children[0].career)
  assertTrue(developed.children[0].savings>0)
  val designated=GlobalFamilyEngine.nominate(developed,1)
  val retired=GlobalLifeEngine.retire(designated)
  val alternate=GlobalFamilyEngine.inherit(retired,2)
  assertEquals(retired.countries.getValue("a").stability-3,alternate.countries.getValue("a").stability)
  assertEquals(retired.countries.getValue("a").treasury,alternate.countries.getValue("a").treasury)
  assertEquals("丙",alternate.actor!!.name)
  GlobalCampaignEngine.verify(atlas,alternate,hash)
 }
}
