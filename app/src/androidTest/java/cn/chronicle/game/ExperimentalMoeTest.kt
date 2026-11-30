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
 @Test fun actualMoeThroughInstalledModelManager(){
  assertTrue(BuildConfig.EXPERIMENTAL_ENGINE)
  val base=InstrumentationRegistry.getInstrumentation().targetContext
  val root=File(base.cacheDir,"moe-manager-test").apply{deleteRecursively();mkdirs()}
  val context=object:android.content.ContextWrapper(base){
   override fun getFilesDir()=root
   override fun getSharedPreferences(name:String,mode:Int)=base.getSharedPreferences("moe-manager-test-"+name,mode)
  }
  val spec=cn.chronicle.core.ModelCatalog.moeCandidate
  val source=File(base.getExternalFilesDir(null),"moe.gguf")
  val manager=ModelManager(context)
  try{
   val staged=File(root,"models/import.part");source.copyTo(staged,overwrite=true)
   assertEquals(spec.bytes,staged.length());assertEquals(spec.sha256,ModelManager.hash(staged))
   ModelInstallStore.install(context,staged,spec.sha256,spec.label,spec)
   manager.refreshInstalled();manager.contextLimit=512;manager.threads=2
   assertEquals(spec,manager.installedDownload())
   kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO){
    manager.ensureLoadedForChat()
    assertTrue(manager.isLoaded)
    val card=cn.chronicle.core.GlobalRoleCard("a","史官","架空古代，青川国，史官名陈明。",name="陈明")
    val firstStart=android.os.SystemClock.elapsedRealtime()
    println("EXPERIMENTAL_MOE_MANAGER_STAGE=first-chat")
    val first=manager.globalChat(card,"请简短自我介绍")
    println("EXPERIMENTAL_MOE_MANAGER_FIRST_MS="+(android.os.SystemClock.elapsedRealtime()-firstStart))
    assertTrue(first.isNotBlank())
    val history=listOf(cn.chronicle.core.GlobalChatTurn(1000,"请简短自我介绍",first,"本地AI"))
    val secondStart=android.os.SystemClock.elapsedRealtime()
    println("EXPERIMENTAL_MOE_MANAGER_STAGE=second-chat")
    val second=manager.globalChat(card.copy(history=history),"刚才你介绍的身份是什么？")
    println("EXPERIMENTAL_MOE_MANAGER_SECOND_MS="+(android.os.SystemClock.elapsedRealtime()-secondStart))
    assertTrue(second.isNotBlank())
    println("EXPERIMENTAL_MOE_APP_MANAGER_INSTALL_LOAD_CHAT=true rounds=2")
   }
  }finally{
   kotlinx.coroutines.runBlocking{manager.close().join()}
   assertFalse(manager.isLoaded)
   root.deleteRecursively();base.deleteSharedPreferences("moe-manager-test-inference")
  }
 }

}
