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
 @Test fun recentTurnsPersistAndRoleIdentityDoesNotMix(){
  var c=GlobalCampaign("a".repeat(64),"a","古代",1000,42,mapOf("a" to GlobalCountryState("A",10000,123456),"b" to GlobalCountryState("B",20000,987654)),emptyMap())
  val first=GlobalDialogue.card(c,"a","史官")
  repeat(10){i->val card=GlobalDialogue.card(c,"a","史官");c=GlobalDialogue.append(c,card,"问题$i","答复$i","本地AI")}
  val restored=SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),c))
  val card=GlobalDialogue.card(restored,"a","史官")
  assertEquals(first.name,card.name);assertEquals(8,card.history.size);assertEquals("问题2",card.history.first().question)
  assertTrue(GlobalDialogue.card(restored,"b","史官").history.isEmpty())
  assertTrue(GlobalDialogue.card(restored,"a","财政官").history.isEmpty())
  assertFails{GlobalDialogue.append(restored,first,"重复","错误","本地AI")}
  GlobalDialogue.verify(restored)
 }

}
