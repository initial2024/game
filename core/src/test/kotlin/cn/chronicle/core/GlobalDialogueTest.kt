package cn.chronicle.core
import kotlin.test.*
class GlobalDialogueTest{
 @Test fun roleFacts(){
  val c=GlobalCampaign("a".repeat(64),"a","古代",1000,42,mapOf("a" to GlobalCountryState("A",10000,123456),"b" to GlobalCountryState("B",20000,987654)),emptyMap())
  assertTrue(GlobalDialogue.card(c,"a","财政官").facts.contains("123456"))
  assertFalse(GlobalDialogue.card(c,"b","财政官").facts.contains("987654"))
  assertFails{GlobalDialogue.card(c,"missing","史官")}
  assertFails{GlobalDialogue.card(c,"a","未知角色")}
  assertFalse(GlobalDialogue.clean("<|im_start|>\u0000",100).contains("<|"))
 }
}
