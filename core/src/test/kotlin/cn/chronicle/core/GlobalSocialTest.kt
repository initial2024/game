package cn.chronicle.core
import kotlin.test.*
class GlobalSocialTest{
 private val p=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(p)),AtlasCountry("b","B",listOf(p))),listOf(AtlasRegion("ra","A","a",listOf(p)),AtlasRegion("rb","B","b",listOf(p))),listOf(AtlasCity("ca","甲城",AtlasPoint(.2,.2),"ra"),AtlasCity("cb","乙城",AtlasPoint(.2,.2),"rb")),emptyList(),true)
 private val hash="a".repeat(64)
 private fun base(power:Boolean=false)=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42,power)
 @Test fun socialLimits(){
  val c=base()
  val met=GlobalSocialEngine.meet(c,"甲友","学者")
  assertFails{GlobalSocialEngine.meet(met,"甲友","学者")}
  assertFails{GlobalSocialEngine.converse(met,1)}
  val next=GlobalCampaignEngine.advance(atlas,met)
  val conversed=GlobalSocialEngine.converse(next,1)
  assertEquals(28,conversed.social.contacts.single().affinity)
  assertEquals(36,conversed.actor!!.ability)
  assertFails{GlobalSocialEngine.converse(conversed,1)}
  assertFails{GlobalSocialEngine.visit(atlas,conversed,"cb")}
  val visited=GlobalSocialEngine.visit(atlas,conversed,"ca")
  assertNotNull(visited.social.encounter)
  assertFails{GlobalSocialEngine.visit(atlas,visited,"ca")}
  val result=GlobalSocialEngine.respond(atlas,visited,true)
  assertEquals(visited.actor!!.wealth-4,result.actor!!.wealth)
  assertNull(result.social.encounter)
  assertTrue(result.localOffices.isEmpty())
  assertFails{GlobalSocialEngine.respond(atlas,result,true)}
  val retired=GlobalLifeEngine.retire(visited)
  assertNull(retired.social.encounter)
  GlobalCampaignEngine.verify(atlas,retired,hash)
 }
 @Test fun powerIsolation(){
  assertFails{GlobalLifeEngine.power(base(),"PERSON_BOOST")}
  val c=base(true)
  val boosted=GlobalLifeEngine.power(c,"PERSON_BOOST")
  assertEquals(100,boosted.actor!!.ability)
  assertEquals(c.countries,boosted.countries)
  val rich=GlobalLifeEngine.power(boosted,"PERSON_WEALTH")
  assertEquals(1000000L,rich.actor!!.wealth)
  assertFails{GlobalLifeEngine.power(GlobalCampaignEngine.setPerk(rich,"PERSON_WEALTH",false),"PERSON_WEALTH")}
  GlobalCampaignEngine.verify(atlas,rich,hash)
 }
 @Test fun autonomousEncountersAreDeterministicFreeAndPersisted(){
  val c=base().copy(autonomousWorld=true)
  val next=GlobalCampaignEngine.advanceMonth(atlas,c)
  assertEquals(1,next.social.contacts.size);assertEquals(c.actor,next.actor)
  assertEquals(c.countries.getValue(c.home),next.countries.getValue(c.home))
  assertEquals(next,GlobalCampaignEngine.advanceMonth(atlas,c))
  assertEquals(next,GlobalSocialEngine.advanceEncounters(next))
  assertEquals(next.social,GlobalSocialEngine.advanceEncounters(next.copy(month=6)).social)
  assertTrue(GlobalCampaignEngine.advanceMonth(atlas,c.copy(autonomousWorld=false)).social.contacts.isEmpty())
  val contact=next.social.contacts.single();assertEquals(c.actor!!.id,contact.person);assertTrue(contact.profession in GlobalSocialEngine.professions)
  assertNotEquals(c.actor!!.name,contact.name)
  GlobalCampaignEngine.verify(atlas,next,hash)
  assertEquals(next,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),next)))
 }

}
