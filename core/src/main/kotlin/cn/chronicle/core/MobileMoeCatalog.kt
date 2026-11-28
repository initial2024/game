package cn.chronicle.core

/** Research candidates only. PTE programs are NOT GGUF and must not enter ModelTransfer. */
object MobileMoeCatalog {
 data class Candidate(val scale:String,val totalMillions:Int,val activeMillions:Int,val programMb:Int,val projectedWeightMb:Int){
  val name get()="MobileMoE-$scale"
  val repo get()="facebook/$name-PTE"
  val url get()="https://huggingface.co/$repo"
  val format get()="ExecuTorch 1.6.0 / ARM64 / INT4"
  // Planning allowance, not measured RSS. Budget the complete PTE, not active experts.
  val suggestedFreeBytes get()=programMb*1_000_000L+1024L*1024*1024
 }
 val candidates=listOf(Candidate("S",1300,272,950,680),Candidate("M",2800,528,2120,1480),Candidate("L",5300,922,4010,2750))
 const val license="FAIR Noncommercial Research License"
 const val engineRevision="4776f71b6f0daa5dfc7d758d5836fc1cc0d40154"
 fun eligibleForResearch(candidate:Candidate,available:Long,arm64:Boolean,lowMemory:Boolean)=arm64&&!lowMemory&&available>=candidate.suggestedFreeBytes
}
