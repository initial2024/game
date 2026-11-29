package cn.chronicle.core
import kotlin.test.*
class GlobalLocalEconomyTest {
 private val poly=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(poly)),AtlasCountry("b","B",listOf(poly))),listOf(AtlasRegion("ra","甲","a",listOf(poly)),AtlasRegion("rb","乙","a",listOf(poly)),AtlasRegion("rc","丙","b",listOf(poly))),listOf(AtlasCity("ca","甲城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","乙城",AtlasPoint(.2,.2),"rb")),emptyList(),false)
 private val hash="a".repeat(64)
 private fun base()=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
 @Test fun exactPopulationPartitionAtMaximumAndAfterCapture(){
  val c=base().copy(countries=base().countries.mapValues{(_,n)->n.copy(population=100000000000L)})
  val n=GlobalLocalEconomy.census(atlas,c)
  assertEquals(c.countries.values.sumOf{it.population},n.regions.values.sum()+n.unallocated.values.sum())
  assertEquals(c.countries.getValue("a").population,n.regions.getValue("ra")+n.regions.getValue("rb"))
  assertTrue(n.cities.getValue("ca")<n.regions.getValue("ra"))
  val captured=c.copy(warOwners=mapOf("ra" to "b"))
  val after=GlobalLocalEconomy.census(atlas,captured)
  assertEquals(captured.countries.getValue("a").population,after.regions.getValue("rb"))
  assertEquals(captured.countries.getValue("b").population,after.regions.getValue("ra")+after.regions.getValue("rc"))
 }
 @Test fun prosperityAndPopulationWeightsDivergeAndPersist(){
  val c=base().copy(cities=mapOf("ca" to GlobalCityState(8),"cb" to GlobalCityState(2)),annualContested=setOf("rb"))
  val n=GlobalLocalEconomy.evolve(atlas,c,c.copy(year=1001,annualContested=emptySet()))
  assertTrue(n.cityTrends.getValue("ca").prosperity>n.cityTrends.getValue("cb").prosperity)
  assertTrue(n.regionTrends.getValue("ra").weight>n.regionTrends.getValue("rb").weight)
  assertEquals(8L,GlobalLocalEconomy.cityIncome(c,"ca","ra"))
  assertEquals(1L,GlobalLocalEconomy.cityIncome(c,"cb","rb"))
  GlobalCampaignEngine.verify(atlas,n,hash)
  assertEquals(n,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),n)))
  assertFails{GlobalLocalEconomy.verify(atlas,n.copy(cityTrends=mapOf("bad" to GlobalLocalTrend())))}
 }
 @Test fun hugeWeightProductsNeverOverflow(){
  val weights=mapOf("a" to 3000000000L,"b" to 1000000000L,"c" to 1L)
  val result=GlobalLocalEconomy.distribute(100000000000L,weights)
  assertEquals(100000000000L,result.values.sum())
  assertTrue(result.values.all{it>=0})
  assertTrue(result.getValue("a")>result.getValue("b"))
  assertEquals(result,GlobalLocalEconomy.distribute(100000000000L,weights.toList().reversed().toMap()))
 }

}
