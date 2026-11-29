package cn.chronicle.game

import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import cn.chronicle.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Real network + foreground service, with OS input and no Compose virtual frame clock.
 * The test must never clear or operate on a player's physical device. */
@RunWith(AndroidJUnit4::class)
class OnlineModelTransferTest {
 private val ins get()=InstrumentationRegistry.getInstrumentation()
 private val device get()=UiDevice.getInstance(ins)
 private fun waitFor(timeout:Long,stage:String,test:()->Boolean){
  println("ONLINE_TRANSFER_STAGE=$stage")
  val end=SystemClock.elapsedRealtime()+timeout
  while(SystemClock.elapsedRealtime()<end){
   if(test())return
   SystemClock.sleep(150)
  }
  runCatching {device.dumpWindowHierarchy(File(ins.targetContext.getExternalFilesDir(null),"online-transfer-failure.xml"))}
  error("Online transfer timeout: $stage")
 }
 private fun node(selector:BySelector):UiObject2?=try{device.findObject(selector)}catch(_:StaleObjectException){null}
 private fun checkNode(tag:String,stage:String,predicate:(UiObject2)->Boolean){
  waitFor(15000,stage){try{node(By.res(tag))?.let(predicate)==true}catch(_:StaleObjectException){false}}
 }
 private fun click(selector:BySelector,scroll:Boolean=false){
  val deadline=SystemClock.elapsedRealtime()+30000
  var attempts=0
  while(SystemClock.elapsedRealtime()<deadline){
   val n=node(selector)
   try{if(n!=null&&n.isEnabled&&n.visibleBounds.height()>8){n.click();return}}catch(_:StaleObjectException){}
   if(scroll){
    val down=attempts%24<12
    val bounds=try{node(By.res("model-center-scroll"))?.visibleBounds}catch(_:StaleObjectException){null}
    val top=bounds?.let{it.top+it.height()/5}?:device.displayHeight/4
    val bottom=bounds?.let{it.bottom-it.height()/5}?:device.displayHeight*3/4
    val x=bounds?.centerX()?:device.displayWidth/2
    if(bottom-top>20)device.swipe(x,if(down)bottom else top,x,if(down)top else bottom,12)
   }
   attempts++
   SystemClock.sleep(250)
  }
  runCatching {device.dumpWindowHierarchy(File(ins.targetContext.getExternalFilesDir(null),"online-transfer-failure.xml"))}
  error("Missing required online transfer control: $selector")
 }
 private fun tag(value:String,scroll:Boolean=false)=click(By.res(value),scroll)
 @Test fun consentPauseResumeVerifyInstallAndAutoLoad(){
  val args=InstrumentationRegistry.getArguments()
  assertTrue("Isolated x86_64 CI emulator required",args.getString("ci_emulator")=="true"&&android.os.Build.SUPPORTED_ABIS.contains("x86_64"))
  val variant=args.getString("chronicle_release_model")?:"baseline"
  val spec=when(variant){"baseline"->ModelCatalog.builtIn.first();"dense"->ModelCatalog.qwen3Candidate;"moe"->ModelCatalog.moeCandidate;else->error("Unsupported transfer test model")}
  assertNull(ModelCatalog.compatibilityProblem(spec,BuildConfig.EXPERIMENTAL_ENGINE))
  ActivityScenario.launch(MainActivity::class.java).use {scenario->
   lateinit var vm:GameViewModel
   scenario.onActivity {vm=ViewModelProvider(it)[GameViewModel::class.java];vm.models.threads=2;vm.models.contextLimit=512}
   val manager=vm.models
   val root=File(ins.targetContext.filesDir,"models")
   val active=File(root,"active.gguf");val part=File(root,"qwen.part")
   assertFalse("Requires clean isolated model storage",active.exists()||part.exists())
   waitFor(30000,"ready"){vm.state.value.ready}
   scenario.onActivity {if(vm.state.value.world==null)vm.newGame("模型下载验收","景衡","综合发展","标准","1847")}
   waitFor(30000,"world-created"){vm.state.value.world!=null&&!vm.state.value.busy}
   scenario.onActivity {if(!vm.state.value.paused)vm.toggleClock()}
   tag("nav-3")
   click(By.text("模型"))
   click(By.text("搜索、下载与管理模型"),true)
   waitFor(15000,"model-center-visible"){node(By.res("model-center-scroll"))!=null}
   tag("model-choice-"+spec.sha256.take(12),true)
   fun consent(){
    checkNode("model-install-confirm","consent-required"){!it.isEnabled}
    tag("model-install-source-huggingface",true)
    checkNode("model-install-autoload","auto-load-default"){it.isCheckable&&it.isChecked}
    tag("model-install-consent")
    checkNode("model-install-confirm","consent-confirmed"){it.isEnabled}
    tag("model-install-confirm")
   }
   consent()
   waitFor(120000,"download-started"){ModelTransfer.state.value.working&&part.length()>1048576L}
   tag("model-download-pause",true)
   waitFor(60000,"download-paused"){!ModelTransfer.state.value.working&&manager.state.value.paused}
   val offset=part.length()
   assertTrue("Must preserve incomplete verified prefix",offset in 1 until spec.bytes)
   assertFalse(active.exists())
   assertEquals(spec.sha256,manager.pendingDownload()?.sha256)
   tag("resume-pending-model",true)
   consent()
   waitFor(900000,"download-finished"){ModelTransfer.state.value.completed||(!ModelTransfer.state.value.working&&ModelTransfer.state.value.message.contains("失败"))}
   val transfer=ModelTransfer.state.value
   assertTrue("Download failed: "+transfer.message,transfer.completed)
   assertTrue("Server must honor a nonzero resumed range",transfer.verifiedResumeOffset>=offset)
   assertEquals(spec.bytes,active.length());assertEquals(spec.sha256,ModelManager.hash(active))
   assertEquals(spec.sha256,manager.installedDownload()?.sha256)
   assertFalse(part.exists())
   waitFor(180000,"auto-load"){manager.isLoaded||(!manager.state.value.working&&manager.state.value.status.contains("失败"))}
   assertTrue("Auto-load failed: "+manager.state.value.status,manager.isLoaded)
   println("REAL_ONLINE_MODEL_INSTALL=true variant=$variant resumed="+transfer.verifiedResumeOffset+" bytes="+spec.bytes+" AUTO_LOAD=true")
  }
 }
}
