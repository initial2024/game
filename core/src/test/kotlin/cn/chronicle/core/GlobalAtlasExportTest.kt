package cn.chronicle.core

import kotlinx.serialization.json.*
import kotlin.test.*

class GlobalAtlasExportTest {
 @Test fun currentTerritoryUsesCommittedOwnersAndKeepsGeometry(){
  val ring=listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(1.0,1.0),AtlasPoint(0.0,0.0))
  val polygon=AtlasPolygon(listOf(ring))
  val atlas=GlobalAtlas(listOf(AtlasCountry("a","甲",listOf(polygon)),AtlasCountry("b","乙",listOf(polygon))),listOf(AtlasRegion("r-1","地区","a",listOf(polygon)),AtlasRegion("r-2","群岛","b",listOf(polygon,polygon))),emptyList(),emptyList(),false)
  val c=GlobalCampaignEngine.create(atlas,"a".repeat(64),"a","古代",1000,42).copy(warOwners=mapOf("r-2" to "a"))
  val root=SaveJson.parseToJsonElement(GlobalAtlasExport.territory(atlas,c)).jsonObject
  assertEquals("FeatureCollection",root.getValue("type").jsonPrimitive.content)
  assertEquals(1000,root.getValue("year").jsonPrimitive.int)
  val features=root.getValue("features").jsonArray
  assertEquals(2,features.size)
  val changed=features[1].jsonObject
  assertEquals("a",changed.getValue("properties").jsonObject.getValue("owner").jsonPrimitive.content)
  assertEquals("b",changed.getValue("properties").jsonObject.getValue("source_owner").jsonPrimitive.content)
  assertEquals("MultiPolygon",changed.getValue("geometry").jsonObject.getValue("type").jsonPrimitive.content)
  val plain=SaveJson.parseToJsonElement(GlobalAtlasExport.territory(atlas,null)).jsonObject
  assertEquals("b",plain.getValue("features").jsonArray[1].jsonObject.getValue("properties").jsonObject.getValue("owner").jsonPrimitive.content)
 }
}
