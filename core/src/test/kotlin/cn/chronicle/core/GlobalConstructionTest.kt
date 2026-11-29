package cn.chronicle.core
import kotlin.test.*
class GlobalConstructionTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0))),AtlasCountry("b","B",listOf(square(1.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","b",listOf(square(1.0)))),listOf(AtlasCity("ca","城A",AtlasPoint(.5,.5),"ra")),emptyList(),false)
 private val hash="a".repeat(64)
 private fun campaign()=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
 @Test fun batchUsesOneBudgetAndPersists(){
  val c=campaign();val keys=setOf("city:ca","region:ra")
  val n=GlobalConstruction.build(atlas,c,keys,"FARM")
  assertEquals(c.countries.getValue("a").treasury-24,n.countries.getValue("a").treasury)
  assertEquals(1,GlobalConstruction.level(n,"city:ca","FARM"));assertEquals(1,GlobalConstruction.level(n,"region:ra","FARM"))
  assertEquals(4L,GlobalConstruction.income(atlas,n,GlobalCampaignEngine.owners(atlas,n))["a"])
  assertFails{GlobalConstruction.build(atlas,c,keys+"region:rb","FARM")}
  assertEquals(1,GlobalConstruction.level(GlobalConstruction.build(atlas,c.copy(annualContested=setOf("ra")),keys,"FARM"),"region:ra","FARM"))
  assertFails{GlobalConstruction.build(atlas,c.copy(wars=listOf(GlobalWar("b","a","ra",1000))),keys,"FARM")}
  assertFails{GlobalConstruction.build(atlas,c,keys,"FARM",true)}
  val granted=GlobalRegionalFinance.transfer(atlas,c,"ra",24,true)
  val local=GlobalConstruction.build(atlas,granted,keys,"FARM",true)
  assertEquals(0L,GlobalRegionalFinance.balance(local,"ra"));assertEquals(granted.countries,local.countries)
  GlobalCampaignEngine.verify(atlas,n,hash)
  assertEquals(n,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),n)))
 }
 @Test fun appointmentsAreValidatedAndSaved(){
  val c=campaign();val t=GlobalConstruction.targets(atlas).first{it.key=="city:ca"}
  val p=GlobalAppointments.candidates(c,t).first{it.ability>=50}
  val n=GlobalAppointments.appoint(atlas,c,t.key,p)
  assertEquals(p,n.appointees[t.key]);assertEquals(c.countries.getValue("a").treasury-10,n.countries.getValue("a").treasury)
  assertFails{GlobalAppointments.appoint(atlas,n,t.key,p)}
  assertFails{GlobalAppointments.appoint(atlas,c,t.key,p.copy(ability=100))}
  GlobalCampaignEngine.verify(atlas,n,hash)
  assertEquals(n,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),n)))
 }
 @Test fun experimentalMoeNotExposedOnStable(){
  val spec=ModelCatalog.moeCandidate;spec.verify()
  assertTrue(spec in ModelCatalog.available(true));assertFalse(spec in ModelCatalog.available(false))
 }
 @Test fun officialBonusIsLocalBoundedAndFollowsOwnership(){
  val c=campaign()
  val p=GlobalAppointee("a",1,"测试官",40,95,95,1000)
  val built=c.copy(construction=mapOf("region:ra" to mapOf("WORKSHOP" to 5)),appointees=mapOf("region:ra" to p))
  assertEquals(22,GlobalAppointments.managementPercent(p))
  assertEquals(24L,GlobalConstruction.income(atlas,built,GlobalCampaignEngine.owners(atlas,built))["a"])
  val captured=built.copy(warOwners=mapOf("ra" to "b"))
  assertEquals(20L,GlobalConstruction.income(atlas,captured,GlobalCampaignEngine.owners(atlas,captured))["b"])
  assertTrue(GlobalAppointments.prune(atlas,captured).appointees.isEmpty())
  assertEquals(0L,GlobalAppointments.managementBonus(built,"region:ra","a",0))
 }

}
