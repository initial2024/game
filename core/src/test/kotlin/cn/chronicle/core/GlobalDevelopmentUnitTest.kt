package cn.chronicle.core
import kotlin.test.*
class GlobalDevelopmentUnitTest {
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("ra2","A2","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun researchPersistsAndCompletes(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  val studying=GlobalDevelopmentEngine.research(c,"农业")
  assertEquals(c.countries.getValue("a").treasury-30,studying.countries.getValue("a").treasury)
  assertFails{GlobalDevelopmentEngine.research(studying,"工艺")}
  GlobalCampaignEngine.verify(atlas,studying,hash)
  val next=GlobalCampaignEngine.advance(atlas,studying)
  assertEquals(1,next.countries.getValue("a").technology["农业"])
  assertNull(next.countries.getValue("a").research)
  assertEquals(3L,GlobalDevelopmentEngine.technologyIncome(next.countries.getValue("a")))
  GlobalCampaignEngine.verify(atlas,next,hash)
  val restored=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),next))
  assertEquals(next,restored)
 }
 @Test fun unitOwnershipAndUpkeep(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  assertFails{GlobalUnitEngine.create(atlas,c,"rb","甲")}
  val built=GlobalUnitEngine.create(atlas,c,"ra","甲")
  val id=built.units.single().id
  assertFails{GlobalUnitEngine.relocate(atlas,built,id,"rb")}
  val moved=GlobalUnitEngine.relocate(atlas,built,id,"ra2")
  assertEquals("ra2",moved.units.single().region)
  val maintained=GlobalUnitEngine.advance(atlas,moved)
  assertEquals(52,maintained.units.single().readiness)
  assertEquals(moved.countries.getValue("a").treasury-2,maintained.countries.getValue("a").treasury)
  val removed=GlobalUnitEngine.dismiss(maintained,id)
  assertTrue(removed.units.isEmpty())
  assertFails{GlobalUnitEngine.dismiss(removed,id)}
  val recreated=GlobalUnitEngine.create(atlas,removed,"ra","乙")
  assertTrue(recreated.units.single().id>id)
  GlobalCampaignEngine.verify(atlas,recreated,hash)
 }
}
