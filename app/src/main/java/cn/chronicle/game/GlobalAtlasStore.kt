package cn.chronicle.game

import android.content.Context
import android.util.AtomicFile
import cn.chronicle.core.*
import java.io.File
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

internal data class SavedGlobalAtlas(val atlas:GlobalAtlas,val hash:String,val campaign:GlobalCampaign?,val powerFantasy:Boolean=false)
internal class GlobalAtlasStore(private val context:Context,slot:Int,private val powerFantasy:Boolean=false) {
 private val root=File(context.filesDir,"global-atlas-$slot")
 private val pointer=AtomicFile(File(root,"active"))
 // AtomicFile protects replacement, not concurrent readers/writers across store instances.
 private companion object { val ioLock=Any() }
 private fun read(input:InputStream,limit:Int):ByteArray=input.use{val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=it.read(buf);if(n<0)break;require(out.size()+n<=limit){"文件过大"};out.write(buf,0,n)};out.toByteArray()}
 private fun digest(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString(""){"%02x".format(it)}
 private fun path(hash:String,suffix:String):File {require(hash.matches(Regex("[0-9a-f]{64}")));return File(root,hash+suffix)}
 private fun write(file:AtomicFile,b:ByteArray){root.mkdirs();val out=file.startWrite();try{out.write(b);file.finishWrite(out)}catch(e:Exception){file.failWrite(out);throw e};require(read(file.openRead(),b.size).contentEquals(b)){"存档写入后校验失败"}}
 fun import(input:InputStream):SavedGlobalAtlas = synchronized(ioLock) {
  val bytes=read(input,16*1024*1024);val atlas=GlobalAtlasImport.parse(bytes);val hash=digest(bytes)
  val campaign=readCampaign(atlas,hash)
  write(AtomicFile(path(hash,".map")),bytes);write(pointer,hash.toByteArray())
  return@synchronized SavedGlobalAtlas(atlas,hash,campaign,powerFantasy)
 }
 fun open():SavedGlobalAtlas? = synchronized(ioLock) {
  val h=try{read(pointer.openRead(),64).toString(Charsets.UTF_8)}catch(e:java.io.FileNotFoundException){
   return@synchronized openBuiltin()
  }
  val bytes=read(AtomicFile(path(h,".map")).openRead(),16*1024*1024)
  require(digest(bytes)==h){"本地地图完整性检查失败"}
  val atlas=GlobalAtlasImport.parse(bytes)
  return@synchronized SavedGlobalAtlas(atlas,h,readCampaign(atlas,h),powerFantasy)
 }
 fun openBuiltin():SavedGlobalAtlas=import(BuiltinGlobalAtlas.bytes(context).inputStream())
 /** Read the original, not a reconstructed or re-signed A+ package. */
 fun exportSource(hash:String):ByteArray=synchronized(ioLock){
  val bytes=read(AtomicFile(path(hash,".map")).openRead(),16*1024*1024)
  require(digest(bytes)==hash){"地图完整性检查失败，拒绝导出"}
  bytes
 }
 private val campaignSuffix get()=if(powerFantasy)".power.campaign.json" else ".campaign.json"
 private fun readCampaign(atlas:GlobalAtlas,hash:String):GlobalCampaign? {
  val f=AtomicFile(path(hash,campaignSuffix))
  val bytes=try{read(f.openRead(),16*1024*1024)}catch(e:java.io.FileNotFoundException){return null}
  return SaveJson.decodeFromString(GlobalCampaign.serializer(),bytes.toString(Charsets.UTF_8)).also{GlobalCampaignEngine.verify(atlas,it,hash);require(it.powerFantasy==powerFantasy){"存档模式不匹配"}}
 }
 fun save(atlas:GlobalAtlas,hash:String,c:GlobalCampaign)=synchronized(ioLock){require(c.powerFantasy==powerFantasy){"不得覆盖其他模式存档"};GlobalCampaignEngine.verify(atlas,c,hash);write(AtomicFile(path(hash,campaignSuffix)),SaveJson.encodeToString(GlobalCampaign.serializer(),c).toByteArray())}
}
