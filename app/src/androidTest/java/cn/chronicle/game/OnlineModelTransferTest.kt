package cn.chronicle.game

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.chronicle.core.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Real network + actual foreground service. Only run on an isolated CI emulator, never player data. */
@RunWith(AndroidJUnit4::class)
class OnlineModelTransferTest {
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Test fun consentPauseResumeVerifyInstallAndAutoLoad(){
  val args=InstrumentationRegistry.getArguments()
  assumeTrue(args.getString("ci_emulator")=="true"&&android.os.Build.SUPPORTED_ABIS.contains("x86_64"))
  val variant=args.getString("chronicle_release_model")?:"baseline"
  val spec=when(variant){"baseline"->ModelCatalog.builtIn.first();"dense"->ModelCatalog.qwen3Candidate;"moe"->ModelCatalog.moeCandidate;else->error("Unsupported transfer test model")}
  assertNull(ModelCatalog.compatibilityProblem(spec,BuildConfig.EXPERIMENTAL_ENGINE))
  val vm=ViewModelProvider(compose.activity)[GameViewModel::class.java]
  val manager=vm.models
  val root=File(compose.activity.filesDir,"models")
  val active=File(root,"active.gguf");val part=File(root,"qwen.part")
  assertFalse("Requires clean isolated model storage",active.exists()||part.exists())
  compose.waitUntil(30000){vm.state.value.ready}
  manager.threads=2;manager.contextLimit=512
  if(vm.state.value.world==null){compose.runOnIdle{vm.newGame("模型下载验收","景衡","综合发展","标准","1847")}}
  compose.waitUntil(30000){vm.state.value.world!=null&&!vm.state.value.busy}
  if(!vm.state.value.paused)compose.runOnIdle{vm.toggleClock()}
  compose.onNodeWithTag("nav-3").performClick()
  compose.onNodeWithText("模型",useUnmergedTree=true).performClick()
  compose.onNodeWithText("搜索、下载与管理模型").performScrollTo().performClick()
  compose.onNodeWithTag("model-choice-"+spec.sha256.take(12)).performScrollTo().performClick()
  fun consent(){
   compose.onNodeWithTag("model-install-confirm").assertIsNotEnabled()
   compose.onNodeWithTag("model-install-source-huggingface").performScrollTo().performClick()
   compose.onNodeWithTag("model-install-autoload").assertIsOn()
   compose.onNodeWithTag("model-install-consent").assertIsDisplayed().performClick()
   compose.onNodeWithTag("model-install-confirm").assertIsEnabled().performClick()
  }
  consent()
  compose.waitUntil(120000){ModelTransfer.state.value.working&&part.length()>1048576L}
  compose.onNodeWithTag("model-download-pause").performClick()
  compose.waitUntil(60000){!ModelTransfer.state.value.working&&manager.state.value.paused}
  val offset=part.length()
  assertTrue("Must preserve incomplete verified prefix",offset in 1 until spec.bytes)
  assertFalse(active.exists())
  assertEquals(spec.sha256,manager.pendingDownload()?.sha256)
  compose.onNodeWithTag("resume-pending-model").assertIsDisplayed().performClick()
  consent()
  compose.waitUntil(900000){ModelTransfer.state.value.completed||(!ModelTransfer.state.value.working&&ModelTransfer.state.value.message.contains("失败"))}
  val transfer=ModelTransfer.state.value
  assertTrue("Download failed: "+transfer.message,transfer.completed)
  assertTrue("Server must honor a nonzero resumed range",transfer.verifiedResumeOffset>=offset)
  assertEquals(spec.bytes,active.length());assertEquals(spec.sha256,ModelManager.hash(active))
  assertEquals(spec.sha256,manager.installedDownload()?.sha256)
  assertFalse(part.exists())
  compose.waitUntil(180000){manager.isLoaded||(!manager.state.value.working&&manager.state.value.status.contains("失败"))}
  assertTrue("Auto-load failed: "+manager.state.value.status,manager.isLoaded)
  println("REAL_ONLINE_MODEL_INSTALL=true variant=$variant resumed=${transfer.verifiedResumeOffset} bytes=${spec.bytes} AUTO_LOAD=true")
 }
}
