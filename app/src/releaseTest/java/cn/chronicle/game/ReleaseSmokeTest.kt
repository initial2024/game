package cn.chronicle.game

import android.app.Activity
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Black-box release tests intentionally never reference obfuscated game/core classes. */
private fun reportPhysicalEvidence(marker:String) {
 val nonce=InstrumentationRegistry.getArguments().getString("chronicle_evidence_nonce")?:return
 require(nonce.matches(Regex("[a-f0-9]{32}")))
 val bundle=android.os.Bundle().apply {putString("chronicle_evidence", "$nonce $marker")}
 InstrumentationRegistry.getInstrumentation().sendStatus(2,bundle)
}

class ReleaseSmokeTest {
 private val ins get()=InstrumentationRegistry.getInstrumentation()
 private val ctx get()=ins.targetContext
 private val device get()=UiDevice.getInstance(ins)
 internal fun until(timeout:Long=20000,stage:String="condition",test:()->Boolean){
  val end=android.os.SystemClock.uptimeMillis()+timeout
  var lastFailure:Throwable?=null
  while(android.os.SystemClock.uptimeMillis()<end){
   if(recoverLauncherAnr("wait-$stage"))continue
   try{if(test())return}catch(e:Exception){lastFailure=e}
   android.os.SystemClock.sleep(150)
  }
  runCatching{device.dumpWindowHierarchy(File(ctx.getExternalFilesDir(null),"release-failure.xml"))}
  println("RELEASE_WAIT_FAILURE stage=$stage package=${device.currentPackageName} cause=${lastFailure?.message}")
  throw IllegalStateException("Release condition timed out: $stage",lastFailure)
 }
 private fun recoverLauncherAnr(stage:String):Boolean{
  val selector=By.res("android","alertTitle").text("Quickstep isn't responding")
  repeat(3){attempt->
   val popup=device.findObject(selector)?:return false
   try{
    check(popup.applicationPackage=="android"){"Unexpected ANR dialog owner"}
    val waitAction=device.findObject(By.res("android","aerr_wait"))
    if(waitAction==null){
     if(!device.hasObject(selector))return false
     android.os.SystemClock.sleep(150)
     return@repeat
    }
    check(waitAction.applicationPackage=="android"){"Unexpected Wait control owner"}
    waitAction.click()
    println("RELEASE_QUICKSTEP_RECOVERY stage=$stage")
    device.waitForIdle(700)
    return true
   }catch(e:androidx.test.uiautomator.StaleObjectException){
    println("RELEASE_QUICKSTEP_STALE_REQUERY stage=$stage attempt=${attempt+1}")
    android.os.SystemClock.sleep(150)
   }
  }
  check(!device.hasObject(selector)){"Persistent Quickstep ANR could not be recovered"}
  return false
 }
 internal fun click(selector:BySelector,scroll:Boolean=true){
  repeat(if(scroll)14 else 1){attempt->
   // Recover only a verified emulator launcher ANR. All actual app controls remain mandatory.
   recoverLauncherAnr("click-$selector-${attempt+1}")
   val node=device.wait(Until.findObject(selector),1000)
   if(node!=null){
    // Compose may replace a UiObject2 between lookup and bounds/click.
    // Recover this specific stale node by finding the SAME required selector again.
    // Do not ignore a missing control or relax the downstream save/map/GGUF assertions.
    val clicked=try {
     if(node.visibleBounds.height()>8){node.click();true}else false
    }catch(e:androidx.test.uiautomator.StaleObjectException){
     println("RELEASE_STALE_NODE_REQUERY attempt=${attempt+1} selector=$selector")
     return@repeat
    }
    if(clicked){device.waitForIdle(500);return}
   }
   if(scroll)device.swipe(device.displayWidth/2,device.displayHeight-140,device.displayWidth/2,230,12)
  }
  device.dumpWindowHierarchy(File(ctx.getExternalFilesDir(null),"release-failure.xml"));error("Missing release control: $selector package=${device.currentPackageName}")
 }
 internal fun click(text:String)=click(By.text(text))
 /**
  * Compose can replace an EditText's accessibility node when the keyboard opens.
  * Requery after focusing and after each write, and verify the actual field value.
  */
 internal fun enterEditText(tag:String,value:String,readyButton:String) {
  val selector=By.res(tag).clazz("android.widget.EditText")
  val timeout=android.os.SystemClock.uptimeMillis()+35000
  var attempt=0
  while(android.os.SystemClock.uptimeMillis()<timeout){
   attempt++
   if(recoverLauncherAnr("edit-$tag-$attempt"))continue
   val node=device.wait(Until.findObject(selector),1000)?:continue
   try{
    if(!node.isEnabled)continue
    node.click()
    val focused=device.wait(Until.findObject(By.res(tag).clazz("android.widget.EditText").focused(true)),1500)?:continue
    focused.text=value
    val deadline=android.os.SystemClock.uptimeMillis()+1800
    while(android.os.SystemClock.uptimeMillis()<deadline){
     if(recoverLauncherAnr("verify-$tag-$attempt"))break
     val observed=device.findObject(selector)?.text
     if(observed==value){
      var imeVisible=false
      ins.runOnMainSync {imeVisible=android.view.inspector.WindowInspector.getGlobalWindowViews().any{it.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())==true}}
      if(imeVisible)device.pressBack()
      if(recoverLauncherAnr("dismiss-ime-$tag-$attempt"))break
      val button=device.wait(Until.findObject(By.text(readyButton)),3000)
      check(button!=null&&button.isEnabled){"Input committed but required action disabled: $readyButton"}
      check(device.findObject(selector)?.text==value){"Input changed after IME dismissal: $tag"}
      println("RELEASE_EDIT_COMMITTED tag=$tag attempt=$attempt")
      return
     }
     android.os.SystemClock.sleep(120)
    }
    println("RELEASE_EDIT_VALUE_NOT_COMMITTED tag=$tag attempt=$attempt")
   }catch(e:androidx.test.uiautomator.StaleObjectException){
    println("RELEASE_EDIT_STALE_REQUERY tag=$tag attempt=$attempt")
   }
  }
  device.dumpWindowHierarchy(File(ctx.getExternalFilesDir(null),"release-failure.xml"))
  println("RELEASE_EDIT_FAILURE tag=$tag attempts=$attempt package=${device.currentPackageName}")
  error("Required release EditText never committed the specified value: $tag")
 }
 /**
  * Retry only a known Android emulator launcher ANR, never conceal application failures.
  * Continue only after the real game welcome control is visible.
  */
 internal fun waitForWelcome() {
  repeat(3) { attempt ->
   val quickstep=device.findObject(By.textContains("Quickstep isn't responding"))
   if(quickstep!=null){
    val waitButton=device.findObject(By.text("Wait"))?:error("Quickstep ANR without a Wait action")
    println("RELEASE_QUICKSTEP_ANR_RECOVERY=${attempt+1}")
    waitButton.click()
    device.waitForIdle(1000)
   }
   val command=device.executeShellCommand("am start -W -n cn.chronicle.shanhe/cn.chronicle.game.MainActivity")
   println("RELEASE_START_ATTEMPT=${attempt+1} status=${command.take(400)}")
   if(device.wait(Until.hasObject(By.text("开启纪年")),15000)) {
    println("RELEASE_WELCOME_VISIBLE=true attempt=${attempt+1}")
    return
   }
   println("RELEASE_WELCOME_MISSING attempt=${attempt+1} currentPackage=${device.currentPackageName}")
  }
  device.dumpWindowHierarchy(File(ctx.getExternalFilesDir(null),"release-failure.xml"))
  val logs=device.executeShellCommand("logcat -d -t 150 -s AndroidRuntime:E ActivityTaskManager:E")
  println("RELEASE_STARTUP_DIAGNOSTICS=\n${logs.takeLast(6000)}")
  error("Game welcome not visible after bounded launcher recovery; package=${device.currentPackageName}")
 }

 internal fun world():JSONObject {
  val db=SQLiteDatabase.openDatabase(ctx.getDatabasePath("chronicle.db").path,null,SQLiteDatabase.OPEN_READONLY)
  return db.use {d->
   val slot=ctx.getSharedPreferences("resume-world",0).getInt("slot",1)
   val length=d.rawQuery("SELECT length(json) FROM saves WHERE slot=?",arrayOf("$slot")).use {it.moveToFirst();it.getInt(0)}
   val out=StringBuilder(length);var offset=1
   while(offset<=length){out.append(d.rawQuery("SELECT substr(json,?,131072) FROM saves WHERE slot=?",arrayOf("$offset","$slot")).use {it.moveToFirst();it.getString(0)});offset+=131072}
   JSONObject(out.toString())
  }
 }
 private fun descendants(v:View):List<WebView>{
  if(v is WebView)return listOf(v)
  return if(v is ViewGroup)(0 until v.childCount).flatMap{descendants(v.getChildAt(it))}else emptyList()
 }
 private fun currentMap():WebView{
  val views=android.view.inspector.WindowInspector.getGlobalWindowViews().flatMap{descendants(it)}.distinct()
  val maps=views.filter{it.isAttachedToWindow&&it.isShown&&it.width>0&&it.height>0&&it.url?.substringBefore('?')=="https://appassets.androidplatform.net/assets/maps/chronicle_world_map.html"}
  check(maps.size==1){"Expected one visible map WebView; found ${maps.size} of ${views.size}"}
  return maps.single()
 }
 internal fun openRegionalMap(){
  click(By.res("nav-2"))
  click(By.res("regional-open-map"))
  until(45000,"regional-map-loaded"){scene().getJSONArray("groups").length()>100}
 }
 internal fun js(code:String):String {
  val latch=CountDownLatch(1);var result="";var failure:Throwable?=null
  ins.runOnMainSync {try{val web=currentMap();web.evaluateJavascript(code){result=it;latch.countDown()}}catch(e:Throwable){failure=e;latch.countDown()}}
  assertTrue(latch.await(15,TimeUnit.SECONDS));failure?.let {throw it};return result
 }
 internal fun scene()=JSONObject(JSONTokener(js("JSON.stringify(ChronicleMap.exportScenario())")).nextValue() as String)
 internal fun screenshot(name:String){val bitmap=ins.uiAutomation.takeScreenshot()!!;val values=android.content.ContentValues().apply {put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,"$name.png");put(android.provider.MediaStore.Images.Media.MIME_TYPE,"image/png");put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,"Pictures/ChronicleCI")};val uri=ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values)!!;ctx.contentResolver.openOutputStream(uri)!!.use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
 @Test fun minifiedReleaseSavesMapNativeCallbacksAndRealGgufStreaming(){
  val external=File(ctx.getExternalFilesDir(null),"qwen.gguf");assertTrue("CI must stage the real GGUF",external.isFile)
  val root=File(ctx.filesDir,"models").apply {mkdirs()};val local=File(root,"active.gguf");external.copyTo(local,true)
  val digest=MessageDigest.getInstance("SHA-256");local.inputStream().use {i->val buffer=ByteArray(65536);while(true){val n=i.read(buffer);if(n<0)break;digest.update(buffer,0,n)}}
  val sha=digest.digest().joinToString(""){"%02x".format(it)}
  // Fixed allowlist: instrumentation may select an independently pinned model, not supply arbitrary hashes.
  val variant=InstrumentationRegistry.getArguments().getString("chronicle_release_model")?:"baseline"
  val expected=when(variant){
   "baseline"->"74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
   "dense"->"d2387ca2dbfee2ffabce7120d3770dadca0b293052bc2f0e138fdc940d9bc7b5"
   "moe"->"07cab5a4beb9a62c5c3c917c633a70748c6bb703075bcff06b92c673f7643bfd"
   else->error("Unknown release model variant")
  }
  assertEquals(expected,sha)
  ctx.getSharedPreferences("inference",0).edit().putString("sha",sha).putBoolean("auto-load-chat",true).putInt("threads",2).putInt("context",512).commit()

  waitForWelcome()
  click("开启纪年");click("地区剧本");click("建立国家");until {world().getJSONObject("chronicle").getBoolean("enabled")}
  assertTrue(world().getJSONObject("sovereign").getJSONObject("guard").getInt("allocated")>0)
  screenshot("release-new-game")
  openRegionalMap()
  val map=scene();assertEquals(171,(0 until map.getJSONArray("groups").length()).count {map.getJSONArray("groups").getJSONObject(it).optString("rank")=="县"})
  js("document.querySelector('#search').click();true")
  until {js("!!document.querySelector('input[type=search]')")=="true"}
  js("(function(){const e=document.querySelector('input[type=search]');e.value='长安县';e.dispatchEvent(new Event('input',{bubbles:true}));return true})()")
  until {js("!!document.querySelector('#panel button.listing[title=\"county-jingji-01\"]')")=="true"}
  js("document.querySelector('#panel button.listing[title=\"county-jingji-01\"]').click();true")
  click("官员")
  enterEditText("release-city-rename-input","长安新县","预览更名 · 5万两")
  click("预览更名 · 5万两");click("确认执行");click("关闭城邑")
  click("▶ 继续")
  until {val ts=world().getJSONArray("towns");(0 until ts.length()).any {ts.getJSONObject(it).optString("name")=="长安新县"}}
  click("Ⅱ 暂停")
  until {scene().getJSONObject("places").getJSONObject("county-jingji-01").getString("name")=="长安新县"}
  screenshot("release-map-saved-city")
  // Stay in the map; never visit the model center or manually load the model.
  click("返回地区列表");click(By.res("regional-open-map"))
  until(45000,"reopened-map-city"){scene().getJSONObject("places").getJSONObject("county-jingji-01").getString("name")=="长安新县"}
  js("document.querySelector('#search').click();true");until {js("!!document.querySelector('input[type=search]')")=="true"}
  js("(function(){const e=document.querySelector('input[type=search]');e.value='长安新县';e.dispatchEvent(new Event('input',{bubbles:true}));return true})()")
  until {js("!!document.querySelector('#panel button.listing[title=\"county-jingji-01\"]')")=="true"}
  js("document.querySelector('#panel button.listing[title=\"county-jingji-01\"]').click();true")
  click("官员");click("与地方官交谈")
  until(20000,"character-model-auto-load-status"){
   val node=device.findObject(By.res("character-model-status"))
   node?.text?.contains("发送时自动加载本地 AI")==true
  }
  enterEditText("release-character-chat-input","你近来是否安好","发送对话");click("发送对话")
  until(210000){device.hasObject(By.textContains("本地模型回复 ·"))}
  screenshot("release-real-county-chat")
  val db=SQLiteDatabase.openDatabase(ctx.getDatabasePath("chronicle.db").path,null,SQLiteDatabase.OPEN_READONLY)
  db.use {d->assertTrue(d.rawQuery("SELECT content FROM dialogues WHERE role='assistant' AND source='model'",null).use {it.moveToFirst()&&it.getString(0).isNotBlank()})}
  println("RELEASE_MINIFIED_MAP_DATABASE_AND_REAL_MODEL_CHAT=true AUTO_LOAD_ON_FIRST_SEND=true model=$variant sha=$sha")
  reportPhysicalEvidence("REAL_MODEL_CHAT model=$variant sha=$sha")
 }
}

class ReleaseRestoreTest {
 @Test fun savedCountyAndMapSurviveFullProcessRestart(){
  val h=ReleaseSmokeTest();val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val towns=h.world().getJSONArray("towns");assertTrue((0 until towns.length()).any {towns.getJSONObject(it).optString("name")=="长安新县"})
  println(UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).executeShellCommand("am start -W -n cn.chronicle.shanhe/cn.chronicle.game.MainActivity"))
  h.openRegionalMap()
  h.until {h.scene().getJSONObject("places").getJSONObject("county-jingji-01").getString("name")=="长安新县"}
  h.screenshot("release-restarted-map")
  println("RELEASE_FULL_PROCESS_RESTART_MAP_PERSISTENCE=true")
  reportPhysicalEvidence("MAP_RESTART_PASS")
 }
}
