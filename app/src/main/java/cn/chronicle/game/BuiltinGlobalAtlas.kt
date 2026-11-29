package cn.chronicle.game

import android.content.Context
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Stable offline map pack; a locally supplied personal atlas takes precedence. */
internal object BuiltinGlobalAtlas {
 fun bytes(context:Context):ByteArray {
  val personal=try{context.assets.open("personal_world.map")}catch(e:java.io.FileNotFoundException){null}
  if(personal!=null)return personal.use{input->
   val output=ByteArrayOutputStream();val buffer=ByteArray(8192)
   while(true){val n=input.read(buffer);if(n<0)break;require(output.size()+n<=16*1024*1024){"内置地图过大"};output.write(buffer,0,n)}
   output.toByteArray()
  }
  fun read(name:String)=context.assets.open("maps/$name").use{it.readBytes()}
  val countries=read("builtin-world-countries-v1.json")
  val cities=read("builtin-world-cities-v1.json")
  val output=ByteArrayOutputStream()
  ZipOutputStream(output).use{zip->
   for((name,data) in listOf("country_simple.json" to countries,"region_simple.json" to countries,"city.json" to cities)){
    val entry=ZipEntry(name).apply{method=ZipEntry.STORED;time=0L;size=data.size.toLong();compressedSize=data.size.toLong();crc=CRC32().apply{update(data)}.value}
    zip.putNextEntry(entry);zip.write(data);zip.closeEntry()
   }
  }
  return output.toByteArray()
 }
}
