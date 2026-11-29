package cn.chronicle.game

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.chronicle.core.ChronicleEngine
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChronicleClockUiTest {
 @get:Rule val compose = createAndroidComposeRule<MainActivity>()

 @Test fun visibleClockReflectsCommittedGameDays() {
  val vm = ViewModelProvider(compose.activity)[GameViewModel::class.java]
  fun await(label:String,condition:()->Boolean){
   try{compose.waitUntil(15000,condition)}catch(e:ComposeTimeoutException){
    val ui=vm.state.value
    println("CLOCK_TEST_FAILURE stage=$label day=${ui.world?.day} revision=${ui.world?.revision} paused=${ui.paused} committing=${ui.clockCommitting} busy=${ui.busy} message=${ui.message}")
    throw e
   }
  }
  compose.waitUntil(30000) { vm.state.value.ready && !vm.state.value.busy }
  if(vm.state.value.world == null) {
   vm.newGame("时间显示测试","景衡","综合发展","标准","1847", guided=false)
   compose.waitUntil(15000) { vm.state.value.world != null && !vm.state.value.busy }
  }
  compose.onNodeWithTag("nav-0").performClick()
  val w = requireNotNull(vm.state.value.world)
  compose.onNodeWithTag("clock-date").assertExists()
  compose.onNodeWithTag("clock-day").assertExists()
  if(!ChronicleEngine.needsPause(w) && !w.ended) {
   // Manual step must commit exactly one authoritative day and preserve paused state.
   if(!vm.state.value.paused) compose.onNodeWithTag("clock-toggle").performClick()
   await("pause committed"){vm.state.value.paused&&!vm.state.value.clockCommitting&&!vm.state.value.busy}
   val stepBefore = requireNotNull(vm.state.value.world).day
   compose.onNodeWithTag("clock-step").assertIsEnabled().performClick()
   await("exactly one manual day"){vm.state.value.world?.day==stepBefore+1&&!vm.state.value.busy&&!vm.state.value.clockCommitting}
   compose.onNodeWithTag("clock-day").assertTextEquals("总第${stepBefore+2}日")
   assertTrue(vm.state.value.paused)
   // If the step triggers a mandatory new bulletin, the clock must remain paused.
   if(ChronicleEngine.needsPause(requireNotNull(vm.state.value.world))) {
    compose.onNodeWithTag("clock-status").assertExists()
    return
   }
   val before = requireNotNull(vm.state.value.world).day
   compose.onNodeWithTag("clock-toggle").assertIsEnabled().performClick()
   await("automatic day"){(vm.state.value.world?.day?:before)>before}
   if(!vm.state.value.paused) compose.onNodeWithTag("clock-toggle").performClick()
   await("automatic pause committed"){vm.state.value.paused&&!vm.state.value.clockCommitting&&!vm.state.value.busy}
   compose.waitForIdle()
   val latest = requireNotNull(vm.state.value.world)
   assertTrue(latest.day > before)
   compose.onNodeWithTag("clock-date").assertTextEquals(latest.date)
   compose.onNodeWithTag("clock-day").assertTextEquals("总第${latest.day+1}日")
   android.os.SystemClock.sleep(2300)
   assertTrue("Paused clock advanced after settlement",vm.state.value.world?.day==latest.day&&vm.state.value.world?.revision==latest.revision&&!vm.state.value.clockCommitting)
  } else {
   // The clock must visibly explain mandatory stops instead of pretending to advance.
   compose.onNodeWithTag("clock-status").assertExists()
  }
 }
}
