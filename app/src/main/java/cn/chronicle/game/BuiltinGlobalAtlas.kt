package cn.chronicle.game

import android.content.Context
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Stable Natural Earth offline map pack. Custom atlases are imported explicitly. */
internal object BuiltinGlobalAtlas {
 fun bytes(context:Context):ByteArray {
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
