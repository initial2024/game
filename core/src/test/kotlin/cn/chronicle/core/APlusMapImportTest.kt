package cn.chronicle.core
import kotlin.test.*
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
class APlusMapImportTest {
 @Test fun customHeaderAndCountryLevel(){
  val bytes=ByteArrayOutputStream().also {out->ZipOutputStream(out).use {z->
   for(name in listOf("country_simple.json","region_simple.json")){
    z.putNextEntry(ZipEntry(name));z.write("""{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"cid":"test"},"geometry":{"type":"Polygon","coordinates":[[[0,0],[1,0],[0,1],[0,0]]]}}]}""".toByteArray());z.closeEntry()
   }
  }}.toByteArray()
  byteArrayOf(0x41,0x2b,0x57,0x4d).copyInto(bytes)
  val preview=APlusMapImport.inspect(bytes)
  assertEquals(1,preview.countries);assertTrue(preview.countryLevel)
  assertFails {APlusMapImport.inspect(byteArrayOf(1,2,3,4))}
 }
}
