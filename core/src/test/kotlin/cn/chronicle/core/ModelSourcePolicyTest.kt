package cn.chronicle.core

import kotlin.test.*

class ModelSourcePolicyTest {
 @Test fun modelScopeOnlyForMappedRepositories(){
  ModelCatalog.builtIn.forEach {assertTrue(ModelSourcePolicy.supports(it,"modelscope"))}
  assertFalse(ModelSourcePolicy.supports(ModelCatalog.qwen3Candidate,"modelscope"))
  assertEquals("auto",ModelSourcePolicy.select(ModelCatalog.qwen3Candidate,"modelscope"))
 }
 @Test fun otherSourcesRemainSelectableAndInvalidPreferencesRecover(){
  val candidates=ModelCatalog.available(true)
  for(spec in candidates){
   for(source in listOf("auto","hf-mirror","huggingface"))assertEquals(source,ModelSourcePolicy.select(spec,source))
   assertFalse(ModelSourcePolicy.supports(spec,"invalid"))
   assertEquals("auto",ModelSourcePolicy.select(spec,"invalid"))
  }
 }
}
