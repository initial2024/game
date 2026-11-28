package cn.chronicle.core
import kotlin.test.*
class GlobalFamilyCourtTest{
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","A城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","B城",AtlasPoint(.2,.2),"rb")),emptyList(),true)
 private val hash="a".repeat(64)
 @Test fun familySuccession(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,false,"甲","君主",25)
  c=GlobalFamilyEngine.marry(c,"乙")
  assertFails{GlobalFamilyEngine.addChild(c,"丙")}
  c=GlobalCampaignEngine.advance(atlas,c)
  c=GlobalFamilyEngine.addChild(c,"丙")
  assertFails{GlobalFamilyEngine.addChild(c,"丁")}
  repeat(6){c=GlobalCampaignEngine.advance(atlas,c)}
  c=GlobalFamilyEngine.educate(c,1)
  repeat(12){c=GlobalCampaignEngine.advance(atlas,c)}
  val wealth=c.actor!!.wealth
  c=GlobalLifeEngine.retire(c)
  val next=GlobalFamilyEngine.inherit(c,1)
  assertEquals("丙",next.actor!!.name);assertEquals(18,next.actor!!.age);assertEquals(wealth,next.actor!!.wealth);assertEquals(33,next.actor!!.ability)
  assertEquals(c.countries,next.countries);assertTrue(next.children.single().inherited)
  assertFails{GlobalFamilyEngine.inherit(next,1)}
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun evidenceAndDomesticPermission(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42).let{it.copy(localOffices=mapOf("ca" to GlobalLocalOffice("a",misconduct=12)))}
  assertFails{GlobalCourtEngine.rectify(atlas,c,"ca")}
  assertFails{GlobalCourtEngine.inspect(atlas,c,"cb")}
  val inspected=GlobalCourtEngine.inspect(atlas,c,"ca")
  assertEquals(12,inspected.localOffices.getValue("ca").evidence)
  assertFails{GlobalCourtEngine.inspect(atlas,inspected,"ca")}
  val rectified=GlobalCourtEngine.rectify(atlas,inspected,"ca")
  assertEquals(c.countries.getValue("a").treasury+7,rectified.countries.getValue("a").treasury)
  assertEquals(2,rectified.localOffices.getValue("ca").generation)
  assertFails{GlobalCourtEngine.rectify(atlas,rectified,"ca")}
  val relief=GlobalCourtEngine.relief(atlas,rectified,"ca")
  assertFails{GlobalCourtEngine.relief(atlas,relief,"ca")}
  val next=GlobalCampaignEngine.advance(atlas,inspected)
  assertFails{GlobalCourtEngine.rectify(atlas,next,"ca")}
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
}
