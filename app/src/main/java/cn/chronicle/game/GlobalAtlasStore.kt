package cn.chronicle.game

import android.content.Context
import android.util.AtomicFile
import cn.chronicle.core.*
import java.io.File
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

internal data class AtlasScenario(val era:String,val year:Int){
 init{require(era in GlobalCampaignEngine.eras&&year in -5000..3000)}
 companion object{
  val eras=GlobalCampaignEngine.eras
  fun defaultFor(era:String)=AtlasScenario(era,when(era){"古代"->-200;"中世纪"->1000;"近代"->1800;"现代"->2022;else->1000})
  fun parse(era:String,year:String):AtlasScenario?=year.toIntOrNull()?.takeIf{it in -5000..3000&&era in eras}?.let{AtlasScenario(era,it)}
 }
}
internal data class SavedGlobalAtlas(val atlas:GlobalAtlas,val hash:String,val campaign:GlobalCampaign?,val powerFantasy:Boolean=false,val preset:BuiltinAtlasPreset?=null,val scenario:AtlasScenario?=null)
internal data class StoredAtlasEntry(val hash:String,val preset:BuiltinAtlasPreset?,val hasCampaign:Boolean,val modified:Long,val displayName:String?=null)
internal class GlobalAtlasStore(private val context:Context,slot:Int,private val powerFantasy:Boolean=false) {
 private val root=File(context.filesDir,"global-atlas-$slot")
 private val legacyPointer=AtomicFile(File(root,"active"))
 private val pointer=if(powerFantasy)AtomicFile(File(root,"active-power"))else legacyPointer
 // AtomicFile protects replacement, not concurrent readers/writers across store instances.
 private companion object { val ioLock=Any() }
 private fun read(input:InputStream,limit:Int):ByteArray=input.use{val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=it.read(buf);if(n<0)break;require(out.size()+n<=limit){"文件过大"};out.write(buf,0,n)};out.toByteArray()}
 private fun digest(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString(""){"%02x".format(it)}
 private fun path(hash:String,suffix:String):File {require(hash.matches(Regex("[0-9a-f]{64}")));return File(root,hash+suffix)}
 private fun write(file:AtomicFile,b:ByteArray){root.mkdirs();val out=file.startWrite();try{out.write(b);file.finishWrite(out)}catch(e:Exception){file.failWrite(out);throw e};require(read(file.openRead(),b.size).contentEquals(b)){"存档写入后校验失败"}}
 private fun safeName(name:String?)=name?.filterNot{it.isISOControl()||it=='/'||it=='\\'}?.trim()?.take(100)?.takeIf{it.isNotBlank()}
 private fun readName(hash:String):String?=try{safeName(read(AtomicFile(path(hash,".name")).openRead(),512).toString(Charsets.UTF_8))}catch(_:Exception){null}
 fun import(input:InputStream,displayName:String?=null,scenario:AtlasScenario?=null):SavedGlobalAtlas = synchronized(ioLock) {
  val bytes=read(input,16*1024*1024);val source=GlobalAtlasImport.parse(bytes);val hash=digest(bytes)
  val atlas=GlobalSyntheticCities.enrich(source,hash)
  val campaign=readCampaign(source,atlas,hash)
  write(AtomicFile(path(hash,".map")),bytes)
  // Optional presentation metadata must not affect atlas identity or campaign durability.
  if(readName(hash)==null)safeName(displayName)?.let{name->runCatching{write(AtomicFile(path(hash,".name")),name.toByteArray(Charsets.UTF_8))}}
  val preset=BuiltinGlobalAtlas.identify(context,hash)
  if(campaign==null&&preset==null&&scenario!=null)write(AtomicFile(path(hash,scenarioSuffix)),("${scenario.era}\n${scenario.year}").toByteArray())
  write(pointer,hash.toByteArray())
  return@synchronized SavedGlobalAtlas(atlas,hash,campaign,powerFantasy,preset,readScenario(hash))
 }
 private fun readPointer(file:AtomicFile):String?=try{read(file.openRead(),64).toString(Charsets.UTF_8)}catch(_:java.io.FileNotFoundException){null}
 fun open():SavedGlobalAtlas? = synchronized(ioLock) {
  // Existing installations used a shared pointer. Adopt it once, then keep each mode independent.
  val h=readPointer(pointer)?: (if(powerFantasy)readPointer(legacyPointer) else null)?:return@synchronized openBuiltin()
  openStored(h)
 }
 fun openStored(hash:String):SavedGlobalAtlas = synchronized(ioLock){
  val bytes=read(AtomicFile(path(hash,".map")).openRead(),16*1024*1024)
  require(digest(bytes)==hash){"本地地图完整性检查失败"}
  val source=GlobalAtlasImport.parse(bytes)
  val atlas=GlobalSyntheticCities.enrich(source,hash)
  val campaign=readCampaign(source,atlas,hash)
  // Do not change the current map if the atlas or its campaign fails validation.
  val saved=SavedGlobalAtlas(atlas,hash,campaign,powerFantasy,BuiltinGlobalAtlas.identify(context,hash),readScenario(hash))
  if(readPointer(pointer)!=hash)write(pointer,hash.toByteArray())
  saved
 }
 fun listStored():List<StoredAtlasEntry> = synchronized(ioLock){
  val pattern=Regex("([0-9a-f]{64})\\.map(?:\\.bak)?")
  root.listFiles().orEmpty().mapNotNull{f->pattern.matchEntire(f.name)?.groupValues?.get(1)}.distinct().map{hash->
   val map=path(hash,".map");val campaign=path(hash,campaignSuffix)
   StoredAtlasEntry(hash,BuiltinGlobalAtlas.identify(context,hash),campaign.isFile||File(campaign.path+".bak").isFile,maxOf(map.lastModified(),File(map.path+".bak").lastModified(),campaign.lastModified()),readName(hash))
  }.sortedWith(compareByDescending<StoredAtlasEntry>{it.modified}.thenBy{it.hash})
 }
 fun openBuiltin(preset:BuiltinAtlasPreset=BuiltinAtlasPreset.MODERN):SavedGlobalAtlas=import(BuiltinGlobalAtlas.bytes(context,preset).inputStream())
 private val scenarioSuffix get()=if(powerFantasy)".power.scenario"else ".scenario"
 private fun readScenario(hash:String):AtlasScenario?=try{val parts=read(AtomicFile(path(hash,scenarioSuffix)).openRead(),128).toString(Charsets.UTF_8).split("\n");require(parts.size==2);AtlasScenario(parts[0],parts[1].toInt())}catch(_:java.io.FileNotFoundException){null}
 private val campaignSuffix get()=if(powerFantasy)".power.campaign.json" else ".campaign.json"
 private fun readCampaign(source:GlobalAtlas,atlas:GlobalAtlas,hash:String):GlobalCampaign? {
  val f=AtomicFile(path(hash,campaignSuffix))
  val bytes=try{read(f.openRead(),16*1024*1024)}catch(e:java.io.FileNotFoundException){return null}
  val original=SaveJson.decodeFromString(GlobalCampaign.serializer(),bytes.toString(Charsets.UTF_8))
  require(original.powerFantasy==powerFantasy){"存档模式不匹配"}
  return GlobalSyntheticCities.migrate(source,atlas,original,hash).also{GlobalCampaignEngine.verify(atlas,it,hash)}
 }
 fun save(atlas:GlobalAtlas,hash:String,c:GlobalCampaign)=synchronized(ioLock){require(c.powerFantasy==powerFantasy){"不得覆盖其他模式存档"};GlobalCampaignEngine.verify(atlas,c,hash);write(AtomicFile(path(hash,campaignSuffix)),SaveJson.encodeToString(GlobalCampaign.serializer(),c).toByteArray())}
}
