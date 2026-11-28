package cn.chronicle.core
import kotlin.test.*
class MobileMoeCatalogTest {
 @Test fun candidatesAreNotInstallableGguf(){
  val (s,m,l)=MobileMoeCatalog.candidates
  assertEquals(listOf(272,528,922),MobileMoeCatalog.candidates.map{it.activeMillions})
  assertEquals(listOf(950,2120,4010),MobileMoeCatalog.candidates.map{it.programMb})
  assertTrue(s.suggestedFreeBytes<m.suggestedFreeBytes&&m.suggestedFreeBytes<l.suggestedFreeBytes)
  assertFalse(MobileMoeCatalog.eligibleForResearch(s,Long.MAX_VALUE,false,false))
  assertFalse(MobileMoeCatalog.eligibleForResearch(s,Long.MAX_VALUE,true,true))
  assertFalse(MobileMoeCatalog.eligibleForResearch(l,3_000_000_000L,true,false))
  assertTrue(MobileMoeCatalog.eligibleForResearch(s,s.suggestedFreeBytes,true,false))
  assertTrue(ModelCatalog.available(true).none{it.repo.startsWith("facebook/MobileMoE-")})
 }
}
