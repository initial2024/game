package cn.chronicle.core
import kotlin.test.*
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GlobalAtlasImportTest {
 private fun zip(country:String,region:String=country,city:String="")=ByteArrayOutputStream().also{out->
  ZipOutputStream(out).use{z->
   listOf("country_simple.json" to country,"region_simple.json" to region,"city.json" to city).forEach{(n,s)->if(s.isNotEmpty()){z.putNextEntry(ZipEntry(n));z.write(s.toByteArray());z.closeEntry()}}
  }
 }.toByteArray().also{byteArrayOf(0x41,0x2b,0x57,0x4d).copyInto(it)}
 private val land="""{"type":"FeatureCollection","features":[{"type":"Feature","id":1,"properties":{"cid":"A","name":"Test"},"geometry":{"type":"MultiPolygon","coordinates":[[[[-150,-40],[-140,-40],[-140,-30],[-150,-30],[-150,-40]],[[-148,-38],[-146,-38],[-146,-36],[-148,-36],[-148,-38]]],[[[10,10],[12,10],[12,12],[10,12],[10,10]]]]}}]}"""
 private fun city(id:Int,x:Int,y:Int)="""{"type":"Feature","id":$id,"geometry":{"type":"Point","coordinates":[$x,$y]},"properties":{"label":"Town $id","c":""}}"""
 @Test fun preservesIslandsAndHolesAndAssignsOnlyInterior(){
  val cities="""{"type":"FeatureCollection","features":[${city(1,-149,-39)},${city(2,-147,-37)},${city(3,11,11)},${city(4,-150,-39)}]}"""
  val a=GlobalAtlasImport.parse(zip(land,city=cities))
  assertTrue(a.countryLevel);assertEquals(15,a.vertexCount)
  assertEquals(listOf("r-1",null,"r-1",null),a.cities.map{it.regionId})
  assertEquals(2,a.countries.single().polygons.size)
  assertEquals(2,a.regions.single().polygons.first().rings.size)
 }
 @Test fun rejectsOutOfBoundsAndUnknownOwner(){
  assertFails{GlobalAtlasImport.parse(zip(land.replace("-150","-181")))}
  assertFails{GlobalAtlasImport.parse(zip(land,land.replace("\"A\"","\"B\"")))}
 }
}
