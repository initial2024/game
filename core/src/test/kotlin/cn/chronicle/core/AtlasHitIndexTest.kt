package cn.chronicle.core
import kotlin.test.*
class AtlasHitIndexTest{
 private fun ring(x:Double,y:Double)=listOf(AtlasPoint(x,y),AtlasPoint(x+2,y),AtlasPoint(x+2,y+2),AtlasPoint(x,y+2),AtlasPoint(x,y))
 @Test fun cityFirstAndStrictRegion(){
  val poly=AtlasPolygon(listOf(ring(0.0,0.0)))
  val a=GlobalAtlas(listOf(AtlasCountry("a","A",listOf(poly))),listOf(AtlasRegion("r","R","a",listOf(poly))),listOf(AtlasCity("c","C",AtlasPoint(1.0,1.0),"r")),emptyList(),true)
  val index=AtlasHitIndex(a)
  assertEquals(AtlasSelection("city","c"),index.at(AtlasPoint(1.0,1.0),.2))
  assertEquals(AtlasSelection("region","r"),index.at(AtlasPoint(1.0,1.0)))
  assertEquals(AtlasSelection("region","r"),index.at(AtlasPoint(1.0,1.0),.2,"b"))
  assertNull(index.at(AtlasPoint(0.0,1.0)))
  assertNull(index.at(AtlasPoint(12.0,3.0)))
 }
}
