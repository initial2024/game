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
 @Test fun fifthAnnualTributeIsPaidBeforeExpiration(){
  var p=GlobalProtectionEngine.sign(atlas,game(),"b",true)
  val initial=p.countries.values.sumOf{it.treasury}
  repeat(5){
   val closing=p.year
   p=GlobalProtectionEngine.expire(GlobalProtectionEngine.settle(p.copy(year=closing+1,month=0),closingYear=closing))
   assertEquals(initial,p.countries.values.sumOf{it.treasury})
   assertEquals(1000L+5L*(it+1),p.countries.getValue("a").treasury)
   assertEquals(1000L-5L*(it+1),p.countries.getValue("b").treasury)
   GlobalCampaignEngine.verify(atlas,p,hash)
  }
  assertTrue(p.protectorates.isEmpty())
  assertEquals(p,GlobalProtectionEngine.settle(p.copy(year=1006),closingYear=1005).copy(year=1005))
 }
 @Test fun yearBoundaryPaysOnceAndRemovesExpiredPact(){
  val p=GlobalProtectionEngine.sign(atlas,game(),"b",true).copy(year=1004)
  val control=GlobalCampaignEngine.advance(atlas,p.copy(protectorates=emptyList()))
  val next=GlobalCampaignEngine.advance(atlas,p)
  assertEquals(1005,next.year)
  assertTrue(next.protectorates.isEmpty())
  assertEquals(control.countries.getValue("a").treasury+5L,next.countries.getValue("a").treasury)
  assertEquals(control.countries.getValue("b").treasury-5L,next.countries.getValue("b").treasury)
  assertEquals(control.countries.values.sumOf{it.treasury},next.countries.values.sumOf{it.treasury})
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun defenseGrantPrecedesPendingWarResolutionAndIsNotMultiplied(){
  val p=GlobalProtectionEngine.sign(atlas,game(),"b",true).copy(year=1004)
  val defending=p.copy(wars=listOf(GlobalWar("c","b","rc",1004)))
  val paid=GlobalProtectionEngine.settle(defending.copy(year=1005),closingYear=1004)
  assertEquals(995L,paid.countries.getValue("a").treasury)
  assertEquals(1005L,paid.countries.getValue("b").treasury)
  assertEquals(3000L,paid.countries.values.sumOf{it.treasury})
  val twice=GlobalProtectionEngine.settle(defending.copy(year=1005,wars=defending.wars+defending.wars),closingYear=1004)
  assertEquals(paid.countries,twice.countries)
  val offensive=GlobalProtectionEngine.settle(p.copy(year=1005,wars=listOf(GlobalWar("b","c","rd",1004))),closingYear=1004)
  assertEquals(1005L,offensive.countries.getValue("a").treasury)
  assertEquals(995L,offensive.countries.getValue("b").treasury)
  val poor=defending.copy(year=1005,countries=defending.countries+("a" to defending.countries.getValue("a").copy(treasury=45)))
  val reserved=GlobalProtectionEngine.settle(poor,closingYear=1004)
  assertEquals(50L,reserved.countries.getValue("a").treasury)
  assertEquals(995L,reserved.countries.getValue("b").treasury)
 }

 @Test fun endedDefensiveConflictQualifiesOnceAndSurvivesSave(){
  val pact=GlobalProtectionEngine.sign(atlas,game(),"b",true)
  val observed=GlobalConflictYear.remember(pact.copy(wars=listOf(GlobalWar("c","b","rc",1000))))
  assertEquals(pact.protectorates,observed.annualDefenseClaims)
  val ended=observed.copy(wars=emptyList())
  val restored=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),ended))
  assertEquals(ended,restored)
  GlobalCampaignEngine.verify(atlas,restored,hash)
  val paid=GlobalProtectionEngine.settle(restored.copy(year=1001),closingYear=1000)
  assertEquals(995L,paid.countries.getValue("a").treasury)
  assertEquals(1005L,paid.countries.getValue("b").treasury)
  assertTrue(paid.annualDefenseClaims.isEmpty())
  val next=GlobalProtectionEngine.settle(paid.copy(year=1002),closingYear=1001)
  assertEquals(1000L,next.countries.getValue("a").treasury)
  assertEquals(1000L,next.countries.getValue("b").treasury)
 }
 @Test fun offensiveWarAndNewPactDoNotInheritDefenseClaim(){
  val pact=GlobalProtectionEngine.sign(atlas,game(),"b",true)
  val offensive=GlobalConflictYear.remember(pact.copy(wars=listOf(GlobalWar("b","c","rd",1000))))
  assertTrue(offensive.annualDefenseClaims.isEmpty())
  val defense=GlobalConflictYear.remember(pact.copy(wars=listOf(GlobalWar("c","b","rc",1000)))).copy(wars=emptyList())
  val released=GlobalProtectionEngine.leave(defense,"b")
  assertTrue(released.annualDefenseClaims.isEmpty())
  val signedAgain=GlobalProtectionEngine.sign(atlas,released,"b",true)
  assertTrue(signedAgain.annualDefenseClaims.isEmpty())
  assertEquals(1005L,GlobalProtectionEngine.settle(signedAgain).countries.getValue("a").treasury)
 }
 @Test fun defenseLedgerRejectsUnrelatedOrDuplicatePacts(){
  val pact=GlobalProtectionEngine.sign(atlas,game(),"b",true)
  assertFailsWith<IllegalArgumentException>{GlobalProtectionEngine.verify(pact.copy(annualDefenseClaims=listOf(GlobalProtectorate("a","c",1005))))}
  assertFailsWith<IllegalArgumentException>{GlobalProtectionEngine.verify(pact.copy(annualDefenseClaims=pact.protectorates+pact.protectorates))}
  val oldJson=kotlinx.serialization.json.JsonObject((SaveJson.parseToJsonElement(SaveJson.encodeToString(GlobalCampaign.serializer(),pact)) as kotlinx.serialization.json.JsonObject).filterKeys{it!="annualDefenseClaims"}).toString()
  assertTrue(SaveJson.decodeFromString(GlobalCampaign.serializer(),oldJson).annualDefenseClaims.isEmpty())
 }

 @Test fun unifiedRulesAreExplicitAndPreserveExistingCampaignState(){
  val c=game()
  val full=GlobalScenarioRules().apply(atlas,c)
  assertTrue(full.autonomousWorld&&full.stateSuccession&&full.continuousWars&&full.livingEconomy&&full.historicalEvents)
  assertEquals(c.countries,full.countries)
  assertEquals(c.actor,full.actor)
  val simple=GlobalScenarioRules(false,false,false,false,false).apply(atlas,full)
  assertEquals(GlobalScenarioRules.from(c),GlobalScenarioRules.from(simple))
  assertEquals(full,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),full)))
  GlobalCampaignEngine.verify(atlas,full,hash)
 }

}
