package cn.chronicle.core

import kotlin.test.*

class ModelDownloadSegmentsTest {
 @Test fun consumesBoundedResponsesFromSingleSource(){
  val requests=mutableListOf<Long>()
  assertEquals(100L,ModelDownloadSegments.complete(20,100){offset->requests.add(offset);minOf(offset+30,100)})
  assertEquals(listOf(20L,50L,80L),requests)
 }
 @Test fun fullResponseAfterRangeAndAlreadyComplete(){
  assertEquals(100L,ModelDownloadSegments.complete(40,100){100})
  assertEquals(100L,ModelDownloadSegments.complete(100,100){error("must not request")})
 }
 @Test fun rejectsInvalidProgressAndLimitsRequestCount(){
  for(next in listOf(19L,20L,101L))assertFails{ModelDownloadSegments.complete(20,100){next}}
  var count=0
  assertFails{ModelDownloadSegments.complete(0,100,2){count++;it+1}}
  assertEquals(2,count)
 }
 @Test fun checkpointsBeforeEachRequestAndPropagatesSourceFailure(){
  var checkpoints=0
  val offsets=mutableListOf<Long>()
  assertFailsWith<IllegalStateException>{
   ModelDownloadSegments.complete(0,100,checkpoint={if(++checkpoints==3)error("paused")}){offsets.add(it);it+25}
  }
  assertEquals(listOf(0L,25L),offsets)
  assertFailsWith<java.io.IOException>{ModelDownloadSegments.complete(25,100){throw java.io.IOException("network")}}
 }
}
