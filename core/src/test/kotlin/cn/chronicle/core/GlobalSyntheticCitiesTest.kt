package cn.chronicle.core
import kotlin.test.*

class GlobalSyntheticCitiesTest {
 private val hash="a".repeat(64)
 private fun ring(x:Double,y:Double,w:Double)=listOf(AtlasPoint(x,y),AtlasPoint(x+w,y),AtlasPoint(x+w,y+w),AtlasPoint(x,y+w),AtlasPoint(x,y))
 private val a=AtlasPolygon(listOf(ring(0.0,0.0,4.0),ring(1.0,1.0,2.0)))
 private val b=AtlasPolygon(listOf(ring(5.0,0.0,2.0)))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","甲",listOf(a)),AtlasCountry("b","乙",listOf(b))),listOf(AtlasRegion("ra","甲","a",listOf(a)),AtlasRegion("rb","乙","b",listOf(b))),emptyList(),emptyList(),false)
 @Test fun deterministicInteriorCitiesKeepAllGeometry(){
  val n=GlobalSyntheticCities.enrich(atlas,hash)
  assertEquals(atlas,n.copy(cities=emptyList()))
  assertEquals(2,n.cities.size)
  assertEquals(n,GlobalSyntheticCities.enrich(atlas,hash))
  assertEquals(n,GlobalSyntheticCities.enrich(n,hash))
  assertEquals(n.cities,GlobalSyntheticCities.enrich(atlas.copy(regions=atlas.regions.reversed()),hash).cities)
  for(city in n.cities){
   val r=atlas.regions.first{it.id==city.regionId}
   assertTrue(r.polygons.any{GlobalAtlasImport.IndexedPolygon(r.id,it).contains(city.point)})
   assertTrue(GlobalSyntheticCities.generated(city.id))
  }
  val withSource=atlas.copy(cities=listOf(AtlasCity("original","原城",AtlasPoint(.5,.5),"ra")))
  assertEquals(withSource,GlobalSyntheticCities.enrich(withSource,hash))
 }
 @Test fun legacyCampaignMigrationPreservesStateAndRejectsUnknownCityKeys(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",-200,42)
  val n=GlobalSyntheticCities.enrich(atlas,hash)
  val restored=GlobalSyntheticCities.migrate(atlas,n,c,hash)
  assertEquals(c,restored.copy(cities=c.cities,notes=c.notes))
  GlobalCampaignEngine.verify(n,restored,hash)
  assertEquals(restored,GlobalSyntheticCities.migrate(atlas,n,restored,hash))
  assertFails{GlobalSyntheticCities.migrate(atlas,n,c.copy(cities=mapOf("unknown" to GlobalCityState())),hash)}
 }
 @Test fun ambiguousOrOverlappingRegionsAreSkipped(){
  val overlap=atlas.copy(regions=listOf(AtlasRegion("ra","甲","a",listOf(a)),AtlasRegion("rb","乙","b",listOf(a))))
  assertTrue(GlobalSyntheticCities.enrich(overlap,hash).cities.isEmpty())
 }
}
