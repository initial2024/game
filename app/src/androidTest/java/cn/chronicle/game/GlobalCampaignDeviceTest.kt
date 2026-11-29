package cn.chronicle.game

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cn.chronicle.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class GlobalCampaignDeviceTest {
 @get:Rule val compose=createComposeRule()
 private fun map():ByteArray{
  val land="""{"type":"FeatureCollection","features":[{"type":"Feature","id":1,"properties":{"cid":"A","name":"测试国"},"geometry":{"type":"Polygon","coordinates":[[[0,0],[10,0],[10,10],[0,10],[0,0]]]}}]}"""
  val city="""{"type":"FeatureCollection","features":[{"type":"Feature","id":1,"properties":{"label":"测试城","c":""},"geometry":{"type":"Point","coordinates":[5,5]}}]}"""
  return ByteArrayOutputStream().also{out->ZipOutputStream(out).use{z->listOf("country_simple.json" to land,"region_simple.json" to land,"city.json" to city).forEach{(n,s)->z.putNextEntry(ZipEntry(n).apply{time=0L});z.write(s.toByteArray());z.closeEntry()}}}.toByteArray().also{byteArrayOf(0x41,0x2b,0x57,0x4d).copyInto(it)}
 }
 @Test fun isolatedSavesAndVisibleMap(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99091
  val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val normal=GlobalAtlasStore(ctx,slot,false)
   val power=GlobalAtlasStore(ctx,slot,true)
   val imported=normal.import(map().inputStream())
   val atlas=imported.atlas;val hash=imported.hash
   val c=GlobalCampaignEngine.create(atlas,hash,"A","古代",1000,42)
   normal.save(atlas,hash,c)
   assertNull(power.open()!!.campaign)
   val fantasy=GlobalCampaignEngine.powerUp(GlobalCampaignEngine.create(atlas,hash,"A","古代",1000,42,true),"TREASURY")
   power.save(atlas,hash,fantasy)
   assertEquals(c,normal.open()!!.campaign)
   assertEquals(fantasy,power.open()!!.campaign)
   assertTrue(runCatching{normal.save(atlas,hash,fantasy)}.isFailure)
   compose.setContent {MaterialTheme(colorScheme=ChronicleAppearance.scheme(0),shapes=ChronicleAppearance.shapes){GlobalAtlasPreview(atlas,hash,c,false,{next->withContext(Dispatchers.IO){normal.save(atlas,hash,next)}},{error("No model installed")},{_,_->error("No model installed")},onClose={})}}
   compose.onNodeWithTag("global-atlas-map").assertIsDisplayed()
   compose.onNodeWithTag("global-atlas-zoom-in").assertIsDisplayed().performClick()
   compose.onNodeWithTag("global-atlas-zoom-out").performClick()
   val pictures=File(ctx.getExternalFilesDir(null)?:error("Screenshot directory unavailable"),"ui-verification").apply{mkdirs()}
   File(pictures,"global-atlas-redesign.png").outputStream().use{check(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it))}
   compose.onNodeWithTag("global-atlas-menu").assertIsDisplayed().performClick()
   compose.onNodeWithText("治国与人物").assertIsDisplayed()
   compose.onNodeWithText("关闭").performClick()
   compose.onNodeWithTag("global-atlas-display").performScrollTo().performClick()
   compose.onNodeWithText("地图显示").assertIsDisplayed()
   compose.onNodeWithText("完成").performClick()
   compose.onNodeWithTag("global-atlas-search").performClick()
   compose.onNodeWithText("地图检索").assertIsDisplayed()
   compose.onNodeWithText("关闭").performClick()
   compose.onNodeWithText("推进一年").assertIsEnabled().performClick()
   compose.waitUntil(20000){compose.onAllNodesWithText("1001年",substring=true).fetchSemanticsNodes().isNotEmpty()||compose.onAllNodesWithTag("global-atlas-error").fetchSemanticsNodes().isNotEmpty()}
   val errors=compose.onAllNodesWithTag("global-atlas-error").fetchSemanticsNodes()
   assertTrue("Global campaign error: "+errors.joinToString{it.config.toString()},errors.isEmpty())
   compose.onNodeWithTag("global-atlas-status").assertTextContains("1001年",substring=true)
   assertEquals("UI committed year must match durable save",1001,normal.open()!!.campaign!!.year)
   compose.onNodeWithTag("global-atlas-map").assertIsDisplayed()
   compose.onNodeWithText("本国政务").performClick()
   compose.onNodeWithText("减税").assertExists()
   assertEquals(fantasy,power.open()!!.campaign)
  }finally{root.deleteRecursively()}
 }
 @Test fun freshInstallHasOfflineAtlasAndKeepsImportedSaves(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext;val slot=99092
  val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot)
   val built=requireNotNull(store.open())
   assertEquals(176,built.atlas.countries.size)
   assertEquals(176,built.atlas.regions.size)
   assertEquals(243,built.atlas.cities.size)
   assertTrue(built.atlas.countryLevel)
   assertEquals(built.hash,store.openBuiltin().hash)
   assertNull(built.campaign)
   val id=built.atlas.regions.first().sourceOwner
   val c=GlobalScenarioRules().apply(built.atlas,GlobalCampaignEngine.create(built.atlas,built.hash,id,"古代",1000,42))
   store.save(built.atlas,built.hash,c)
   assertEquals(c,store.open()!!.campaign)
   assertTrue(runCatching{store.import(byteArrayOf(1,2,3,4).inputStream())}.isFailure)
   assertEquals(c,store.open()!!.campaign)
   val originalBytes=map()
   val custom=store.import(originalBytes.inputStream())
   assertNotEquals(built.hash,custom.hash)
   val customCampaign=GlobalCampaignEngine.create(custom.atlas,custom.hash,"A","古代",-200,42)
   store.save(custom.atlas,custom.hash,customCampaign)
   assertEquals(c,store.openBuiltin().campaign)
   val repeatedBytes=map()
   assertArrayEquals("Fixture ZIP metadata must be deterministic",originalBytes,repeatedBytes)
   val reopened=store.import(repeatedBytes.inputStream())
   assertEquals(custom.hash,reopened.hash)
   assertEquals(customCampaign,reopened.campaign)
   assertEquals(customCampaign,store.open()!!.campaign)
  }finally{root.deleteRecursively()}
 }

 @Test fun builtinAtlasUnifiedSetupAndRuleChangesPersist(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99093
  val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot)
   val built=requireNotNull(store.open())
   val id=built.atlas.regions.first().sourceOwner
   val committed=java.util.concurrent.atomic.AtomicReference<GlobalCampaign?>(null)
   val importRequested=java.util.concurrent.atomic.AtomicBoolean(false)
   compose.setContent {MaterialTheme(colorScheme=ChronicleAppearance.scheme(0),shapes=ChronicleAppearance.shapes){
    GlobalAtlasPreview(built.atlas,built.hash,null,false,{next->withContext(Dispatchers.IO){store.save(built.atlas,built.hash,next)};committed.set(next)},{error("No model installed")},{_,_->error("No model installed")},onImportMap={_,_->importRequested.set(true)},preset=built.preset,onClose={})
   }}
   compose.onNodeWithTag("global-atlas-map").assertIsDisplayed()
   compose.onNodeWithTag("global-custom-import").performScrollTo().performClick()
   compose.onNodeWithTag("global-custom-import-confirm").performClick()
   assertTrue(importRequested.get())
   compose.onNodeWithTag("global-atlas-search").performClick()
   compose.onNodeWithTag("global-atlas-query").performTextInput(id)
   compose.onNodeWithTag("global-atlas-country-$id").assertIsDisplayed().performClick()
   compose.onNodeWithText("选择本国并设置开局").performScrollTo().performClick()
   compose.onNodeWithTag("global-setup-title").assertIsDisplayed()
   compose.onNodeWithText("完整模拟").performScrollTo().performClick()
   compose.onNodeWithText("开启全球纪年").assertIsEnabled().performClick()
   compose.waitUntil(30000){committed.get()!=null&&compose.onAllNodesWithTag("global-atlas-status").fetchSemanticsNodes().isNotEmpty()}
   val created=requireNotNull(committed.get())
   assertEquals(id,created.home)
   assertEquals(built.atlas.countries.first{it.id==id}.sourceName,created.countries.getValue(id).name)
   assertNotNull(created.countries.getValue(id).identity)
   assertEquals(GlobalScenarioRules(),GlobalScenarioRules.from(created))
   assertEquals(created,store.open()!!.campaign)
   compose.onNodeWithTag("global-atlas-menu").performClick()
   compose.onNodeWithTag("global-world-settings").performScrollTo().performClick()
   compose.onNodeWithText("简易模拟").performScrollTo().performClick()
   compose.onNodeWithText("保存设置").performClick()
   compose.waitUntil(30000){committed.get()?.let{it.autonomousWorld&&!it.stateSuccession&&!it.continuousWars&&!it.livingEconomy&&!it.historicalEvents}==true}
   compose.waitForIdle()
   val changed=requireNotNull(store.open()!!.campaign)
   assertEquals(GlobalScenarioRules(true,false,false,false,false),GlobalScenarioRules.from(changed))
   assertEquals(created.home,changed.home)
   assertEquals(created.year,changed.year)
   assertEquals(created.countries,changed.countries)
   compose.onNodeWithText("全球",useUnmergedTree=true).performScrollTo().performClick()
   compose.waitForIdle()
   val pictures=File(ctx.getExternalFilesDir(null)?:error("Screenshot directory unavailable"),"ui-verification").apply{mkdirs()}
   File(pictures,"global-atlas-builtin.png").outputStream().use{check(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it))}
  }finally{root.deleteRecursively()}
 }

 @Test fun localFinanceControlsPersistAndDoNotDuplicateNationalMoney(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99096;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot)
   val saved=store.import(map().inputStream())
   val atlas=saved.atlas;val hash=saved.hash
   val c=GlobalCampaignEngine.create(atlas,hash,"A","古代",1000,42)
   val region=atlas.regions.single().id
   val original=c.countries.getValue("A").treasury
   store.save(atlas,hash,c)
   val persisted=java.util.concurrent.atomic.AtomicReference(c)
   compose.setContent {MaterialTheme(colorScheme=ChronicleAppearance.scheme(0),shapes=ChronicleAppearance.shapes){
    GlobalAtlasPreview(atlas,hash,c,false,{next->withContext(Dispatchers.IO){store.save(atlas,hash,next)};persisted.set(next)},{error("No model")},{_,_->error("No model")},onClose={})
   }}
   compose.onNodeWithTag("global-atlas-search").performClick()
   compose.onNodeWithTag("global-search-地区").performClick()
   compose.onNodeWithTag("global-atlas-query").performTextInput(region)
   compose.onNodeWithTag("global-atlas-region-$region").performClick()
   compose.onNodeWithTag("regional-treasury").performScrollTo().assertTextContains("地方金库：0")
   compose.onNodeWithTag("regional-grant").performScrollTo().assertIsEnabled().performClick()
   compose.waitUntil(20000){GlobalRegionalFinance.balance(persisted.get(),region)==15L}
   compose.onNodeWithTag("regional-treasury").performScrollTo().assertTextContains("地方金库：15")
   assertEquals(original-15,store.open()!!.campaign!!.countries.getValue("A").treasury)
   compose.onNodeWithTag("regional-local-invest").performScrollTo().assertIsEnabled().performClick()
   compose.waitUntil(20000){persisted.get().regionalDevelopment[region]==1}
   val result=store.open()!!.campaign!!
   assertEquals(0L,GlobalRegionalFinance.balance(result,region))
   assertEquals(original-15,result.countries.getValue("A").treasury)
   compose.onNodeWithTag("regional-remit").performScrollTo().assertIsNotEnabled()
  }finally{root.deleteRecursively()}
 }

 @Test fun mapSelectionAndCampaignsStayIndependentAcrossModes(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99095;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val normal=GlobalAtlasStore(ctx,slot);val power=GlobalAtlasStore(ctx,slot,true)
   val bytes=map()
   val custom=normal.import(bytes.inputStream(),"测试地图.map")
   assertEquals("测试地图.map",normal.listStored().first{it.hash==custom.hash}.displayName)
   assertEquals(custom.hash,normal.import(bytes.inputStream(),"另一个名称.map").hash)
   assertEquals("测试地图.map",normal.listStored().first{it.hash==custom.hash}.displayName)
   val c=GlobalCampaignEngine.create(custom.atlas,custom.hash,"A","古代",1000,42)
   normal.save(custom.atlas,custom.hash,c)
   assertEquals(custom.hash,power.open()!!.hash) // adopt legacy pointer once
   val historical=power.openBuiltin(BuiltinAtlasPreset.MEDIEVAL)
   assertEquals(custom.hash,normal.open()!!.hash)
   assertEquals(historical.hash,power.open()!!.hash)
   assertTrue(normal.listStored().first{it.hash==custom.hash}.hasCampaign)
   assertFalse(power.listStored().first{it.hash==custom.hash}.hasCampaign)
   normal.openBuiltin(BuiltinAtlasPreset.ANCIENT)
   assertEquals(historical.hash,power.open()!!.hash)
   assertEquals(c,normal.openStored(custom.hash).campaign)
   assertNull(power.openStored(custom.hash).campaign)
   assertEquals(c,normal.open()!!.campaign)
   val damaged=File(root,historical.hash+".map");damaged.writeBytes(byteArrayOf(1,2,3))
   assertTrue(runCatching{normal.openStored(historical.hash)}.isFailure)
   assertEquals(custom.hash,normal.open()!!.hash)
  }finally{root.deleteRecursively()}
 }

 @Test fun historicalPacksUseDistinctGeographyAndYears(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99094;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot)
   val ancient=store.openBuiltin(BuiltinAtlasPreset.ANCIENT)
   val medieval=store.openBuiltin(BuiltinAtlasPreset.MEDIEVAL)
   val modern=store.openBuiltin()
   assertEquals(84,ancient.atlas.countries.size);assertEquals(86,ancient.atlas.regions.size)
   assertTrue(ancient.atlas.cities.isNotEmpty());assertTrue(ancient.atlas.cities.all{GlobalSyntheticCities.generated(it.id)})
   assertEquals(ancient.atlas.cities,store.openBuiltin(BuiltinAtlasPreset.ANCIENT).atlas.cities)
   assertEquals(128,medieval.atlas.countries.size);assertEquals(132,medieval.atlas.regions.size)
   assertTrue(ancient.atlas.countries.any{it.sourceName=="汉帝国"})
   assertTrue(medieval.atlas.countries.any{it.sourceName=="宋"})
   assertTrue(medieval.atlas.countries.any{it.sourceName=="基辅罗斯"})
   assertFalse(medieval.atlas.countries.any{it.sourceName=="俄罗斯"})
   assertNotEquals(ancient.hash,medieval.hash);assertNotEquals(modern.hash,medieval.hash)
   assertEquals(BuiltinAtlasPreset.MEDIEVAL,store.openBuiltin(BuiltinAtlasPreset.MEDIEVAL).preset)
   val c=GlobalCampaignEngine.create(medieval.atlas,medieval.hash,medieval.atlas.countries.first().id,"中世纪",1000,42)
   store.save(medieval.atlas,medieval.hash,c)
   assertEquals(c,store.open()!!.campaign)
   assertNull(store.openBuiltin().campaign)
  }finally{root.deleteRecursively()}
 }

 @Test fun directMapAndCentralConstructionUseSameDurableState(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99097;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot);val saved=store.import(map().inputStream())
   val atlas=saved.atlas;val hash=saved.hash;val region=atlas.regions.single().id
   val c=GlobalCampaignEngine.create(atlas,hash,"A","古代",1000,42)
   val original=c.countries.getValue("A").treasury
   store.save(atlas,hash,c)
   val persisted=java.util.concurrent.atomic.AtomicReference(c)
   compose.setContent {MaterialTheme(colorScheme=ChronicleAppearance.scheme(0),shapes=ChronicleAppearance.shapes){
    GlobalAtlasPreview(atlas,hash,c,false,{next->withContext(Dispatchers.IO){store.save(atlas,hash,next)};persisted.set(next)},{error("No model")},{_,_->error("No model")},onClose={})
   }}
   compose.onNodeWithTag("global-atlas-search").performClick()
   compose.onNodeWithTag("global-search-地区").performClick()
   compose.onNodeWithTag("global-atlas-query").performTextInput(region)
   compose.onNodeWithTag("global-atlas-region-$region").performClick()
   compose.onNodeWithTag("global-open-construction").performScrollTo().performClick()
   compose.onNodeWithTag("global-build-confirm").assertIsEnabled().performClick()
   compose.waitUntil(20000){GlobalConstruction.level(persisted.get(),"region:$region","FARM")==1}
   compose.waitForIdle()
   compose.onNodeWithTag("global-construction-close").performClick()
   compose.onNodeWithTag("global-atlas-menu").performClick()
   compose.onNodeWithText("中央建设与任官").performScrollTo().performClick()
   compose.onNodeWithText("选择筛选结果（最多100）").performClick()
   compose.onNodeWithTag("global-build-confirm").assertIsEnabled().performClick()
   compose.waitUntil(20000){GlobalConstruction.level(persisted.get(),"region:$region","FARM")==2}
   val n=store.open()!!.campaign!!
   assertEquals(1,GlobalConstruction.level(n,"city:"+atlas.cities.single().id,"FARM"))
   assertEquals(original-48,n.countries.getValue("A").treasury)
   GlobalCampaignEngine.verify(atlas,n,hash)
  }finally{root.deleteRecursively()}
 }

 @Test fun guideOpensRealConstructionWithoutChangingSave(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99098;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot);val saved=store.import(map().inputStream())
   val c=GlobalCampaignEngine.create(saved.atlas,saved.hash,"A","古代",1000,42)
   store.save(saved.atlas,saved.hash,c)
   compose.setContent {MaterialTheme(colorScheme=ChronicleAppearance.scheme(0),shapes=ChronicleAppearance.shapes){
    GlobalAtlasPreview(saved.atlas,saved.hash,c,false,{next->withContext(Dispatchers.IO){store.save(saved.atlas,saved.hash,next)}},{error("No model")},{_,_->error("No model")},onClose={})
   }}
   compose.onNodeWithTag("global-guide-open").assertIsDisplayed().performClick()
   compose.onNodeWithTag("global-guide-next").assertIsEnabled().performClick()
   compose.onNodeWithTag("global-build-confirm").assertIsNotEnabled()
   assertEquals(c,store.open()!!.campaign)
   compose.onNodeWithTag("global-construction-close").performClick()
   compose.onNodeWithTag("global-guide-open").performClick()
   compose.onNodeWithTag("global-guide-close").performClick()
   compose.onNodeWithTag("global-atlas-map").assertIsDisplayed()
  }finally{root.deleteRecursively()}
 }

 @Test fun importedScenarioKeepsEraAndExistingCampaign(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99101;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot);val saved=store.import(map().inputStream(),"古代.map",AtlasScenario("古代",-200))
   assertEquals(AtlasScenario("古代",-200),store.open()!!.scenario)
   val power=GlobalAtlasStore(ctx,slot,true)
   power.import(map().inputStream(),"现代.map",AtlasScenario("现代",2022))
   assertEquals(AtlasScenario("古代",-200),store.open()!!.scenario)
   val c=GlobalCampaignEngine.create(saved.atlas,saved.hash,"A","古代",-200,42)
   store.save(saved.atlas,saved.hash,c)
   assertEquals(c,store.import(map().inputStream(),"同一地图",AtlasScenario("现代",2022)).campaign)
  }finally{root.deleteRecursively()}
 }

 @Test fun customAncientSetupRenamesButKeepsAtlasIdentity(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99102;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot);val saved=store.import(map().inputStream(),"测试.map",AtlasScenario("古代",-200))
   val committed=java.util.concurrent.atomic.AtomicReference<GlobalCampaign?>(null)
   compose.setContent {MaterialTheme(colorScheme=ChronicleAppearance.scheme(0),shapes=ChronicleAppearance.shapes){
    GlobalAtlasPreview(saved.atlas,saved.hash,null,false,{next->withContext(Dispatchers.IO){store.save(saved.atlas,saved.hash,next)};committed.set(next)},{error("No model")},{_,_->error("No model")},importScenario=saved.scenario,onClose={})
   }}
   compose.onNodeWithTag("global-atlas-map").assertIsDisplayed()
   compose.onNodeWithTag("global-atlas-search").performClick()
   compose.onNodeWithTag("global-atlas-query").performTextInput("测试国")
   compose.onNodeWithTag("global-atlas-country-A").performClick()
   compose.onNodeWithText("选择本国并设置开局").performScrollTo().performClick()
   compose.onNodeWithTag("global-setup-preset").assertTextContains("古代",substring=true)
   compose.onNodeWithText("开启全球纪年").assertIsEnabled().performClick()
   compose.waitUntil(30000){committed.get()!=null&&compose.onAllNodesWithTag("global-atlas-status").fetchSemanticsNodes().isNotEmpty()}
   val c=requireNotNull(committed.get())
   assertEquals("古代",c.era);assertEquals(-200,c.year);assertEquals(saved.hash,c.mapHash)
   assertEquals("A",c.home);assertNotEquals("测试国",c.countries.getValue("A").name);assertNotNull(c.countries.getValue("A").identity)
   assertEquals(GlobalCampaignEngine.owners(saved.atlas,null),GlobalCampaignEngine.owners(saved.atlas,c))
   assertEquals(c,store.open()!!.campaign)
  }finally{root.deleteRecursively()}
 }

 @Test fun allImportErasAreSelectableAndValidateYear(){
  assertEquals(setOf("古代","中世纪","近代","现代","架空"),AtlasScenario.eras.toSet())
  assertEquals(1800,AtlasScenario.defaultFor("近代").year)
  assertEquals(AtlasScenario("古代",-200),AtlasScenario.parse("古代","-200"))
  assertNull(AtlasScenario.parse("未知","1000"))
  assertNull(AtlasScenario.parse("古代","3001"))
  assertNull(AtlasScenario.parse("古代",""))
  compose.setContent{MaterialTheme{var era by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf("古代")};var year by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf("-200")};AtlasEraFields(era,year,true,{era=it.era;year=it.year.toString()},{year=it})}}
  compose.onNodeWithTag("atlas-import-era-近代").performScrollTo().assertIsDisplayed().performClick()
  compose.onNodeWithTag("atlas-import-era-近代").assertIsSelected()
  compose.onNodeWithTag("atlas-import-year").assertTextContains("1800",substring=true)
 }

 @Test fun politicsSelectionRequiresConfirmationAndPersists(){
  val ctx=InstrumentationRegistry.getInstrumentation().targetContext
  val slot=99103;val root=File(ctx.filesDir,"global-atlas-$slot");root.deleteRecursively()
  try{
   val store=GlobalAtlasStore(ctx,slot);val saved=store.import(map().inputStream())
   val initial=GlobalEraSociety.apply(saved.atlas,GlobalCampaignEngine.create(saved.atlas,saved.hash,"A","古代",-200,42),true)
   val target=GlobalEraSociety.options(initial,"A").first()
   store.save(saved.atlas,saved.hash,initial)
   val result=java.util.concurrent.atomic.AtomicReference(initial)
   compose.setContent{MaterialTheme{
    var c by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf(initial)}
    GlobalPoliticsDialog(c,false,{institution->val next=GlobalEraSociety.reform(c,institution);store.save(saved.atlas,saved.hash,next);c=next;result.set(next)},{})
   }}
   compose.onNodeWithTag("global-politics-confirm").assertIsNotEnabled()
   compose.onNodeWithTag("global-politics-option-"+target.institution).performScrollTo().performClick()
   assertEquals(initial,store.open()!!.campaign)
   compose.onNodeWithTag("global-politics-confirm").assertIsEnabled().performClick()
   compose.waitUntil(20000){result.get()!=initial}
   val next=store.open()!!.campaign!!
   assertEquals(target.institution,next.countries.getValue("A").identity!!.institution)
   assertEquals(initial.countries.getValue("A").treasury-30,next.countries.getValue("A").treasury)
   assertEquals(initial.mapHash,next.mapHash)
   compose.onNodeWithTag("global-politics-confirm").assertIsNotEnabled()
  }finally{root.deleteRecursively()}
 }

 @Test fun modelConsentVisibleAndRequiredBeforeConfirm(){
  val confirmed=java.util.concurrent.atomic.AtomicInteger()
  compose.setContent{MaterialTheme{
   var consent by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf(false)}
   var source by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf("auto")}
   var auto by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf(true)}
   ModelInstallDialog(ModelCatalog.builtIn.first(),ModelState(),source,{source=it},consent,{consent=it},auto,{auto=it},{},{confirmed.incrementAndGet()},{})
  }}
  compose.onNodeWithTag("model-install-confirm").assertIsDisplayed().assertIsNotEnabled()
  compose.onNodeWithTag("model-install-consent").assertIsDisplayed().performClick()
  compose.onNodeWithTag("model-install-confirm").assertIsEnabled()
  compose.onNodeWithTag("model-install-autoload").assertIsDisplayed().performClick()
  assertEquals(0,confirmed.get())
  compose.onNodeWithTag("model-install-confirm").performClick()
  assertEquals(1,confirmed.get())
 }
 @Test fun unsupportedMoeSourceIsDisabled(){
  compose.setContent{MaterialTheme{
   ModelInstallDialog(ModelCatalog.moeCandidate,ModelState(),"auto",{},true,{},true,{},{},{},{})
  }}
  compose.onNodeWithTag("model-install-source-modelscope").assertIsNotEnabled()
  if(!BuildConfig.EXPERIMENTAL_ENGINE)compose.onNodeWithTag("model-install-confirm").assertIsNotEnabled()
 }

}
