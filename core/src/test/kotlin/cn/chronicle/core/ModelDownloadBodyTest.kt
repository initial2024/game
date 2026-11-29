package cn.chronicle.core

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import kotlin.test.*

class ModelDownloadBodyTest{
 @Test fun actualFilesPreservePrefixOnPauseTruncationAndInvalidRange(){
  val dir=Files.createTempDirectory("transfer").toFile();val part=File(dir,"part")
  try{
   fun input(s:String)=ByteArrayInputStream(s.toByteArray())
   assertEquals(3L,ModelDownloadBody.write(part,input("abc"),0,3));assertEquals("abc",part.readText())
   assertEquals(6L,ModelDownloadBody.write(part,input("def"),3,6));assertEquals("abcdef",part.readText())
   assertFails{ModelDownloadBody.write(part,input("g"),6,8)};assertEquals("abcdefg",part.readText())
   assertFails{ModelDownloadBody.write(part,input("hi"),7,8)};assertEquals("abcdefg",part.readText())
   assertFails{ModelDownloadBody.write(part,input("z"),4,5)};assertEquals("abcdefg",part.readText())
   assertFails{ModelDownloadBody.write(part,input("zzz"),0,3,checkpoint={error("paused")})};assertEquals("abcdefg",part.readText())
   assertFails{ModelDownloadBody.write(part,input("hi"),7,9,progress={error("paused")})};assertEquals("abcdefghi",part.readText())
   assertEquals(2L,ModelDownloadBody.write(part,input("xy"),0,2));assertEquals("xy",part.readText())
  }finally{dir.deleteRecursively()}
 }
}
