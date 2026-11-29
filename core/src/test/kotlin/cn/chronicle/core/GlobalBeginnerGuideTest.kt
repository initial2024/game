package cn.chronicle.core
import kotlin.test.*
class GlobalBeginnerGuideTest{
 private val ring=listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(1.0,1.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))
 private val poly=AtlasPolygon(listOf(ring))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(poly))),listOf(AtlasRegion("ra","甲","a",listOf(poly))),emptyList(),emptyList(),false)
 private fun game()=GlobalCampaignEngine.create(atlas,"a".repeat(64),"a","古代",1000,42)
 @Test fun guideFollowsActualState(){
  assertEquals("choose",GlobalBeginnerGuide.next(atlas,null).action)
  val c=game();assertEquals("build",GlobalBeginnerGuide.next(atlas,c).action)
  val built=GlobalConstruction.build(atlas,c,setOf("region:ra"),"FARM")
  assertEquals("appoint",GlobalBeginnerGuide.next(atlas,built).action)
  val target=GlobalConstruction.targets(atlas).single()
  val p=GlobalAppointments.candidates(built,target).first{it.ability>=50}
  val appointed=GlobalAppointments.appoint(atlas,built,target.key,p)
  assertEquals("month",GlobalBeginnerGuide.next(atlas,appointed).action)
  assertEquals("history",GlobalBeginnerGuide.next(atlas,appointed.copy(year=9999)).action)
 }
 @Test fun guideDoesNotRecommendUnaffordableOrContestedConstruction(){
  val c=game()
  assertEquals("country",GlobalBeginnerGuide.next(atlas,c.copy(countries=c.countries.mapValues{(_,n)->n.copy(treasury=0)})).action)
  assertEquals("country",GlobalBeginnerGuide.next(atlas,c.copy(wars=listOf(GlobalWar("b","a","ra",1000)))).action)
 }
}
