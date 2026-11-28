package cn.chronicle.core
import kotlin.test.*
class GlobalPowerFantasyTest {
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","A城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","B城",AtlasPoint(.2,.2),"rb")),emptyList(),false)
 private val hash="a".repeat(64)
 private fun start(power:Boolean)=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,123,power)
 @Test fun normalModeRejectsCheats(){
  val n=start(false)
  assertFails{GlobalCampaignEngine.powerUp(n,"TREASURY")}
  assertFails{GlobalCampaignEngine.maxCities(atlas,n)}
  assertFails{GlobalCampaignEngine.maxRelation(n,"b")}
  assertFails{GlobalCampaignEngine.annexRegion(atlas,n,"rb")}
  assertFails{GlobalCampaignEngine.verify(atlas,n.copy(regionOwners=mapOf("rb" to "a")),hash)}
 }
 @Test fun annexUpdatesCityAuthorityAndPersists(){
  val original=start(true)
  assertFails{GlobalCampaignEngine.invest(atlas,original,"cb")}
  val moved=GlobalCampaignEngine.annexRegion(atlas,original,"rb")
  assertEquals("a",GlobalCampaignEngine.owners(atlas,moved)["rb"])
  val built=GlobalCampaignEngine.invest(atlas,moved,"cb")
  assertEquals(original.countries.getValue("a").treasury,built.countries.getValue("a").treasury)
  val maxed=GlobalCampaignEngine.maxCities(atlas,built)
  assertEquals(10,maxed.cities.getValue("ca").development);assertEquals(10,maxed.cities.getValue("cb").development)
  val rich=GlobalCampaignEngine.powerUp(maxed,"TREASURY")
  val restored=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),rich))
  GlobalCampaignEngine.verify(atlas,restored,hash);assertEquals(rich,restored)
  assertEquals(100000000000L,restored.countries.getValue("a").treasury)
 }
}
