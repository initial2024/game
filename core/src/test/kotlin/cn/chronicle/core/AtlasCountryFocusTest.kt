package cn.chronicle.core
import kotlin.test.*

class AtlasCountryFocusTest{
 private fun square(x:Double,y:Double=0.0)=AtlasPolygon(listOf(listOf(AtlasPoint(x,y),AtlasPoint(x+2,y),AtlasPoint(x+2,y+2),AtlasPoint(x,y+2),AtlasPoint(x,y))))
 private val a=square(10.0);private val b=square(12.0);private val distant=square(100.0)
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(a)),AtlasCountry("b","B",listOf(b,distant))),listOf(AtlasRegion("ra","A","a",listOf(a)),AtlasRegion("rb","B","b",listOf(b)),AtlasRegion("rd","D","b",listOf(distant))),emptyList(),emptyList(),false)
 @Test fun focusFitsSelectedTerritoryAndNearbySpaceOnMobile(){
  val owners=GlobalCampaignEngine.owners(atlas,null)
  val bounds=assertNotNull(AtlasCountryFocus.bounds(atlas,owners,"a"))
  val view=AtlasViewport(390.0,650.0)
  val camera=view.fit(bounds)
  assertTrue(camera.zoom>view.minZoom)
  val center=view.screen(camera,AtlasPoint(11.0,1.0))
  assertEquals(195.0,center.first,.001);assertEquals(325.0,center.second,.001)
  val neighbor=view.screen(camera,AtlasPoint(13.0,1.0))
  assertTrue(neighbor.first in 0.0..390.0)
  val far=view.screen(camera,AtlasPoint(101.0,1.0))
  assertTrue(far.first>390.0)
  assertNull(AtlasCountryFocus.bounds(atlas,owners,"absent"))
  val captured=assertNotNull(AtlasCountryFocus.bounds(atlas,owners+("rb" to "a"),"a"))
  assertTrue(captured.right>bounds.right)
 }
 @Test fun veryDispersedCountriesUseOneVisibleComponent(){
  val west=square(-179.0);val east=square(175.0)
  val world=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(west,east))),listOf(AtlasRegion("w","W","a",listOf(west)),AtlasRegion("e","E","a",listOf(east))),emptyList(),emptyList(),false)
  val bounds=assertNotNull(AtlasCountryFocus.bounds(world,GlobalCampaignEngine.owners(world,null),"a"))
  assertTrue(bounds.right-bounds.left<=2.0)
 }
}
