package cn.chronicle.core
import kotlin.test.*

class ModelDownloadRangeTest{
 @Test fun validFullAndPartialResponses(){
  assertEquals(ModelDownloadRange.Response(0,100),ModelDownloadRange.validate(200,20,100,null,100,null))
  assertEquals(ModelDownloadRange.Response(20,100),ModelDownloadRange.validate(206,20,100,"bytes 20-99/100",80,"identity"))
  assertEquals(ModelDownloadRange.Response(20,40),ModelDownloadRange.validate(206,20,100,"bytes 20-39/100",-1,null))
 }
 @Test fun rejectsWrongRangeTotalLengthAndEncoding(){
  for(range in listOf("bytes 19-99/100","bytes 20-99/101","bytes 20-100/100","bytes 20-19/100","bytes 20-99/*","bytes 20-99/999999999999999999999",null)){
   assertFails{ModelDownloadRange.validate(206,20,100,range,-1,null)}
  }
  assertFails{ModelDownloadRange.validate(206,20,100,"bytes 20-99/100",79,null)}
  assertFails{ModelDownloadRange.validate(200,20,100,null,80,null)}
  assertFails{ModelDownloadRange.validate(200,20,100,null,-1,"gzip")}
  assertFails{ModelDownloadRange.validate(416,20,100,null,-1,null)}
 }
}
