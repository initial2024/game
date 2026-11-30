package cn.chronicle.game

import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import cn.chronicle.core.EraRules
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android frame scheduling: no Compose virtual clock on the WebView owner. */
@RunWith(AndroidJUnit4::class)
class MapPrimaryDeviceTest {
 @Test fun mapIsPrimaryAndOccupiesViewport(){
  val ins=InstrumentationRegistry.getInstrumentation()
  val device=UiDevice.getInstance(ins)
  val report=File(ins.targetContext.getExternalFilesDir(null),"map-primary-report").apply {
   check(!exists()||isDirectory);mkdirs()
  }
  fun screenshot(name:String){
   val bitmap=ins.uiAutomation.takeScreenshot()?:error("No device screenshot")
   try{File(report,"$name.png").outputStream().use {assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))}}finally{bitmap.recycle()}
  }
  ActivityScenario.launch(MainActivity::class.java).use {scenario->
   lateinit var vm:GameViewModel
   scenario.onActivity{vm=ViewModelProvider(it)[GameViewModel::class.java]}
   fun waitFor(stage:String,timeout:Long=30000,predicate:()->Boolean){
    val deadline=SystemClock.elapsedRealtime()+timeout
    while(SystemClock.elapsedRealtime()<deadline){if(predicate())return;SystemClock.sleep(120)}
    error("Map primary test timeout: $stage")
   }
   waitFor("ready"){vm.state.value.ready}
   scenario.onActivity{if(vm.state.value.world==null)vm.newGame("地图主页验收","君主","综合发展","标准","1847",setting=EraRules.ANCIENT)}
   waitFor("world"){vm.state.value.world!=null&&!vm.state.value.busy}
   scenario.onActivity{if(!vm.state.value.paused)vm.toggleClock()}
   fun mapReady():Boolean{
    var result=false
    scenario.onActivity{activity->
     val c=activity.mapController
     result=c!=null&&c.readyRevision==vm.state.value.world?.revision&&c.readySceneId=="game-slot-"+vm.state.value.slot
    }
    return result
   }
   fun verifyViewport(stage:String){
    waitFor("map-ready-$stage"){mapReady()}
    val latch=CountDownLatch(1)
    var native=JSONObject()
    var raw=""
    scenario.onActivity{activity->
     val controller=checkNotNull(activity.mapController)
     native=JSONObject(controller.visibleBoundsForTest())
     native.put("screenHeight",activity.resources.displayMetrics.heightPixels)
     File(report,"$stage-native.json").writeText(native.toString())
     assertTrue("Map must be actually visible: "+native,native.getBoolean("visible"))
     assertTrue("Map must occupy substantial viewport: "+native,native.getInt("height")>native.getInt("screenHeight")*.40f&&native.getInt("width")>0)
     assertEquals("https://appassets.androidplatform.net/assets/maps/chronicle_world_map.html",native.getString("url").substringBefore('?'))
     controller.evaluateForTest("(function(){const e=document.querySelector('#map');const r=e&&e.getBoundingClientRect();return JSON.stringify({scene:ChronicleMap.exportScenario().id,width:r?r.width:0,height:r?r.height:0,error:window.__mapRenderError||null,visible:!!e&&getComputedStyle(e).visibility!=='hidden'&&getComputedStyle(e).display!=='none'});})()"){raw=it;latch.countDown()}
    }
    assertTrue("Map DOM evaluation timeout: $stage",latch.await(15,TimeUnit.SECONDS))
    File(report,"$stage-dom-raw.txt").writeText(raw)
    val dom=JSONObject(JSONTokener(raw).nextValue() as String)
    assertEquals("game-slot-"+vm.state.value.slot,dom.getString("scene"))
    assertTrue("Map rendering error: "+dom,dom.isNull("error")&&dom.getBoolean("visible")&&dom.getDouble("width")>0&&dom.getDouble("height")>0)
    assertEquals(ins.targetContext.packageName,device.currentPackageName)
    screenshot(stage)
    println("MAP_PRIMARY_VIEWPORT stage=$stage native=$native dom=$dom")
   }
   fun nav(tag:String){
    val node=device.wait(Until.findObject(By.res(tag)),15000)?:error("Missing navigation: $tag")
    assertTrue(node.isEnabled);node.click()
   }
   try {
    verifyViewport("initial")
    nav("nav-0")
    waitFor("map-released",10000){var gone=false;scenario.onActivity{gone=it.mapController==null};gone}
    nav("nav-4")
    verifyViewport("returned")
    println("MAP_PRIMARY_REAL_ANDROID_FRAME_PASS=true")
   }catch(t:Throwable){
    runCatching{screenshot("failure")}
    runCatching{device.dumpWindowHierarchy(File(report,"failure.xml"))}
    throw t
   }
  }
 }
}
