package cn.chronicle.core
import kotlin.test.*

class GlobalProtectionEconomyTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0),square(1.0))),AtlasCountry("b","B",listOf(square(2.0))),AtlasCountry("c","C",listOf(square(3.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","a",listOf(square(1.0))),AtlasRegion("rc","C","b",listOf(square(2.0))),AtlasRegion("rd","D","c",listOf(square(3.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(diplomacy=mapOf("b" to 85),countries=c.countries.mapValues{(id,n)->n.copy(population=1000000,treasury=1000,stability=if(id=="a")90 else 30,prosperity=if(id=="a")90 else 30)})
 }
 @Test fun protectorateTransferAndMutualWarLock(){
  val c=game();val p=GlobalProtectionEngine.sign(atlas,c,"b",true)
  assertNotNull(GlobalProtectionEngine.attackProblem(p,"a","b"))
  assertNotNull(GlobalProtectionEngine.attackProblem(p,"b","a"))
  assertNotNull(GlobalProtectionEngine.problem(atlas,p,"b","c"))
  val settled=GlobalProtectionEngine.settle(p)
  assertEquals(1005L,settled.countries.getValue("a").treasury)
  assertEquals(995L,settled.countries.getValue("b").treasury)
  assertEquals(c.countries.values.sumOf{it.treasury},settled.countries.values.sumOf{it.treasury})
  assertTrue(GlobalProtectionEngine.leave(settled,"b").protectorates.isEmpty())
  assertTrue(GlobalProtectionEngine.expire(p.copy(year=1005)).protectorates.isEmpty())
  GlobalCampaignEngine.verify(atlas,settled,hash)
 }
 @Test fun expandedEconomyConservesPopulationAndTreasury(){
  val c=game().copy(livingEconomy=true)
  val next=GlobalLivingEconomy.advance(atlas,c)
  assertEquals(c.countries.values.sumOf{it.population},next.countries.values.sumOf{it.population})
  assertEquals(c.countries.values.sumOf{it.treasury},next.countries.values.sumOf{it.treasury})
  assertEquals(setOf("a","b","c"),next.market.keys)
  assertTrue(next.migrationHistory.any{it.from=="b"&&it.to=="a"})
  assertEquals(next,GlobalLivingEconomy.advance(atlas,c))
  GlobalCampaignEngine.verify(atlas,next,hash)
  assertEquals(next,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),next)))
 }
 @Test fun conflictBlocksMigrationAndDisabledEconomyDoesNothing(){
  val c=game().copy(livingEconomy=true)
  val next=GlobalLivingEconomy.advance(atlas,c,setOf("a" to "b","b" to "c"))
  assertTrue(next.migrationHistory.isEmpty())
  assertEquals(c.countries,next.countries)
  assertEquals(c.copy(livingEconomy=false),GlobalLivingEconomy.advance(atlas,c.copy(livingEconomy=false)))
 }
}
