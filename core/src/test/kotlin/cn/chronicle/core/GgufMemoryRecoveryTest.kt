package cn.chronicle.core
import kotlin.test.*
class GgufMemoryRecoveryTest{
 @Test fun contextDownshiftUsesWholeWeights(){
  val meta=GgufPreflight.Metadata("qwen3moe",717000000L)
  val threshold=GgufPreflight.memoryBudget(meta.fileBytes,true,768)+1
  assertEquals(listOf(768,512),GgufPreflight.contextCandidates(2048,threshold,false,meta))
  assertEquals(emptyList(),GgufPreflight.contextCandidates(2048,threshold,true,meta))
  assertEquals(emptyList(),GgufPreflight.contextCandidates(512,meta.fileBytes,false,meta))
  assertEquals(listOf(512),GgufPreflight.contextCandidates(512,threshold,false,meta))
 }
}
