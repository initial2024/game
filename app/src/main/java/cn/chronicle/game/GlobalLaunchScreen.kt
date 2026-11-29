package cn.chronicle.game

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

/** Root global campaign, independent of the eight regional save slots. */
@Composable internal fun GlobalLaunchScreen(vm:GameViewModel,onClose:()->Unit){
 val context=LocalContext.current;val scope=rememberCoroutineScope()
 var power by rememberSaveable{mutableStateOf(false)}
 val normal=remember(context){GlobalAtlasStore(context,0)}
 val fantasy=remember(context){GlobalAtlasStore(context,0,true)}
 val store=if(power)fantasy else normal
 var active by remember{mutableStateOf<SavedGlobalAtlas?>(null)}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 var resume by rememberSaveable{mutableStateOf(false)}
 var entries by remember{mutableStateOf<List<StoredAtlasEntry>>(emptyList())}
 var listError by remember{mutableStateOf("")}
 var showStored by rememberSaveable{mutableStateOf(false)}
 var importEra by rememberSaveable{mutableStateOf("古代")}
 var importYear by rememberSaveable{mutableStateOf("-200")}
 fun setImportPreset(preset:BuiltinAtlasPreset){importEra=preset.era;importYear=preset.year.toString()}
 LaunchedEffect(store,active?.hash,busy){
  if(active==null&&!busy){entries=emptyList();listError="";try{entries=withContext(Dispatchers.IO){store.listStored()}}catch(e:CancellationException){throw e}catch(e:Exception){listError=e.message?:"读取地图列表失败"}}
 }
 fun open(block:suspend ()->SavedGlobalAtlas?){
  if(busy)return;busy=true;error=""
  scope.launch{try{val next=withContext(Dispatchers.IO){block()}?:error("没有可读取的地图");active=next;resume=true}
  catch(e:CancellationException){throw e}catch(e:Exception){error=e.message?:"读取失败"}finally{busy=false}}
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null){val scenario=AtlasScenario.parse(importEra,importYear);if(scenario==null){error="时代或开局年份无效"}else {val target=store;open{
   val name=runCatching{context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use{cursor->if(cursor.moveToFirst())cursor.getString(0)else null}}.getOrNull()
   context.contentResolver.openInputStream(uri)?.let{target.import(it,name,scenario)}?:error("无法打开文件")
  }}}
 }
 LaunchedEffect(Unit){if(resume)open{store.open()}}
 val saved=active
 if(saved!=null){
  key(saved.hash,saved.powerFantasy,saved.scenario){
   GlobalAtlasPreview(saved.atlas,saved.hash,saved.campaign,saved.powerFantasy,
    persist={c->withContext(Dispatchers.IO){store.save(saved.atlas,saved.hash,c)};active=saved.copy(campaign=c)},
    localNarrate={facts->withContext(Dispatchers.IO){vm.models.ensureLoadedForChat();vm.models.narrate(facts)}},
    localChat={card,q->withContext(Dispatchers.IO){vm.models.ensureLoadedForChat();vm.models.globalChat(card,q)}},
    onImportMap={era,year->importEra=era;importYear=year.toString();picker.launch(arrayOf("*/*"))},mapLoading=busy,mapError=error,preset=saved.preset,importScenario=saved.scenario,
    modelSettings={ModelPanel(vm,compact=true)},
    onClose={active=null;resume=false;error=""})
  }
 }else{
  BackHandler(enabled=!busy){onClose()}
  Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("全球纪年 · 统一开局",style=MaterialTheme.typography.headlineSmall)
   Text("先选择世界底图，再选国家与人物。全球存档独立于地区剧本。")
   OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
    Text("第一次玩？",style=MaterialTheme.typography.titleMedium)
    Text("建议关闭爽文模式 → 选择一个历史底图 → 点国家 → 选君主 → 简易模拟。开局后先建设一处，再任命地方官，手动推进一月。游戏无需下载AI模型。",style=MaterialTheme.typography.bodySmall)
    Text("地图内的「指南」可随时查看下一步。",style=MaterialTheme.typography.labelMedium)
   }}
   ChronicleRuleSwitch("爽文模式（独立存档）",power,!busy){entries=emptyList();power=it}
   Button(onClick={open{store.open()}},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("global-root-resume")){Text("继续全球纪年 / 默认地图")}
   for(preset in BuiltinAtlasPreset.entries){
    OutlinedButton(onClick={setImportPreset(preset);open{store.openBuiltin(preset)}},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("global-root-${preset.key}")){Text(preset.label)}
   }
   Text("历史剧本使用对应年份的近似历史疆域；没有完整古代省界和城市统计，未确认区域保留空白。")
   Text("自定义地图时代",style=MaterialTheme.typography.titleMedium)
   AtlasEraFields(importEra,importYear,!busy,{importEra=it.era;importYear=it.year.toString()},{importYear=it})
   OutlinedButton(onClick={picker.launch(arrayOf("*/*"))},enabled=!busy&&AtlasScenario.parse(importEra,importYear)!=null,modifier=Modifier.fillMaxWidth().testTag("global-root-import")){Text("导入自定义地图")}
   Text("支持 A+ .map / 兼容 ZIP。导入不会覆盖其他地图的纪年。")
   val custom=entries.filter{it.preset==null}
   if(custom.isNotEmpty()){
    TextButton(onClick={showStored=!showStored},enabled=!busy,modifier=Modifier.testTag("global-stored-maps")){Text(if(showStored)"收起已导入地图"else"已导入地图（${custom.size}）")}
    if(showStored)custom.forEach{entry->
     OutlinedButton(onClick={open{store.openStored(entry.hash)}},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("global-stored-${entry.hash}")){Text((entry.displayName?:"自定义地图")+" · ${entry.hash.take(8)} · "+if(entry.hasCampaign)"继续纪年"else"新开局")}
    }
   }
   if(listError.isNotBlank())Text(listError,color=MaterialTheme.colorScheme.error)
   if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
   if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
   ModelPanel(vm)
   TextButton(onClick=onClose,enabled=!busy){Text("返回地区剧本 / 首页")}
  }
 }
}

/** Shared import settings for the root launcher and the original regional map. */
@Composable internal fun AtlasEraFields(era:String,year:String,enabled:Boolean,onEra:(AtlasScenario)->Unit,onYear:(String)->Unit){
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
  AtlasScenario.eras.forEach{value->FilterChip(era==value,{onEra(AtlasScenario.defaultFor(value))},label={Text(value)},enabled=enabled,modifier=Modifier.testTag("atlas-import-era-$value"))}
 }
 OutlinedTextField(year,{onYear(it.take(6))},label={Text("自定义地图开局年份")},singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth().testTag("atlas-import-year"),isError=AtlasScenario.parse(era,year)==null)
 Text("时代改变模拟制度和名称，不改变导入疆域；已有纪年继续使用原存档。",style=MaterialTheme.typography.bodySmall)
 }
}
