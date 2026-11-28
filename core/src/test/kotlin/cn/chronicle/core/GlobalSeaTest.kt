package cn.chronicle.core
import kotlin.test.*
class GlobalSeaTest{
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","A城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","B城",AtlasPoint(.2,.2),"rb")),listOf(AtlasWater("w","架空海域",AtlasPoint(2.0,2.0))),true)
 @Test fun routesAndSeaConflict(){
  val c=GlobalCampaignEngine.create(atlas,"a".repeat(64),"a","古代",1000,42)
  val route=GlobalSeaRoute("ca","cb","w")
  assertFails{GlobalSeaEngine.register(atlas,c,route.copy(water="invalid"))}
  val registered=GlobalSeaEngine.register(atlas,c,route)
  assertFails{GlobalSeaEngine.challenge(atlas,registered,route)}
  val built=GlobalSeaEngine.build(registered)
  val war=GlobalSeaEngine.challenge(atlas,built,route)
  assertEquals(1,war.countries.getValue("a").fleet)
  assertNotNull(war.seaConflict)
  val next=GlobalCampaignEngine.advance(atlas,war)
  assertNull(next.seaConflict);assertEquals(GlobalCampaignEngine.owners(atlas,c),GlobalCampaignEngine.owners(atlas,next))
  GlobalCampaignEngine.verify(atlas,next,c.mapHash)
  assertEquals(next,GlobalCampaignEngine.advance(atlas,war))
 }
 @Test fun modelBudget(){
  val mib=1048576L
  assertEquals(ModelCatalog.builtIn[2],ModelCatalog.recommend(4000*mib,8000*mib,8,true).model)
  assertEquals(ModelCatalog.builtIn[0],ModelCatalog.recommend(2400*mib,8000*mib,8,true).model)
  assertNull(ModelCatalog.recommend(800*mib,8000*mib,8,true).model)
 }
}
