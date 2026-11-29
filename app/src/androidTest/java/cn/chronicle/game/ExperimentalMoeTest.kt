package cn.chronicle.game
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.chronicle.core.GgufPreflight
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ExperimentalMoeTest {
 @Test fun actualMoeInference(){
  assertTrue(BuildConfig.EXPERIMENTAL_ENGINE)
  val root=InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
  val f=File(root,"moe.gguf")
  val manifest=JSONObject(File(root,"moe-manifest.json").readText())
  val spec=cn.chronicle.core.ModelCatalog.moeCandidate
  spec.verify()
  assertTrue(spec in cn.chronicle.core.ModelCatalog.available(true))
  assertFalse(spec in cn.chronicle.core.ModelCatalog.available(false))
  assertEquals(spec.repo,manifest.getString("repo"));assertEquals(spec.revision,manifest.getString("revision"));assertEquals(spec.file,manifest.getString("file"));assertEquals(spec.sha256,manifest.getString("sha256"));assertEquals(spec.bytes,manifest.getLong("bytes"))
  assertEquals(manifest.getLong("bytes"),f.length())
  assertEquals(manifest.getString("sha256"),ModelManager.hash(f))
  val meta=GgufPreflight.inspect(f)
  assertEquals("qwen3moe",meta.architecture)
  try{
   val start=System.nanoTime()
   assertTrue(NativeBridge.load(f.path,2,512))
   val prompt=NativeBridge.formatChat(arrayOf("system","user"),arrayOf("You are a fictional historian. Answer briefly.".toByteArray(),"Say hello.".toByteArray()),"auto")
   val reply=NativeBridge.generate(prompt,48,180000).toString(Charsets.UTF_8)
   assertTrue(reply.isNotBlank())
   val zh=NativeBridge.formatChat(arrayOf("system","user"),arrayOf("你是架空历史游戏史官。".toByteArray(),"请用中文说一句问候。".toByteArray()),"auto")
   val chinese=NativeBridge.generate(zh,48,180000).toString(Charsets.UTF_8)
   val memory=android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(memory)
   println("EXPERIMENTAL_MOE architecture=${meta.architecture} bytes=${meta.fileBytes} elapsed_ms=${(System.nanoTime()-start)/1000000} pss_kib=${memory.totalPss} chinese=${chinese.any{it in '\u4e00'..'\u9fff'}}")
   var callback=false
   val cancelled=runCatching{NativeBridge.generateStreaming(prompt,64,180000,NativeTokenSink{callback=true;NativeBridge.cancel()})}
   assertTrue(callback&&cancelled.isFailure)
   assertTrue(NativeBridge.generate(prompt,16,180000).isNotEmpty())
  }finally{NativeBridge.unload()}
 }
}
