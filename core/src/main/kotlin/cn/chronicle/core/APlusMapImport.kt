package cn.chronicle.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.*

// Global atlas import is isolated from the old regional game scenario.
data class APlusMapPreview(val countries:Int,val regions:Int,val cities:Int,val waters:Int,val countryLevel:Boolean)
object APlusMapImport {
 private val wanted=setOf("country_simple.json","region_simple.json","city.json","water.json")
 internal fun read(source:ByteArray):Map<String,JsonArray> {
  require(source.size in 4..(16*1024*1024)){"地图压缩包大小超限"}
  val bytes=source.copyOf()
  val header=bytes.copyOfRange(0,4)
  val zip=byteArrayOf(0x50,0x4b,3,4)
  if(header.contentEquals(byteArrayOf(0x41,0x2b,0x57,0x4d)))zip.copyInto(bytes)
  else require(header.contentEquals(zip)){"不支持的地图格式"}
  val files=mutableMapOf<String,JsonArray>();val seen=mutableSetOf<String>()
  var total=0L;var count=0
  ZipInputStream(ByteArrayInputStream(bytes)).use {input->
   while(true){
    val entry=input.nextEntry?:break
    require(++count<=512 && seen.add(entry.name)){"文件数量或重名异常"}
    require(!entry.name.startsWith("/")&&!entry.name.contains('\\')&&entry.name.split('/').none{it==".."}){"非法路径"}
    val output=ByteArrayOutputStream()
    val buf=ByteArray(8192);var size=0L
    while(true){val n=input.read(buf);if(n<0)break
     size+=n;total+=n
     require(size<=16L*1024*1024&&total<=32L*1024*1024){"解压大小超限"}
     if(entry.name in wanted)output.write(buf,0,n)
    }
    input.closeEntry()
    if(entry.name in wanted){
     val data=SaveJson.parseToJsonElement(output.toString("UTF-8")).jsonObject
     require(data["type"]?.jsonPrimitive?.content=="FeatureCollection")
     val features=data.getValue("features").jsonArray
     require(features.size<=100000)
     features.forEach {f->
      val obj=f.jsonObject;require(obj["type"]?.jsonPrimitive?.content=="Feature")
      val geom=obj.getValue("geometry").jsonObject
      val kind=geom.getValue("type").jsonPrimitive.content
      require(kind in if(entry.name=="city.json"||entry.name=="water.json")setOf("Point")else setOf("Polygon","MultiPolygon"))
      require(geom["coordinates"] is JsonArray)
     }
     files[entry.name]=features
    }
   }
  }
  require(files.containsKey("country_simple.json")&&files.containsKey("region_simple.json")){"缺少国家或区域图层"}
  return files
 }
 fun inspect(source:ByteArray):APlusMapPreview=preview(read(source))
 internal fun preview(files:Map<String,JsonArray>):APlusMapPreview {
  val countries=files.getValue("country_simple.json");val regions=files.getValue("region_simple.json")
  fun signatures(features:JsonArray)=features.map{val o=it.jsonObject; Pair(o["properties"]?.jsonObject?.get("cid")?.jsonPrimitive?.content,o["geometry"])}.toSet()
  return APlusMapPreview(countries.size,regions.size,files["city.json"]?.size?:0,files["water.json"]?.size?:0,countries.size==regions.size&&signatures(countries)==signatures(regions))
 }
}
