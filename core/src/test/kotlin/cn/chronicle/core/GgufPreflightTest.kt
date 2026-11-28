package cn.chronicle.core
import java.io.File
import java.io.DataOutputStream
import kotlin.test.*
class GgufPreflightTest {
 private fun fixture(arch:String):File=File.createTempFile("gguf-preflight",".gguf").apply{
  DataOutputStream(outputStream()).use{d->
   fun i(v:Int)=d.writeInt(Integer.reverseBytes(v))
   fun l(v:Long)=d.writeLong(java.lang.Long.reverseBytes(v))
   fun s(v:String){val b=v.toByteArray();l(b.size.toLong());d.write(b)}
   i(0x46554747);i(3);l(1);l(2)
   s("test.array");i(9);i(8);l(2);s("first");s("second")
   s("general.architecture");i(8);s(arch)
  }
 }
 @Test fun architectureAndBudget(){
  val file=fixture("qwen3moe")
  try{
   val m=GgufPreflight.inspect(file)
   assertEquals("qwen3moe",m.architecture);assertTrue(m.moe)
   assertFails{GgufPreflight.checkEngine(m,false)}
   GgufPreflight.checkEngine(m,true)
   assertTrue(GgufPreflight.memoryBudget(717000000,true,512)>717000000)
   assertTrue(GgufPreflight.memoryBudget(717000000,true,2048)>GgufPreflight.memoryBudget(717000000,true,512))
   file.writeBytes(file.readBytes().copyOf(30));assertFails{GgufPreflight.inspect(file)}
  }finally{file.delete()}
 }
}
