package cn.chronicle.core
import kotlin.test.*

class GlobalNpcEngineTest{
 private fun square(x:Double)=AtlasPolygon(listOf(listOf(AtlasPoint(x,0.0),AtlasPoint(x+1,0.0),AtlasPoint(x+1,1.0),AtlasPoint(x,1.0),AtlasPoint(x,0.0))))
 private val atlas=GlobalAtlas((0..2).map{AtlasCountry("n$it","国$it",listOf(square(it.toDouble())))},(0..2).map{AtlasRegion("r$it","地$it","n$it",listOf(square(it.toDouble())))},emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun autonomousActionsAreBoundedAndDeterministic(){
  var c=GlobalCampaignEngine.create(atlas,hash,"n0","古代",1000,42)
  c=c.copy(countries=c.countries.mapValues{(_,n)->n.copy(stability=80,treasury=1000)})
  assertEquals(c,GlobalNpcEngine.advance(atlas,c))
  c=GlobalNpcEngine.setAutonomy(c,true)
  val next=GlobalNpcEngine.advance(atlas,c)
  assertEquals(next,GlobalNpcEngine.advance(atlas,c))
  assertEquals(2,next.units.size);assertTrue(next.units.none{it.owner==c.home})
  assertEquals(c.countries.getValue(c.home),next.countries.getValue(c.home))
  assertEquals(52,GlobalNpcEngine.relation(next,"n1","n2"))
  assertEquals(970L,next.countries.getValue("n1").treasury)
  var developed=next
  repeat(4){developed=GlobalNpcEngine.advance(atlas,developed)}
  assertEquals(60,GlobalNpcEngine.relation(developed,"n1","n2"))
  assertTrue(developed.countries.getValue("n1").treasury>970)
  assertEquals(2,developed.units.size)
  GlobalCampaignEngine.verify(atlas,developed,hash)
 }
}
