package cn.chronicle.game

import android.content.Context
import android.util.AtomicFile
import cn.chronicle.core.*
import java.io.File
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

internal data class SavedGlobalAtlas(val atlas:GlobalAtlas,val hash:String,val campaign:GlobalCampaign?)
internal class GlobalAtlasStore(private val context:Context,slot:Int) {
 private val root=File(context.filesDir,"global-atlas-$slot")
 private val pointer=AtomicFile(File(root,"active"))
 private fun read(input:InputStream,limit:Int):ByteArray=input.use{val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=it.read(buf);if(n<0)break;require(out.size()+n<=limit){"文件过大"};out.write(buf,0,n)};out.toByteArray()}
 private fun digest(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString(""){"%02x".format(it)}
 private fun path(hash:String,suffix:String):File {require(hash.matches(Regex("[0-9a-f]{64}")));return File(root,hash+suffix)}
 private fun write(file:AtomicFile,b:ByteArray){root.mkdirs();val out=file.startWrite();try{out.write(b);file.finishWrite(out)}catch(e:Exception){file.failWrite(out);throw e}}
 fun import(input:InputStream):SavedGlobalAtlas {
  val bytes=read(input,16*1024*1024);val atlas=GlobalAtlasImport.parse(bytes);val hash=digest(bytes)
  val campaign=readCampaign(atlas,hash)
  write(AtomicFile(path(hash,".map")),bytes);write(pointer,hash.toByteArray())
  return SavedGlobalAtlas(atlas,hash,campaign)
 }
 fun open():SavedGlobalAtlas? {
  val h=try{read(pointer.openRead(),64).toString(Charsets.UTF_8)}catch(e:java.io.FileNotFoundException){
   val asset=try{context.assets.open("personal_world.map")}catch(e:java.io.FileNotFoundException){return null}
   return import(asset)
  }
  val bytes=read(AtomicFile(path(h,".map")).openRead(),16*1024*1024)
  require(digest(bytes)==h){"本地地图完整性检查失败"}
  val atlas=GlobalAtlasImport.parse(bytes)
  return SavedGlobalAtlas(atlas,h,readCampaign(atlas,h))
 }
 private fun readCampaign(atlas:GlobalAtlas,hash:String):GlobalCampaign? {
  val f=AtomicFile(path(hash,".campaign.json"))
  val bytes=try{read(f.openRead(),16*1024*1024)}catch(e:java.io.FileNotFoundException){return null}
  return SaveJson.decodeFromString(GlobalCampaign.serializer(),bytes.toString(Charsets.UTF_8)).also{GlobalCampaignEngine.verify(atlas,it,hash)}
 }
 fun save(atlas:GlobalAtlas,hash:String,c:GlobalCampaign){GlobalCampaignEngine.verify(atlas,c,hash);write(AtomicFile(path(hash,".campaign.json")),SaveJson.encodeToString(GlobalCampaign.serializer(),c).toByteArray())}
}
