package cn.chronicle.game

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** Isolated model directories: never modify an installed model or another save. */
class AutoLoadChatTest {
 private fun isolated(block:(ModelManager,File,Context)->Unit) {
  val base=InstrumentationRegistry.getInstrumentation().targetContext
  val id="autoload-test-${UUID.randomUUID()}"
  val root=File(base.cacheDir,id).apply{mkdirs()}
  val context=object:ContextWrapper(base){
   override fun getFilesDir()=root
   override fun getSharedPreferences(name:String,mode:Int)=base.getSharedPreferences("$id-$name",mode)
  }
  val manager=ModelManager(context)
  try {block(manager,root,context)}finally{runBlocking{withTimeout(10000){manager.close().join()}};root.deleteRecursively();base.deleteSharedPreferences("$id-inference")}
 }
 @Test fun staleDownloadCompletionCannotUnlockNewSession(){
  val previous=ModelTransfer.state.value
  try{
   val first=ModelTransfer.State(serial=41,working=true,message="old")
   val next=ModelTransfer.State(serial=42,working=true,message="new")
   ModelTransfer.state.value=next
   ModelTransfer.finish(41,first.copy(completed=true))
   assertEquals(next,ModelTransfer.state.value)
   ModelTransfer.finish(42,next.copy(completed=true))
   assertFalse(ModelTransfer.state.value.working);assertTrue(ModelTransfer.state.value.completed)
   ModelTransfer.finish(42,next.copy(completed=false))
   assertTrue(ModelTransfer.state.value.completed)
  }finally{ModelTransfer.state.value=previous}
 }
 @Test fun missingInstalledModelExplainsTemplateAndNeverDownloads()=isolated {manager,_,_->
  assertTrue(manager.autoLoadOnChat)
  val error=runBlocking {runCatching{manager.ensureLoadedForChat()}.exceptionOrNull()}
  assertTrue(error?.message.orEmpty().contains("尚未安装模型"))
  assertFalse(manager.state.value.loaded);assertFalse(manager.state.value.working)
  assertFalse(manager.state.value.loading);assertFalse(manager.state.value.exists)
 }
 @Test fun disabledAutomaticLoadIsExplicitAndPersisted()=isolated {manager,_,context->
  manager.autoLoadOnChat=false
  assertFalse(context.getSharedPreferences("inference",0).getBoolean("auto-load-chat",true))
  val error=runBlocking {runCatching{manager.ensureLoadedForChat()}.exceptionOrNull()}
  assertTrue(error?.message.orEmpty().contains("已关闭发送时自动加载"))
  assertFalse(manager.state.value.working)
 }
 @Test fun modifiedGgufRejectedBeforeNativeLoadAndErrorRetained()=isolated {manager,root,context->
  val file=File(root,"models/active.gguf")
  file.writeBytes(ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).putInt(0x46554747).putInt(3).putLong(1).putLong(1).array())
  context.getSharedPreferences("inference",0).edit().putString("sha","invalid").commit()
  val error=runBlocking {runCatching{manager.ensureLoadedForChat()}.exceptionOrNull()}
  assertTrue(error?.message.orEmpty().contains("模型已被修改或损坏"))
  assertTrue(manager.state.value.status.contains("重新下载或导入"))
  assertTrue(file.isFile);assertFalse(manager.isLoaded);assertFalse(manager.state.value.loading)
 }
 @Test fun installTransactionReplacesModelAndRestoresInterruptedPreviousFile()=isolated {_,root,context->
  val dir=File(root,"models");val active=File(dir,"active.gguf");val candidate=File(dir,"import.part")
  val prefs=context.getSharedPreferences("inference",0)
  active.writeText("old model");val oldHash=ModelManager.hash(active)
  assertTrue(prefs.edit().putString("sha",oldHash).putString("active","old").commit())
  val journal=org.json.JSONObject().put("hadOld",true).put("sha",oldHash).put("active","old").put("active-spec",org.json.JSONObject.NULL)
  assertTrue(prefs.edit().putString("model-install-journal-v1",journal.toString()).commit())
  assertTrue(active.renameTo(File(dir,"active.previous.gguf")))
  active.writeText("interrupted new")
  ModelInstallStore.recover(context)
  assertEquals("old model",active.readText());assertEquals(oldHash,prefs.getString("sha",null))
  assertFalse(File(dir,"active.previous.gguf").exists())
  candidate.writeText("verified new");val hash=ModelManager.hash(candidate)
  ModelInstallStore.install(context,candidate,hash,"new",null)
  assertEquals("verified new",active.readText());assertEquals(hash,prefs.getString("sha",null))
  assertFalse(prefs.contains("model-install-journal-v1"));assertFalse(File(dir,"active.previous.gguf").exists())
  candidate.writeText("bad digest")
  assertTrue(runCatching{ModelInstallStore.install(context,candidate,"invalid","bad",null)}.isFailure)
  assertEquals("verified new",active.readText())
 }
 @Test fun cancellationInterruptsChecksumAndKeepsInstalledFile()=isolated {manager,root,context->
  val file=File(root,"models/active.gguf")
  RandomAccessFile(file,"rw").use {it.write(ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).putInt(0x46554747).putInt(3).putLong(1).putLong(1).array());it.setLength(64L*1024*1024)}
  context.getSharedPreferences("inference",0).edit().putString("sha","deliberately invalid; cancelled before validation").commit()
  runBlocking {
   val job=launch(Dispatchers.Default){manager.ensureLoadedForChat()}
   withTimeout(10000){manager.state.first {it.loading}}
   manager.cancel();withTimeout(10000){job.join()};assertTrue(job.isCancelled)
  }
  assertTrue(file.isFile);assertEquals(64L*1024*1024,file.length())
  assertFalse(manager.state.value.working);assertFalse(manager.state.value.loading);assertFalse(manager.isLoaded)
  assertTrue(manager.state.value.status.contains("加载已取消"))
 }
 @Test fun newlyStagedModelIsReflectedWithoutLoading()=isolated {manager,root,_->
  val file=File(root,"models/active.gguf")
  assertFalse(manager.state.value.exists)
  file.writeText("staged fixture")
  manager.refreshInstalled()
  assertTrue(manager.state.value.exists)
  assertFalse(manager.isLoaded)
  assertFalse(manager.state.value.loading)
  assertTrue(file.delete())
  manager.refreshInstalled()
  assertFalse(manager.state.value.exists)
 }

 @Test fun closedManagerCannotStartNewLoadAndCleanupIsIdempotent()=isolated {manager,_,_->
  val first=manager.close()
  assertSame(first,manager.close())
  runBlocking{withTimeout(10000){first.join()}}
  assertFalse(manager.isLoaded)
  val error=runBlocking{runCatching{manager.ensureLoadedForChat()}.exceptionOrNull()}
  assertTrue(error?.message.orEmpty().contains("模型会话已关闭"))
  assertFalse(manager.state.value.working)
 }

}
