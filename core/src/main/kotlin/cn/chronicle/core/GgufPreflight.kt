package cn.chronicle.core

import java.io.File
import java.io.RandomAccessFile

/** Bounded GGUF metadata preflight. Never allocates a tensor or trusts the filename. */
object GgufPreflight {
 data class Metadata(val architecture:String,val fileBytes:Long){
  val moe get()=architecture.contains("moe",ignoreCase=true)
 }
 private const val MAX_META=64L*1024*1024
 private const val MAX_ITEMS=2_000_000L
 fun inspect(file:File):Metadata=RandomAccessFile(file,"r").use{r->
  val end=minOf(file.length(),MAX_META)
  fun need(n:Long){require(n>=0&&n<=end-r.filePointer){"GGUF metadata exceeds limits or is truncated"}}
  fun i32():Int{need(4);return Integer.reverseBytes(r.readInt())}
  fun i64():Long{need(8);return java.lang.Long.reverseBytes(r.readLong())}
  fun skip(n:Long){need(n);r.seek(r.filePointer+n)}
  fun string(max:Int):String{val n=i64();require(n in 0..max.toLong());need(n);val b=ByteArray(n.toInt());r.readFully(b);return b.toString(Charsets.UTF_8)}
  fun width(t:Int)=when(t){0,1,7->1L;2,3->2L;4,5,6->4L;10,11,12->8L;else->0L}
  fun skipValue(t:Int){
   val w=width(t)
   if(w>0){skip(w);return}
   when(t){
    8->skip(i64())
    9->{val element=i32();val n=i64();require(n in 0..MAX_ITEMS);val size=width(element)
     if(size>0)skip(n*size)else{require(element==8);repeat(n.toInt()){skip(i64())}}
    }
    else->error("Unsupported GGUF metadata type")
   }
  }
  require(i32()==0x46554747&&i32() in 2..3){"Unsupported GGUF header"}
  require(i64() in 1..10000);val count=i64();require(count in 1..10000)
  repeat(count.toInt()){
   val key=string(1024);val type=i32()
   if(key=="general.architecture"){
    require(type==8);val arch=string(128);require(arch.matches(Regex("[a-zA-Z0-9_.-]{1,128}")))
    return@use Metadata(arch,file.length())
   }
   skipValue(type)
  }
  error("GGUF architecture missing")
 }
 fun checkEngine(meta:Metadata,experimental:Boolean){
  require(experimental||meta.architecture !in setOf("qwen3","qwen3moe")){"Qwen3／Qwen3MoE 需要实验引擎"}
 }
 fun contextCandidates(requested:Int,available:Long,lowMemory:Boolean,meta:Metadata):List<Int>{
  require(requested in 512..2048)
  if(lowMemory)return emptyList()
  return listOf(requested,1024,768,512).distinct().filter{it<=requested&&available>memoryBudget(meta.fileBytes,meta.moe,it)}
 }
 /** Conservative estimate, not measured memory. Always budget the full weight file. */
 fun memoryBudget(bytes:Long,moe:Boolean,context:Int):Long{
  require(bytes in 1..8589934592L&&context in 512..2048)
  return bytes+(if(moe)640L else 384L)*1048576L+(context.toLong()*128*1024)
 }
}
