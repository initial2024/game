package cn.chronicle.core
import kotlin.test.*
class GlobalStationPickerTest {
 @Test fun resolvesOnlyDomesticPeacefulLocations(){
  val atlas=GlobalAtlas(listOf(AtlasCountry("a","A",emptyList()),AtlasCountry("b","B",emptyList())),listOf(AtlasRegion("ra","甲","a",emptyList()),AtlasRegion("rb","乙","b",emptyList())),listOf(AtlasCity("ca","城",AtlasPoint(0.0,0.0),"ra"),AtlasCity("cx","未知",AtlasPoint(1.0,1.0))),emptyList(),false)
  val c=GlobalCampaign("a".repeat(64),"a","古代",1000,42,mapOf("a" to GlobalCountryState("A",10000,100),"b" to GlobalCountryState("B",10000,100)),emptyMap())
  assertEquals("ra",GlobalStationPicker.region(atlas,c,AtlasSelection("region","ra")))
  assertEquals("ra",GlobalStationPicker.region(atlas,c,AtlasSelection("city","ca")))
  assertNull(GlobalStationPicker.region(atlas,c,AtlasSelection("region","rb")))
  assertNull(GlobalStationPicker.region(atlas,c,AtlasSelection("city","cx")))
  assertNull(GlobalStationPicker.region(atlas,c,AtlasSelection("country","a")))
  assertEquals("ra",GlobalStationPicker.region(atlas,c.copy(annualContested=setOf("ra")),AtlasSelection("region","ra")))
  assertNull(GlobalStationPicker.region(atlas,c.copy(wars=listOf(GlobalWar("b","a","ra",1000))),AtlasSelection("region","ra")))
 }
}
