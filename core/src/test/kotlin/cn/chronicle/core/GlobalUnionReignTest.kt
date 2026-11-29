package cn.chronicle.core
import kotlin.test.*

class GlobalUnionReignTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(square(0.0),square(1.0),square(2.0))),AtlasCountry("b","B",listOf(square(3.0)))),listOf(AtlasRegion("ra","A","a",listOf(square(0.0))),AtlasRegion("rb","B","a",listOf(square(1.0))),AtlasRegion("rc","C","a",listOf(square(2.0))),AtlasRegion("rd","D","b",listOf(square(3.0)))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 private fun game():GlobalCampaign{
  val c=GlobalCampaignEngine.create(atlas,hash,"a","古代",1000,42)
  return c.copy(stateSuccession=true,countries=c.countries.mapValues{(_,n)->n.copy(treasury=1000,population=1000000)})
 }
 @Test fun contiguousMultiRegionStateAndPeacefulUnion(){
  val c=game()
  assertNotNull(GlobalIndependenceEngine.groupProblem(atlas,c,"ra",setOf("ra","rc")))
  assertNotNull(GlobalIndependenceEngine.groupProblem(atlas,c,"ra",setOf("ra","rb","rc")))
  val created=GlobalIndependenceEngine.releaseGroup(atlas,c,"rb",setOf("rb","rc"))
  val id=created.dynamicCountries.keys.single()
  assertEquals(setOf("rb","rc"),created.dynamicCountries.getValue(id).foundingRegions)
  assertEquals(2,GlobalCountryOverview.summarize(atlas,created).first{it.id==id}.originalRegions)
  assertEquals(c.countries.values.sumOf{it.population},created.countries.values.sumOf{it.population})
  assertEquals(c.countries.values.sumOf{it.treasury},created.countries.values.sumOf{it.treasury})
  assertNotNull(GlobalReunificationEngine.problem(atlas,created,id))
  val eligible=GlobalAllianceEngine.sign(created.copy(diplomacy=mapOf(id to 95)),id)
  val merged=GlobalReunificationEngine.merge(atlas,eligible,id)
  assertEquals(setOf(id),merged.fallenStates)
  assertEquals(setOf("rb","rc"),merged.reunifications.single().regions)
  assertEquals(eligible.countries.values.sumOf{it.population},merged.countries.values.sumOf{it.population})
  assertEquals(eligible.countries.values.sumOf{it.treasury},merged.countries.values.sumOf{it.treasury})
  assertEquals("a",GlobalCampaignEngine.owners(atlas,merged)["rc"])
  GlobalCampaignEngine.verify(atlas,merged,hash)
  val restored=GlobalStateSuccession.restore(atlas,merged,"rc")
  assertEquals(id,GlobalCampaignEngine.owners(atlas,restored)["rc"])
  GlobalCampaignEngine.verify(atlas,restored,hash)
  assertEquals(restored,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),restored)))
 }
 @Test fun reignTracksActualAccessionAndRetirement(){
  val c=game()
  assertEquals(1,c.reigns.size)
  val retired=GlobalLifeEngine.retire(c.copy(month=4))
  assertEquals(4,retired.reigns.single().endMonth)
  val new=GlobalLifeEngine.newPerson(retired,"新君","君主",30)
  assertEquals(listOf(1,2),new.reigns.map{it.lineage})
  assertNull(new.reigns.last().endYear)
  GlobalCampaignEngine.verify(atlas,new,hash)
  val old=retired.copy(reigns=emptyList())
  val migrated=GlobalLifeEngine.newPerson(old,"续任","君主",30)
  assertEquals(1,migrated.reigns.size)
  GlobalCampaignEngine.verify(atlas,migrated,hash)
 }
}
