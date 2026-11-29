package cn.chronicle.core

import kotlinx.serialization.Serializable
@Serializable data class ModelSpec(val repo:String,val revision:String,val file:String,val bytes:Long,val sha256:String,val license:String,val label:String) {
 val id get()="$repo/$file"
 val url get()="https://huggingface.co/$repo/resolve/$revision/"+file.split('/').joinToString("/"){java.net.URLEncoder.encode(it,"UTF-8").replace("+","%20")}
 fun verify() {
  require(repo.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")))
  require(revision.matches(Regex("[a-f0-9]{40}")))
  require(file.endsWith(".gguf",true)&&file.length<=240&&file.split('/').all {it.isNotBlank()&&it !in listOf(".","..")&&it.none {c->c<' '||c=='\\'}}&&!file.contains(Regex("-\\d{5}-of-\\d{5}")))
  require(bytes in 16_000_000L..8_589_934_592L && sha256.matches(Regex("[a-f0-9]{64}")))
  require(license !in listOf("unknown","","unspecified")&&license.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.:-]{0,99}")))
 }
}
object ModelCatalog {
 val builtIn=listOf(
  ModelSpec("Qwen/Qwen2.5-0.5B-Instruct-GGUF","9217f5db79a29953eb74d5343926648285ec7e67","qwen2.5-0.5b-instruct-q4_k_m.gguf",491400032,"74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db","apache-2.0","Qwen2.5 0.5B · Q4_K_M"),
  ModelSpec("Qwen/Qwen2.5-0.5B-Instruct-GGUF","9217f5db79a29953eb74d5343926648285ec7e67","qwen2.5-0.5b-instruct-q3_k_m.gguf",432041824,"590d2479d401db206fe12a4562294d2de6211e06338a6e34fbad64b32f1469d0","apache-2.0","Qwen2.5 0.5B · Q3_K_M"),
  ModelSpec("Qwen/Qwen2.5-1.5B-Instruct-GGUF","91cad51170dc346986eccefdc2dd33a9da36ead9","qwen2.5-1.5b-instruct-q4_k_m.gguf",1117320736,"6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e","apache-2.0","Qwen2.5 1.5B · Q4_K_M")
 )
 // Candidate is not offered by the stable engine.
 val qwen3Candidate=ModelSpec("ggml-org/Qwen3-1.7B-GGUF","daeb8e2d528a760970442092f6bf1e55c3b659eb","Qwen3-1.7B-Q4_K_M.gguf",1282439264L,"d2387ca2dbfee2ffabce7120d3770dadca0b293052bc2f0e138fdc940d9bc7b5","apache-2.0","Qwen3 1.7B · Q4_K_M · 实验")
 val moeCandidate=ModelSpec("mradermacher/Huihui-MoE-1B-A0.6B-GGUF","abc289f8edf53dd9f42ddffa2e6ddff425f8b6ab","Huihui-MoE-1B-A0.6B.Q4_K_M.gguf",717028512L,"07cab5a4beb9a62c5c3c917c633a70748c6bb703075bcff06b92c673f7643bfd","apache-2.0","Huihui MoE 1B/A0.6B · Q4_K_M · 实验")
 fun available(experimental:Boolean)=if(experimental)builtIn+listOf(qwen3Candidate,moeCandidate) else builtIn
 /** Do not trust display labels: online catalog and persisted records may label identical files differently. */
 fun requiresExperimental(spec:ModelSpec)=listOf(qwen3Candidate,moeCandidate).any{
  it.sha256==spec.sha256||(it.repo==spec.repo&&it.revision==spec.revision&&it.file==spec.file)
 }
 fun compatibilityProblem(spec:ModelSpec,experimental:Boolean):String?=
  if(!experimental&&requiresExperimental(spec))"该模型需要支持 Qwen3／Qwen3MoE 的引擎；当前版本不兼容"else null
 data class Advice(val model:ModelSpec?,val context:Int,val threads:Int,val text:String)
 fun recommend(available:Long,total:Long,cores:Int,arm64:Boolean,experimental:Boolean=false):Advice {
  val mib=1024L*1024
  if(!arm64 || available<1200*mib) return Advice(null,512,1,"当前可用内存偏低或不是 ARM64，建议规则模式。释放内存后可重新评估。")
  val model=when{experimental&&available>=4500*mib&&total>=7000*mib->qwen3Candidate;available>=3500*mib&&total>=6000*mib->builtIn[2];available<2000*mib->builtIn[1];else->builtIn[0]}
  val large=if(model==qwen3Candidate) "实验版1.7B；需设备实测，非正式兼容承诺。" else if(model==builtIn[2]) "优先中文人物对话与历史叙事质量；若延迟或发热过高，降级0.5B。" else "优先控制内存，暂不推荐更大的模型。"
  return Advice(model,if(available>=4000*mib) 2048 else if(available>=2000*mib) 1024 else 512,cores.coerceIn(1,4),"按当前内存建议 ${model.label}。$large 此建议不代表已测得的手机速度或叙事质量。")
 }
}

/** Source selection is per candidate: unsupported persisted preferences fall back to auto. */
object ModelSourcePolicy {
 fun supportsModelScope(spec:ModelSpec)=spec.repo in setOf("Qwen/Qwen2.5-0.5B-Instruct-GGUF","Qwen/Qwen2.5-1.5B-Instruct-GGUF")
 fun supports(spec:ModelSpec,source:String)=when(source){ "auto","hf-mirror","huggingface"->true; "modelscope"->supportsModelScope(spec); else->false }
 fun select(spec:ModelSpec,preferred:String)=if(supports(spec,preferred))preferred else "auto"
}
