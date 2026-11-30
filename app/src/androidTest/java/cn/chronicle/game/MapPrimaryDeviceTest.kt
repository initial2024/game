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
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android frame scheduling: no Compose virtual clock on the WebView owner. */
@RunWith(AndroidJUnit4::class)
class MapPrimaryDeviceTest {
 @Test fun mapIsPrimaryAndOccupiesViewport(){
  val ins=InstrumentationRegistry.getInstrumentation()
  val device=UiDevice.getInstance(ins)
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
   fun verifyViewport(){
    waitFor("map-ready"){mapReady()}
    scenario.onActivity{activity->
     val bounds=JSONObject(activity.mapController!!.boundsForTest())
     val screen=activity.resources.displayMetrics.heightPixels
     assertTrue("Map must occupy substantial viewport: "+bounds,bounds.getInt("height")>screen*.40f&&bounds.getInt("width")>0)
    }
    assertTrue(device.wait(Until.hasObject(By.res("world-map-web")),10000))
   }
   fun nav(tag:String){
    val node=device.wait(Until.findObject(By.res(tag)),15000)?:error("Missing navigation: $tag")
    assertTrue(node.isEnabled);node.click()
   }
   verifyViewport()
   nav("nav-0")
   waitFor("map-released",10000){var gone=false;scenario.onActivity{gone=it.mapController==null};gone}
   nav("nav-4")
   verifyViewport()
   println("MAP_PRIMARY_REAL_ANDROID_FRAME_PASS=true")
  }
 }
}
