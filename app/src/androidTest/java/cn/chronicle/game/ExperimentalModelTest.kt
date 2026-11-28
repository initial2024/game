package cn.chronicle.game

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.chronicle.core.ModelCatalog
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ExperimentalModelTest {
 @Test fun baselineDenseModel()=verify(ModelCatalog.builtIn.first(),"baseline.gguf")
 @Test fun qwen3DenseModel()=verify(ModelCatalog.qwen3Candidate,"candidate.gguf")
 private fun verify(spec:cn.chronicle.core.ModelSpec,fileName:String){
  assertTrue("Must use the experimental engine",BuildConfig.EXPERIMENTAL_ENGINE)
  val root=InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
  println("EXPERIMENTAL_MODEL_START=${spec.repo}")
  run {
   val f=File(root,fileName)
   assertEquals(spec.bytes,f.length())
   assertEquals(spec.sha256,ModelManager.hash(f))
   ModelManager.checkHeader(f)
   val start=System.nanoTime()
   try{
    assertTrue(NativeBridge.load(f.path,2,512))
    val prompt=NativeBridge.formatChat(arrayOf("system","user"),arrayOf("你是架空历史游戏的史官。只用中文简短回答。".toByteArray(),"请说一句问候。".toByteArray()),"auto")
    val formatted=prompt.toString(Charsets.UTF_8)
    if(spec==ModelCatalog.qwen3Candidate)assertTrue(formatted.endsWith("<think>\n\n</think>\n\n"))
    assertTrue(NativeBridge.countTokens(prompt)+72<512)
    val before=System.nanoTime()
    val reply=NativeBridge.generate(prompt,16,300000).toString(Charsets.UTF_8)
    assertTrue("Chinese reply required: "+reply,reply.any{it in '\u4e00'..'\u9fff'})
    assertFalse(reply.contains("<think>"))
    val memory=android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(memory)
    println("EXPERIMENTAL_MODEL=${spec.repo} load_and_run_ms=${(System.nanoTime()-start)/1000000} generation_ms=${(System.nanoTime()-before)/1000000} pss_kib=${memory.totalPss}")
    var callback=false
    val cancelled=runCatching{NativeBridge.generateStreaming(prompt,16,300000,NativeTokenSink{callback=true;NativeBridge.cancel()})}
    assertTrue("Native cancellation must follow a real progress callback",callback&&cancelled.isFailure)
    assertTrue(NativeBridge.generate(prompt,8,300000).isNotEmpty())
   }finally{NativeBridge.unload()}
  }
 }
}
