package cn.chronicle.core
import kotlin.test.*
class GlobalCivicTest{
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","甲城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","乙城",AtlasPoint(.2,.2),"rb")),emptyList(),true)
 private val hash="a".repeat(64)
 private fun base()=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
 @Test fun appointmentAndVisit(){
  val c=base()
  assertEquals(c,GlobalCivicEngine.advance(atlas,c))
  val enabled=GlobalCivicEngine.enable(c)
  val appointed=GlobalCivicEngine.appoint(enabled,"财政","甲官")
  assertFails{GlobalCivicEngine.appoint(appointed,"财政","乙官")}
  assertFails{GlobalCivicEngine.remove(appointed,"财政")}
  assertFails{GlobalCivicEngine.visit(atlas,appointed,"cb")}
  val visited=GlobalCivicEngine.visit(atlas,appointed,"ca")
  assertEquals(2,visited.actor!!.reputation)
  assertEquals(c.actor!!.wealth-3,visited.actor!!.wealth)
  assertFails{GlobalCivicEngine.visit(atlas,visited,"ca")}
  assertTrue(visited.localOffices.isEmpty())
  val next=GlobalCampaignEngine.advance(atlas,visited)
  assertEquals(62,next.civic!!.ministers.getValue("财政").loyalty)
  val removed=GlobalCivicEngine.remove(next,"财政")
  assertTrue(removed.civic!!.ministers.isEmpty())
  GlobalCampaignEngine.verify(atlas,removed,hash)
  assertEquals(removed,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),removed)))
 }
 @Test fun eventDecisionOnce(){
  val c=GlobalCivicEngine.enable(base())
  val pending=c.copy(civic=c.civic!!.copy(pending=GlobalCivicEvent("ca","歉收",c.year)))
  val solved=GlobalCivicEngine.respond(atlas,pending,true)
  assertEquals(c.countries.getValue("a").treasury-20,solved.countries.getValue("a").treasury)
  assertEquals(62,solved.countries.getValue("a").stability)
  assertNull(solved.civic!!.pending)
  assertFails{GlobalCivicEngine.respond(atlas,solved,true)}
  val ignored=GlobalCivicEngine.respond(atlas,pending,false)
  assertEquals(57,ignored.countries.getValue("a").stability)
 }
}
