package cn.chronicle.core
import kotlin.test.*

class GlobalRegionalEconomyTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0),square(2.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0))),AtlasRegion("rc","C","b",listOf(square(2.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun npcInvestmentUsesRealBudgetAndSkipsContestedRegions(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries.mapValues{(_,n)->n.copy(treasury=500,stability=80)})
  assertEquals(c,GlobalRegionalEconomy.advanceNpc(atlas,c))
  c=c.copy(autonomousWorld=true)
  val next=GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb"))
  assertEquals(mapOf("rc" to 1),next.regionalDevelopment)
  assertEquals(485L,next.countries.getValue("b").treasury)
  assertEquals(c.countries.getValue("a"),next.countries.getValue("a"))
  assertEquals(next,GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb")))
  assertEquals(c,GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb","rc")))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun npcCanDevelopFromLocalReserveWithoutCreatingMoney(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42).copy(autonomousWorld=true,regionalFunds=mapOf("rb" to GlobalRegionalFund(30),"rc" to GlobalRegionalFund(30)))
  val next=GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rc"))
  assertEquals(mapOf("rb" to 1),next.regionalDevelopment)
  assertEquals(15L,GlobalRegionalFinance.balance(next,"rb"))
  assertEquals(30L,GlobalRegionalFinance.balance(next,"rc"))
  assertEquals(c.countries,next.countries)
  assertEquals(c,GlobalRegionalEconomy.advanceNpc(atlas,c,setOf("rb","rc")))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun investmentAndAnnualIncomeFollowCurrentOwner(){
  var c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  c=c.copy(countries=c.countries+("a" to c.countries.getValue("a").copy(treasury=5000)))
  val p=GlobalRegionalEconomy.profile(c.seed,"ra")
  assertEquals(p,GlobalRegionalEconomy.profile(c.seed,"ra"))
  assertFails{GlobalRegionalEconomy.invest(atlas,c,"rb")}
  val invested=GlobalRegionalEconomy.invest(atlas,c,"ra")
  assertEquals(c.countries.getValue("a").treasury-15,invested.countries.getValue("a").treasury)
  val income=GlobalRegionalEconomy.net(p,1,false)
  assertEquals(income,GlobalRegionalEconomy.income(invested,GlobalCampaignEngine.owners(atlas,invested))["a"])
  val captured=invested.copy(warOwners=mapOf("ra" to "b"))
  assertEquals(income,GlobalRegionalEconomy.income(captured,GlobalCampaignEngine.owners(atlas,captured))["b"])
  val normal=GlobalCampaignEngine.advance(atlas,c)
  val developed=GlobalCampaignEngine.advance(atlas,invested)
  assertEquals(normal.countries.getValue("a").treasury-15+income-income/2,developed.countries.getValue("a").treasury)
  assertEquals(income/2,GlobalRegionalFinance.balance(developed,"ra"))
  assertEquals(income,developed.regionalFunds.getValue("ra").retained+developed.regionalFunds.getValue("ra").remitted)
  val blocked=invested.copy(wars=listOf(GlobalWar("b","a","ra",1000)))
  assertTrue(GlobalRegionalEconomy.income(blocked,GlobalCampaignEngine.owners(atlas,blocked)).getValue("a")<income)
  GlobalCampaignEngine.verify(atlas,developed,hash)
 }
 @Test fun independentRegionalAccountsConserveTransfersAndPayLocalDevelopment(){
  val c=GlobalCampaignEngine.create(atlas,hash,"b","古代",1000,42)
  val before=c.countries.getValue("b").treasury
  val granted=GlobalRegionalFinance.transfer(atlas,c,"rb",60,true)
  assertEquals(before-60,granted.countries.getValue("b").treasury)
  assertEquals(60L,GlobalRegionalFinance.balance(granted,"rb"))
  assertEquals(0L,GlobalRegionalFinance.balance(granted,"rc"))
  val built=GlobalRegionalEconomy.invest(atlas,granted,"rb",local=true)
  assertEquals(45L,GlobalRegionalFinance.balance(built,"rb"))
  assertEquals(before-60,built.countries.getValue("b").treasury)
  val remitted=GlobalRegionalFinance.transfer(atlas,built,"rb",20,false)
  assertEquals(25L,GlobalRegionalFinance.balance(remitted,"rb"))
  assertEquals(before-40,remitted.countries.getValue("b").treasury)
  assertFails{GlobalRegionalFinance.transfer(atlas,remitted,"ra",1,true)}
  assertFails{GlobalRegionalFinance.transfer(atlas,remitted,"rb",26,false)}
  assertFails{GlobalRegionalFinance.transfer(atlas,remitted,"rb",0,true)}
  val captured=remitted.copy(warOwners=mapOf("rb" to "a"))
  assertEquals(25L,GlobalRegionalFinance.totalByOwner(captured,GlobalCampaignEngine.owners(atlas,captured))["a"])
  assertFails{GlobalRegionalFinance.transfer(atlas,captured,"rb",1,false)}
  assertEquals(26L,GlobalRegionalFinance.balance(GlobalRegionalFinance.transfer(atlas,remitted.copy(annualContested=setOf("rb")),"rb",1,true),"rb"))
  assertFails{GlobalRegionalFinance.transfer(atlas,remitted.copy(wars=listOf(GlobalWar("a","b","rb",1000))),"rb",1,true)}
  GlobalCampaignEngine.verify(atlas,remitted,hash)
  val encoded=SaveJson.encodeToString(GlobalCampaign.serializer(),remitted)
  assertEquals(remitted,SaveJson.decodeFromString(GlobalCampaign.serializer(),encoded))
 }
 @Test fun annualFiscalSplitRespectsWarAndAccountCap(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42).copy(regionalDevelopment=mapOf("ra" to 5),regionalFunds=mapOf("ra" to GlobalRegionalFund(GlobalRegionalFinance.limit-1)))
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val net=GlobalRegionalEconomy.net(GlobalRegionalEconomy.profile(c.seed,"ra"),5,false)
  val settled=GlobalRegionalFinance.settle(c,owners)
  assertEquals(GlobalRegionalFinance.limit,settled.funds.getValue("ra").balance)
  assertEquals(net-1,settled.centralIncome.getValue("a"))
  val war=c.copy(regionalFunds=emptyMap(),annualContested=setOf("ra"))
  val reduced=GlobalRegionalFinance.settle(war,owners)
  val wartime=GlobalRegionalEconomy.net(GlobalRegionalEconomy.profile(c.seed,"ra"),5,true)
  assertEquals(wartime,reduced.centralIncome.getValue("a")+reduced.funds.getValue("ra").retained)
  assertTrue(wartime<net)
  assertFails{GlobalRegionalFinance.verify(atlas,c.copy(regionalFunds=mapOf("missing" to GlobalRegionalFund(1))))}
  assertFails{GlobalRegionalFinance.verify(atlas,c.copy(regionalFunds=mapOf("ra" to GlobalRegionalFund(-1))))}
 }
 @Test fun regionalEstimatesPartitionCurrentOwnerPopulation(){
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42).copy(regionalDevelopment=mapOf("rb" to 3))
  val b=GlobalRegionalEconomy.localEstimate(atlas,c,"rb")
  val d=GlobalRegionalEconomy.localEstimate(atlas,c,"rc")
  assertEquals(c.countries.getValue("b").population,b.population+d.population)
  assertTrue(b.population>d.population)
  assertTrue(b.population<c.countries.getValue("b").population)
  val captured=c.copy(warOwners=mapOf("rb" to "a"))
  assertEquals(captured.countries.getValue("b").population,GlobalRegionalEconomy.localEstimate(atlas,captured,"rc").population)
 }

}
