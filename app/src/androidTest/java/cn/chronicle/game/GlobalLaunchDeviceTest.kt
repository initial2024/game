package cn.chronicle.game
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class GlobalLaunchDeviceTest{
 @get:Rule val compose=createAndroidComposeRule<MainActivity>()
 @Test fun launchWithoutRegionalSave(){
  val ctx=compose.activity
  val vm=ViewModelProvider(ctx)[GameViewModel::class.java]
  compose.waitUntil(30000){vm.state.value.ready}
  assertNull("fresh test installation expected",vm.state.value.world)
  try{
   compose.onNodeWithText("开启纪年").performClick()
   compose.onNodeWithTag("launch-global").performClick()
   compose.onNodeWithTag("global-root-import").performScrollTo().assertIsEnabled()
   compose.onNodeWithTag("global-root-1000").performScrollTo().performClick()
   compose.waitUntil(30000){compose.onAllNodesWithTag("global-atlas-map").fetchSemanticsNodes().isNotEmpty()}
   val saved=GlobalAtlasStore(ctx,0).open()!!
   assertEquals(BuiltinAtlasPreset.MEDIEVAL,saved.preset)
   val id=saved.atlas.countries.first{it.sourceName=="宋"}.id
   compose.onNodeWithTag("global-atlas-search").performClick()
   compose.onNodeWithTag("global-atlas-query").performTextInput(id)
   compose.onNodeWithTag("global-atlas-country-$id").performClick()
   compose.onNodeWithText("选择本国并设置开局").performScrollTo().performClick()
   compose.onNodeWithTag("global-setup-preset").assertTextContains("公元1000年",substring=true)
   compose.onNodeWithText("开启全球纪年").assertIsEnabled().performClick()
   compose.waitUntil(30000){compose.onAllNodesWithTag("global-atlas-status").fetchSemanticsNodes().isNotEmpty()}
   val c=GlobalAtlasStore(ctx,0).open()!!.campaign!!
   assertEquals(id,c.home);assertEquals("中世纪",c.era);assertEquals(1000,c.year)
   assertNull(vm.state.value.world)
   compose.onNodeWithText("返回",substring=false).performClick()
   compose.onNodeWithText("返回地区剧本 / 首页").performScrollTo().performClick()
   compose.onNodeWithText("开启纪年").assertIsDisplayed()
  }finally{ctx.getSharedPreferences("chronicle-launch",0).edit().clear().commit();File(ctx.filesDir,"global-atlas-0").deleteRecursively()}
 }
}
