package cn.chronicle.core
import kotlin.test.*
class GlobalCampaignTest {
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val a=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","A城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","B城",AtlasPoint(.2,.2),"rb")),emptyList(),true)
 private val hash="a".repeat(64)
 @Test fun persistentDeterministicAndPermissions(){
  val c=GlobalCampaignEngine.create(a,hash,"a","古代",1000,123)
  val built=GlobalCampaignEngine.invest(a,c,"ca")
  assertEquals(2,built.cities.getValue("ca").development)
  assertEquals(c.countries.getValue("a").treasury-20,built.countries.getValue("a").treasury)
  assertFails{GlobalCampaignEngine.invest(a,c,"cb")}
  val next=GlobalCampaignEngine.advance(a,built)
  assertEquals(next,GlobalCampaignEngine.advance(a,built))
  assertEquals(1001,next.year);assertNotEquals(c.countries.getValue("b"),next.countries.getValue("b"))
  val restored=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),next))
  GlobalCampaignEngine.verify(a,restored,hash);assertEquals(next,restored)
  assertFails{GlobalCampaignEngine.verify(a,restored,"b".repeat(64))}
 }
}
