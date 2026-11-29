package cn.chronicle.game

import android.content.Context
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal enum class BuiltinAtlasPreset(val key:String,val label:String,val era:String,val year:Int){
 MODERN("builtin","Natural Earth · 现代底图","现代",2022),
 ANCIENT("bc200","古代剧本 · 公元前200年","古代",-200),
 MEDIEVAL("1000","中世纪剧本 · 公元1000年","中世纪",1000)
}
/** Stable offline map packs. Custom atlases are imported explicitly. */
internal object BuiltinGlobalAtlas {
 fun bytes(context:Context,preset:BuiltinAtlasPreset=BuiltinAtlasPreset.MODERN):ByteArray {
  fun read(name:String)=context.assets.open(name).use{it.readBytes()}
  val files=if(preset==BuiltinAtlasPreset.MODERN){val countries=read("maps/builtin-world-countries-v1.json");listOf("country_simple.json" to countries,"region_simple.json" to countries,"city.json" to read("maps/builtin-world-cities-v1.json"))}else listOf("country_simple.json" to read("historical/${preset.key}-countries.json"),"region_simple.json" to read("historical/${preset.key}-regions.json"))
  val output=ByteArrayOutputStream()
  ZipOutputStream(output).use{zip->
   for((name,data) in files){
    val entry=ZipEntry(name).apply{method=ZipEntry.STORED;time=0L;size=data.size.toLong();compressedSize=data.size.toLong();crc=CRC32().apply{update(data)}.value}
    zip.putNextEntry(entry);zip.write(data);zip.closeEntry()
   }
  }
  return output.toByteArray()
 }
 private var knownHashes:Map<String,BuiltinAtlasPreset>?=null
 @Synchronized fun identify(context:Context,hash:String):BuiltinAtlasPreset?{
  val hashes=knownHashes?:BuiltinAtlasPreset.entries.associateBy{p->java.security.MessageDigest.getInstance("SHA-256").digest(bytes(context,p)).joinToString(""){"%02x".format(it)}}.also{knownHashes=it}
  return hashes[hash]
 }
}
