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
 @Test fun compatibilityUsesImmutableFileIdentityNotPresentationLabel(){
  for(spec in listOf(ModelCatalog.qwen3Candidate,ModelCatalog.moeCandidate)){
   val relabeled=spec.copy(label="online catalog label")
   assertTrue(ModelCatalog.requiresExperimental(relabeled))
   assertNotNull(ModelCatalog.compatibilityProblem(relabeled,false))
   assertNull(ModelCatalog.compatibilityProblem(relabeled,true))
   assertTrue(ModelCatalog.requiresExperimental(spec.copy(repo="another/mirror")))
   assertTrue(ModelCatalog.requiresExperimental(spec.copy(sha256="a".repeat(64))))
  }
  assertTrue(ModelCatalog.builtIn.all{ModelCatalog.compatibilityProblem(it,false)==null})
 }

}
