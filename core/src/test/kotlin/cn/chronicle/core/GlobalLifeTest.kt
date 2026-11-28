package cn.chronicle.core
import kotlin.test.*
class GlobalLifeTest {
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val a=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","A城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","B城",AtlasPoint(.2,.2),"rb")),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun rolePermissionAndRetirement(){
  var c=GlobalCampaignEngine.create(a,hash,"a","古代",1000,123,false,"商人甲","商人",30)
  assertFails{GlobalCampaignEngine.setTax(c,2)}
  assertFails{GlobalCampaignEngine.invest(a,c,"ca")}
  repeat(3){c=GlobalLifeEngine.action(c,"经商")}
  assertFails{GlobalLifeEngine.action(c,"经商")}
  c=GlobalCampaignEngine.advance(a,c)
  assertEquals(31,c.actor!!.age);assertEquals(0,c.actor!!.yearlyActions)
  c=GlobalLifeEngine.retire(c)
  assertEquals("史料不足",c.lifeRecords.single().title)
  c=GlobalLifeEngine.newPerson(c,"新君","君主",25)
  assertEquals(2,c.actor!!.id)
  assertEquals(17,GlobalCampaignEngine.setTax(c,2).countries.getValue("a").tax)
  GlobalCampaignEngine.verify(a,c,hash)
 }
 @Test fun individualPerksAndLifeArchive(){
  var c=GlobalCampaignEngine.create(a,hash,"a","古代",1000,123,true)
  c=GlobalCampaignEngine.setPerk(c,"FREE_BUILD",false)
  assertEquals(c.countries.getValue("a").treasury-20,GlobalCampaignEngine.invest(a,c,"ca").countries.getValue("a").treasury)
  c=GlobalCampaignEngine.setPerk(c,"LONG_LIFE",true)
  val age=c.actor!!.age
  repeat(5){c=GlobalCampaignEngine.advance(a,c)}
  assertEquals(age,c.actor!!.age)
  c=GlobalLifeEngine.retire(c)
  assertTrue(c.lifeRecords.single().assisted)
  val restored=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),c))
  GlobalCampaignEngine.verify(a,restored,hash);assertEquals(c,restored)
  assertFails{GlobalCampaignEngine.setPerk(GlobalCampaignEngine.create(a,hash,"a","古代",1000,123),"LONG_LIFE",true)}
 }
}
