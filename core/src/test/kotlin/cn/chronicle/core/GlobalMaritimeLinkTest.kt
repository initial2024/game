package cn.chronicle.core
import kotlin.test.*
class GlobalMaritimeLinkTest{
 private fun p(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,0.0))))
 private val a=p(0.0);private val b=p(10.0);private val d=p(11.0)
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(a)),AtlasCountry("b","B",listOf(b,d))),listOf(AtlasRegion("ra","A","a",listOf(a)),AtlasRegion("rb","B","b",listOf(b)),AtlasRegion("rd","D","b",listOf(d))),listOf(AtlasCity("ca","A城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","B城",AtlasPoint(10.2,.2),"rb")),listOf(AtlasWater("w","海域",AtlasPoint(5.0,2.0))),false)
 @Test fun limitedLanding(){
  val c=GlobalCampaignEngine.create(atlas,"a".repeat(64),"a","古代",1000,42)
  val route=GlobalSeaRoute("ca","cb","w")
  val registered=GlobalSeaEngine.register(atlas,c,route)
  val rich=registered.copy(countries=registered.countries+("a" to registered.countries.getValue("a").copy(fleet=20,treasury=5000,stability=100,prosperity=100,population=10000000)))
  assertFails{GlobalWarEngine.declare(atlas,rich,"rb")}
  val win=GlobalCampaignEngine.advance(atlas,GlobalSeaEngine.challenge(atlas,rich,route))
  assertNotNull(win.seaAccess)
  assertFails{GlobalWarEngine.declare(atlas,win,"rd")}
  val landing=GlobalWarEngine.declare(atlas,win,"rb")
  assertNull(landing.seaAccess);assertEquals(route,landing.wars.single().seaRoute)
  GlobalCampaignEngine.verify(atlas,landing,c.mapHash)
  val result=GlobalCampaignEngine.advance(atlas,landing)
  assertEquals("a",GlobalCampaignEngine.owners(atlas,result)["rb"])
  val expired=GlobalCampaignEngine.advance(atlas,win)
  assertNull(expired.seaAccess)
 }
}
