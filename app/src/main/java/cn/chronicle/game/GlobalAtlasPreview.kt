package cn.chronicle.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*
import kotlinx.coroutines.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable internal fun GlobalAtlasPreview(atlas:GlobalAtlas,hash:String,initial:GlobalCampaign?,powerFantasy:Boolean=false,persist:suspend (GlobalCampaign)->Unit,localNarrate:suspend (String)->String,localChat:suspend (GlobalRoleCard,String)->String,onImportMap:((String,Int)->Unit)?=null,mapLoading:Boolean=false,mapError:String="",preset:BuiltinAtlasPreset?=null,importScenario:AtlasScenario?=null,modelSettings:(@Composable ()->Unit)?=null,onClose:()->Unit){
 val scope=rememberCoroutineScope();var campaign by remember(hash){mutableStateOf(initial)};var saving by remember(hash){mutableStateOf(false)};var failure by remember(hash){mutableStateOf("")}
 var personName by remember(hash){mutableStateOf(GlobalAppointments.name(kotlin.random.Random.nextLong()))};var personRole by remember(hash){mutableStateOf("君主")};var personAge by remember(hash){mutableStateOf(kotlin.random.Random.nextInt(18,66).toString())};var showLife by remember(hash){mutableStateOf(false)};var showPerks by remember(hash){mutableStateOf(false)};var showWar by remember(hash){mutableStateOf(false)};var confirmWar by remember(hash){mutableStateOf<String?>(null)};var attackUnits by remember(hash){mutableStateOf<Set<Int>>(emptySet())}
 var era by remember(hash){mutableStateOf(initial?.era?:preset?.era?:importScenario?.era?:"架空")};var year by remember(hash){mutableStateOf((initial?.year?:preset?.year?:importScenario?.year?:1000).toString())};var newName by remember(hash){mutableStateOf("")}
 var showNeighbors by remember(hash){mutableStateOf(false)}
 var showControls by remember(hash){mutableStateOf(false)}
 var manageTarget by remember(hash){mutableStateOf<String?>(null)}
 var showConstruction by remember(hash){mutableStateOf(false)}
 var showGuide by remember(hash){mutableStateOf(false)}
 var appointFirst by remember(hash){mutableStateOf(false)}
 var randomSeed by remember(hash){mutableStateOf<Long?>(kotlin.random.Random.nextLong())}
 var adaptNames by remember(hash){mutableStateOf(preset==null)}
 var confirmEraAdapt by remember(hash){mutableStateOf(false)}
 var showPolitics by remember(hash){mutableStateOf(false)}
 var showImportMap by remember(hash){mutableStateOf(false)}
 var showSetup by remember(hash){mutableStateOf(false)}
 var showSettings by remember(hash){mutableStateOf(false)}
 var rules by remember(hash){mutableStateOf(initial?.let{GlobalScenarioRules.from(it)}?:GlobalScenarioRules())}
 LaunchedEffect(campaign!=null){if(campaign!=null)showSetup=false}
 var showMapOptions by remember(hash){mutableStateOf(false)}
 var showEvents by remember(hash){mutableStateOf(false)}
 var showMarket by remember(hash){mutableStateOf(false)}
 var showOverview by remember(hash){mutableStateOf(false)}
 var showHistory by remember(hash){mutableStateOf(false)}
 var playing by remember(hash){mutableStateOf(false)}
 var speed by remember(hash){mutableStateOf(1)}
 val lifecycleOwner=LocalLifecycleOwner.current
 DisposableEffect(lifecycleOwner){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)playing=false};lifecycleOwner.lifecycle.addObserver(observer);onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}}
 fun change(auto:Boolean=false,block:()->GlobalCampaign){if(saving||mapLoading)return;if(!auto)playing=false;saving=true;val before=campaign;scope.launch{try{val next=withContext(Dispatchers.Default){block()};persist(next);campaign=next;failure="";if(auto&&before!=null&&GlobalClockPolicy.shouldPause(before,next))playing=false}catch(e:CancellationException){throw e}catch(e:Exception){playing=false;failure=e.message?:"操作失败"}finally{saving=false}}}
 var showSea by remember(hash){mutableStateOf(false)};var portA by remember(hash){mutableStateOf("")};var portB by remember(hash){mutableStateOf("")};var water by remember(hash){mutableStateOf("")};var narrative by remember(hash){mutableStateOf("")};var narrating by remember(hash){mutableStateOf(false)};var narrationJob by remember(hash){mutableStateOf<Job?>(null)};var showChronicle by remember(hash){mutableStateOf(false)};var showDevelopment by remember(hash){mutableStateOf(false)};var showUnits by remember(hash){mutableStateOf(false)};var showCivic by remember(hash){mutableStateOf(false)}
 var chatCountry by remember(hash){mutableStateOf<String?>(null)}
 var chatSite by remember(hash){mutableStateOf<String?>(null)}
 var picked by remember(atlas){mutableStateOf<AtlasSelection?>(null)}
 var home by remember(atlas){mutableStateOf(initial?.home.orEmpty())}
 var tab by remember(atlas){mutableStateOf("国家")}
 val camera=remember(atlas){mutableStateOf(AtlasCamera(.0001))}
 var mapSize by remember(atlas){mutableStateOf(IntSize.Zero)}
 fun zoomMap(factor:Double){if(mapSize.width>0&&mapSize.height>0){val viewport=AtlasViewport(mapSize.width.toDouble(),mapSize.height.toDouble());camera.value=viewport.move(camera.value,viewport.width/2,viewport.height/2,0.0,0.0,factor)}}
 var nearby by remember(hash){mutableStateOf(true)}
 var focusRevision by remember(hash){mutableStateOf(0)}
 var showCities by remember(atlas){mutableStateOf(true)}
 var showUnitMarkers by remember(atlas){mutableStateOf(true)}
 var layer by remember(atlas){mutableStateOf("疆域")}
 var showNames by remember(atlas){mutableStateOf(true)}
 var showSearch by remember(atlas){mutableStateOf(false)}
 var movingUnit by remember(hash){mutableStateOf<Int?>(null)}
 var pickingStation by remember(hash){mutableStateOf(false)}
 var station by remember(hash){mutableStateOf("")}
 var unitName by remember(hash){mutableStateOf("镇远营")}
 var stationSearch by remember(hash){mutableStateOf("")}
 var moveRegion by remember(hash){mutableStateOf<String?>(null)}
 BackHandler {if(!saving&&!mapLoading){playing=false;when{showPolitics->showPolitics=false;confirmEraAdapt->confirmEraAdapt=false;showImportMap->showImportMap=false;showSetup->showSetup=false;showSettings->showSettings=false;showControls->showControls=false;showGuide->showGuide=false;showConstruction->{showConstruction=false;manageTarget=null;appointFirst=false};showMapOptions->showMapOptions=false;showEvents->showEvents=false;showMarket->showMarket=false;showNeighbors->showNeighbors=false;showOverview->showOverview=false;showHistory->showHistory=false;pickingStation->{pickingStation=false;showUnits=true;failure=""};moveRegion!=null->moveRegion=null;movingUnit!=null->movingUnit=null;showSearch->showSearch=false;showCivic->showCivic=false;showDevelopment->showDevelopment=false;showUnits->showUnits=false;showChronicle->showChronicle=false;chatCountry!=null->chatCountry=null;showSea->showSea=false;confirmWar!=null->{confirmWar=null;attackUnits=emptySet()};showWar->showWar=false;showPerks->showPerks=false;showLife->showLife=false;picked!=null->picked=null;else->onClose()}}}
 var selected by remember(atlas){mutableStateOf(initial?.home.orEmpty())}
 var query by remember(atlas){mutableStateOf("")}
 val regionOwner=remember(atlas,campaign?.regionOwners,campaign?.warOwners){GlobalCampaignEngine.owners(atlas,campaign)}
 val focusCountry=selected.ifBlank{home}
 val focusBounds=remember(atlas,regionOwner,focusCountry,nearby){if(nearby&&focusCountry.isNotEmpty())AtlasCountryFocus.bounds(atlas,regionOwner,focusCountry)else null}
 val borders=remember(atlas){GlobalBorderIndex(atlas)}
 val neighbors=remember(regionOwner,focusCountry,borders){AtlasCountryFocus.neighbors(regionOwner,focusCountry,borders)}
 val regions=remember(atlas){atlas.regions.associateBy{it.id}}
 val cities=remember(atlas){atlas.cities.associateBy{it.id}}
 val countries=remember(atlas){atlas.countries.associateBy{it.id}}
 fun owner(s:AtlasSelection):String?=when(s.kind){"country"->s.id;"region"->regionOwner[s.id];"city"->cities[s.id]?.regionId?.let{regionOwner[it]};else->null}
 fun select(s:AtlasSelection){
  playing=false
  val unit=movingUnit;val game=campaign
  if(pickingStation&&game!=null){
   val target=GlobalStationPicker.region(atlas,game,s)
   if(target==null){failure="请选择本国和平地区或其城市";return}
   station=target;pickingStation=false;showUnits=true;failure="";return
  }
  if(unit!=null&&game!=null){val target=if(s.kind=="region")s.id else if(s.kind=="city")cities[s.id]?.regionId else null
   if(target!=null&&regionOwner[target]==game.home&&game.units.any{it.id==unit&&it.owner==game.home&&it.region!=target}){if(GlobalMarchEngine.locked(game,unit))failure="该编制已受命"else if(GlobalMarchEngine.route(atlas,game,unit,target,borders).isEmpty())failure="没有连续的本国陆地通路"else{moveRegion=target;failure=""}}else if(target!=null&&regionOwner[target]!=game.home){val reason=GlobalWarEngine.problem(atlas,game,target,borders)?:GlobalWarEngine.unitProblem(atlas,game,target,unit,borders);if(reason==null){attackUnits=setOf(unit);confirmWar=target;movingUnit=null;failure=""}else failure=reason}else failure="请选择另一处本国驻地或相邻外国领地";return}
  picked=s;val id=owner(s).orEmpty();if(id!=selected){selected=id;if(nearby)focusRevision++}
 }
 val eraPreview=remember(atlas,era,randomSeed,adaptNames){GlobalEraSociety.preview(atlas,era,randomSeed?:hash.take(15).toLong(16),adaptNames)}
 val previewLabels=remember(eraPreview){eraPreview.mapValues{it.value.name}}
 fun countryName(id:String?)=campaign?.countries?.get(id)?.name?:previewLabels[id]?:countries[id]?.sourceName?.ifBlank{id.orEmpty()}?:"待确认归属"
 val dialogOpen=mapLoading||showPolitics||confirmEraAdapt||pickingStation||showGuide||showConstruction||showImportMap||showSetup||showSettings||showControls||showMapOptions||showEvents||showMarket||showNeighbors||showOverview||showHistory||showSearch||showCivic||showDevelopment||showUnits||showChronicle||showLife||showPerks||showWar||showSea||chatCountry!=null||confirmWar!=null||moveRegion!=null||movingUnit!=null||picked!=null
 LaunchedEffect(dialogOpen){if(dialogOpen)playing=false}
 LaunchedEffect(hash,playing,speed,dialogOpen){if(playing)while(isActive){delay(1800L/speed);val current=campaign;if(current==null||current.year>=9999){playing=false;break};if(!saving&&!dialogOpen&&playing)change(auto=true){GlobalCampaignEngine.advanceMonth(atlas,current)}}}
 val regionCounts=remember(regionOwner){regionOwner.values.groupingBy{it}.eachCount()}
 val cityCounts=remember(atlas,regionOwner){atlas.cities.mapNotNull{regionOwner[it.regionId]}.groupingBy{it}.eachCount()}
 GlobalPreviewSection {
 Column(Modifier.fillMaxSize().padding(horizontal=8.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text(campaign?.let{countryName(it.home)}?:if(powerFantasy)"全球纪年 · 爽文"else"全球纪年",style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis);Text("全球纪年 · "+if(nearby)"周边"else"全球",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)}
   TextButton(onClick={playing=false;showGuide=true},modifier=Modifier.testTag("global-guide-open"),contentPadding=PaddingValues(horizontal=4.dp)){Text("指南")}
   TextButton(onClick={showSearch=true},modifier=Modifier.testTag("global-atlas-search")){Text("查找")}
   TextButton(onClick={playing=false;onClose()},enabled=!saving&&!mapLoading){Text("返回")}
  }
  campaign?.let{c->
   Text("${c.era} · ${c.year}年${c.month+1}月 · 国库${c.countries.getValue(c.home).treasury}",modifier=Modifier.testTag("global-atlas-status"),style=MaterialTheme.typography.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
   Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
    Button(onClick={playing=!playing},enabled=c.year<9999&&!dialogOpen){Text(if(playing)"暂停" else "自动演化")}
    TextButton(onClick={speed=when(speed){1->2;2->4;else->1}}){Text("${speed}×")}
    TextButton(onClick={change{GlobalCampaignEngine.advanceMonth(atlas,c)}},enabled=!saving&&c.year<9999){Text("推进一月")}
    TextButton(onClick={change{GlobalCampaignEngine.advance(atlas,c)}},enabled=!saving&&c.year<9999){Text("推进一年")}
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    OutlinedButton(onClick={movingUnit=null;select(AtlasSelection("country",c.home))},enabled=!saving,modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=4.dp,vertical=6.dp)){Text("本国政务",maxLines=1)}
    OutlinedButton(onClick={playing=false;showWar=true},enabled=!saving,modifier=Modifier.weight(1f).testTag("global-war-open"),contentPadding=PaddingValues(horizontal=4.dp,vertical=6.dp)){Text("战争 · ${c.wars.size+if(c.seaConflict!=null)1 else 0}",maxLines=1)}
    Button(onClick={playing=false;showControls=true},enabled=!saving,modifier=Modifier.weight(1f).testTag("global-atlas-menu"),contentPadding=PaddingValues(horizontal=4.dp,vertical=6.dp)){Text("纪年菜单",maxLines=1)}
   }
   val guideStep=remember(atlas,c){GlobalBeginnerGuide.next(atlas,c)}
   TextButton(onClick={playing=false;manageTarget=null;appointFirst=guideStep.action=="appoint";showConstruction=true},enabled=!saving&&GlobalLifeEngine.canGovern(c),modifier=Modifier.fillMaxWidth().testTag("global-quick-build"),contentPadding=PaddingValues(vertical=0.dp)){Text("建设与任官 · "+guideStep.short,maxLines=1,overflow=TextOverflow.Ellipsis)}
  }?:Column{Text("点选国家开始 · ${atlas.countries.size}国 · ${atlas.regions.size}区域 · 架空初始国情",style=MaterialTheme.typography.bodySmall);Text(if(atlas.countryLevel)"国家级底图：区域与国家相同"else"独立行政区地图",style=MaterialTheme.typography.labelSmall);if(home.isNotBlank()&&!showSetup)Button(onClick={showSetup=true},enabled=!saving&&!mapLoading,modifier=Modifier.fillMaxWidth()){Text("统一开局设置")}}
  if(nearby&&focusCountry.isNotEmpty())Text(if(focusBounds!=null)"周边视图 · "+countryName(focusCountry)else "该国暂无领地；可切换全球或选择其他国家",style=MaterialTheme.typography.labelSmall)
  if(mapLoading)LinearProgressIndicator(Modifier.fillMaxWidth())
  if(mapError.isNotBlank())Text(mapError,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
  if(failure.isNotBlank())Text(failure,modifier=Modifier.testTag("global-atlas-error"),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall,maxLines=2)
  if(pickingStation)Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("地图选址：点击本国地区或城市",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium);TextButton(onClick={pickingStation=false;showUnits=true;failure=""}){Text("取消选址")}}
  if(movingUnit!=null)Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("点本国安排分段行军 · 点外国预览争夺",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium);TextButton(onClick={movingUnit=null;moveRegion=null}){Text("取消调防")}}
  Box(Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.medium).onSizeChanged{mapSize=it}){
   AtlasMapSurface(atlas,regionOwner,home,selected,showCities,showUnitMarkers,campaign?.wars?.map{it.target}?.toSet().orEmpty(),campaign?.units.orEmpty(),camera,::select,Modifier.fillMaxSize(),campaign,layer,showNames,movingUnit,focusBounds,if(nearby)focusCountry else "",focusRevision,countryLabels=previewLabels)
   Surface(Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(8.dp),color=Color(0xE921323B),shape=MaterialTheme.shapes.medium){
    Column(horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally){
     Text("北 ↑",color=Color.White,style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(top=5.dp))
     TextButton(onClick={zoomMap(1.35)},modifier=Modifier.size(48.dp).testTag("global-atlas-zoom-in").semantics{contentDescription="放大地图"},contentPadding=PaddingValues(0.dp)){Text("＋",color=Color.White,style=MaterialTheme.typography.titleLarge)}
     HorizontalDivider(Modifier.width(30.dp),color=Color.White.copy(alpha=.2f))
     TextButton(onClick={zoomMap(1.0/1.35)},modifier=Modifier.size(48.dp).testTag("global-atlas-zoom-out").semantics{contentDescription="缩小地图"},contentPadding=PaddingValues(0.dp)){Text("−",color=Color.White,style=MaterialTheme.typography.titleLarge)}
    }
   }
   Surface(Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(6.dp),color=Color(0xD921323B),shape=MaterialTheme.shapes.small){
    Text(when(layer){"外交"->"本国 青 · 敌对 红 · 友好 绿";"发展"->"颜色越亮 · 城市平均发展越高";"建设"->"绿色越亮 · 建筑总等级越高 · 金边为选中国";"资源"->"架空资源：绿 农业 · 褐 矿业 · 蓝 商贸 · 越亮开发越高";else->"本国 青 · 选中 金 · 战区 红 · 驻地 圆点"},color=Color.White,style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(6.dp))
   }
  }
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
   FilterChip(nearby,{nearby=true;focusRevision++},label={Text("周边")},enabled=focusCountry.isNotEmpty()&&focusBounds!=null||!nearby&&focusCountry.isNotEmpty())
   FilterChip(!nearby,{nearby=false;camera.value=AtlasCamera(.0001)},label={Text("全球")})
   TextButton(onClick={playing=false;showNeighbors=true},enabled=focusCountry.isNotEmpty()){Text("邻国 · ${neighbors.size}")}
   TextButton(onClick={if(nearby&&focusBounds!=null)focusRevision++ else camera.value=AtlasCamera(.0001)}){Text("复位")}
   TextButton(onClick={playing=false;showMapOptions=true},modifier=Modifier.testTag("global-atlas-display")){Text("图层与显示")}
   if(onImportMap!=null)TextButton(onClick={playing=false;showImportMap=true},enabled=!saving&&!mapLoading,modifier=Modifier.testTag("global-custom-import")){Text("导入自定义地图")}
  }
  Text(if(saving)"正在保存地图进度…"else campaign?.notes?.lastOrNull()?.take(90)?:("双指缩放、拖动 · 点疆域或城市 · "+if(atlas.countryLevel)"国家级地图"else"独立区域地图"),style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
 }
 }
 GlobalPreviewSection {
 if(showControls)campaign?.let{c->AlertDialog(onDismissRequest={showControls=false},title={Text("纪年菜单")},text={Column(Modifier.fillMaxWidth().heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  ChronicleMenuGroup("治国与人物",listOf("中央建设与任官" to {manageTarget=null;appointFirst=false;showConstruction=true},"军政" to {showUnits=true},"朝堂" to {showCivic=true},"政制改革" to {showPolitics=true},"人物" to {showLife=true},"科技" to {showDevelopment=true},"海贸与舰队" to {showSea=true},"资源市场" to {showMarket=true})){showControls=false}
  HorizontalDivider()
  ChronicleMenuGroup("天下与史册",listOf("天下形势" to {showOverview=true},"疆域回放" to {showHistory=true},"世界事件" to {showEvents=true},"史册与AI" to {showChronicle=true})){showControls=false}
  HorizontalDivider()
  OutlinedButton(onClick={rules=GlobalScenarioRules.from(c);showControls=false;showSettings=true},enabled=!saving,modifier=Modifier.fillMaxWidth().testTag("global-world-settings")){Text("统一世界设置")}
  modelSettings?.invoke()
  if(onImportMap!=null)OutlinedButton(onClick={showControls=false;showImportMap=true},enabled=!saving&&!mapLoading,modifier=Modifier.fillMaxWidth()){Text("导入自定义地图")}
  if(c.powerFantasy)OutlinedButton(onClick={showControls=false;showPerks=true},modifier=Modifier.fillMaxWidth(),enabled=!saving){Text("爽文特权设置")}
 }},confirmButton={TextButton(onClick={showControls=false}){Text("关闭")}})}
 if(showPolitics)campaign?.let{game->GlobalPoliticsDialog(game,saving,{institution->change{GlobalEraSociety.reform(game,institution)}},{showPolitics=false})}
 if(confirmEraAdapt)campaign?.let{game->AlertDialog(onDismissRequest={confirmEraAdapt=false},title={Text("为现有纪年生成时代国情")},text={Text("按${game.era}补全尚未生成的政体、思想和治理资料，替换仍使用原图名称的国家。手动更名、疆域、资金、人物、历史及已有制度保留。生成后按新制度结算年度行政成本与税收稳定性。")},confirmButton={TextButton(onClick={change{GlobalEraSociety.apply(atlas,game,true)};confirmEraAdapt=false},enabled=!saving&&GlobalLifeEngine.canGovern(game)){Text("确认生成")}},dismissButton={TextButton(onClick={confirmEraAdapt=false}){Text("取消")}})}
 if(showGuide)GlobalGuideDialog(atlas,campaign,saving,{action->
  showGuide=false
  when(action){
   "choose"->{selected="";query="";tab="国家";showSearch=true}
   "build"->{manageTarget=null;appointFirst=false;showConstruction=true}
   "appoint"->{manageTarget=null;appointFirst=true;showConstruction=true}
   "country"->campaign?.let{select(AtlasSelection("country",it.home))}
   "month"->campaign?.let{current->change{GlobalCampaignEngine.advanceMonth(atlas,current)}}
   "person"->showLife=true
   "history"->showChronicle=true
  }
 },{showGuide=false})
 if(showConstruction)campaign?.let{game->GlobalConstructionDialog(atlas,game,manageTarget,saving,{op->change{op(game)}},{showConstruction=false;manageTarget=null;appointFirst=false},appointFirst)}
 if(showImportMap)AlertDialog(onDismissRequest={showImportMap=false},title={Text("导入自定义地图")},text={Text("支持 A+ .map 和兼容 ZIP 地图。新地图沿用当前时代和开局年份；已有存档优先恢复原时代与年份。地图边界仍以文件为准。")},confirmButton={TextButton(onClick={showImportMap=false;onImportMap?.invoke(campaign?.era?:era,campaign?.year?.coerceIn(-5000,3000)?:year.toIntOrNull()?.coerceIn(-5000,3000)?:1000)},enabled=!saving&&!mapLoading,modifier=Modifier.testTag("global-custom-import-confirm")){Text("选择文件")}},dismissButton={TextButton(onClick={showImportMap=false}){Text("取消")}})
 if(showSetup&&campaign==null)AlertDialog(onDismissRequest={if(!saving)showSetup=false},title={Text("统一开局设置",modifier=Modifier.testTag("global-setup-title"))},text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text("本国："+countryName(home),style=MaterialTheme.typography.titleMedium)
  Text(if(powerFantasy)"爽文模式 · 独立存档"else"标准模式 · 独立存档")
  if(preset!=null){Text(preset.label,modifier=Modifier.testTag("global-setup-preset"),style=MaterialTheme.typography.titleSmall);Text("底图确定时代与开局年份。返回地图选择可切换历史剧本；初始人口与经济仍为模拟值。",style=MaterialTheme.typography.bodySmall)}else{
   Text("当前时代：$era · 开局年份：$year。自定义底图疆域以原文件为准，修改时代或年份不会替换地图。",modifier=Modifier.testTag("global-setup-preset"),style=MaterialTheme.typography.bodySmall)
   Row(Modifier.horizontalScroll(rememberScrollState())){GlobalCampaignEngine.eras.forEach{e->FilterChip(era==e,{era=e},label={Text(e)},enabled=!saving)}}
   OutlinedTextField(year,{year=it.take(6)},label={Text("开局年份（公元前用负数）")},singleLine=true,enabled=!saving)
  }
  if(preset==null){ChronicleRuleSwitch("按时代重生成架空国名",adaptNames,!saving){adaptNames=it};Text("地图形状、国家ID与地区归属不变。原始国名可用于搜索。",style=MaterialTheme.typography.bodySmall)}
  eraPreview[home]?.let{p->Text("${p.name} · ${p.identity.institution} · ${p.identity.thought}");Text("统治者称谓：${p.identity.rulerTitle} · ${p.identity.economicFocus}",style=MaterialTheme.typography.bodySmall)}
  GlobalPersonFields(personName,{personName=it},personRole,{personRole=it},personAge,{personAge=it})
  OutlinedButton(onClick={val seed=kotlin.random.Random.nextLong();randomSeed=seed;personName=GlobalAppointments.name(seed);personAge=kotlin.random.Random.nextInt(18,66).toString()},enabled=!saving){Text("随机生成人物与地区资源")}
  TextButton(onClick={atlas.regions.map{it.sourceOwner}.distinct().randomOrNull()?.let{home=it}},enabled=!saving){Text("随机选择本国")}
  if(randomSeed!=null)Text("随机世界种子将随存档保存。",style=MaterialTheme.typography.bodySmall)
  HorizontalDivider();Text("世界模拟规则",style=MaterialTheme.typography.titleSmall)
  GlobalScenarioRuleFields(rules,!saving,true){rules=it}
  if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(onClick={
  val id=home;val e=era;val y=year.toInt();val name=personName.trim();val role=personRole;val age=personAge.toInt();val chosen=rules
  val seed=randomSeed?:hash.take(15).toLong(16);val rename=adaptNames
  change{chosen.apply(atlas,GlobalEraSociety.apply(atlas,GlobalCampaignEngine.create(atlas,hash,id,e,y,seed,powerFantasy,name,role,age),rename))}
 },enabled=!saving&&home in countries&&year.toIntOrNull()?.let{it in -5000..3000}==true&&GlobalLifeEngine.nameValid(personName.trim())&&personAge.toIntOrNull()?.let{it in 18..65}==true){Text(if(powerFantasy)"开启爽文纪年"else"开启全球纪年")}},dismissButton={TextButton(onClick={showSetup=false},enabled=!saving){Text("取消")}})
 if(showSettings)campaign?.let{c->AlertDialog(onDismissRequest={if(!saving)showSettings=false},title={Text("统一世界设置")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
  GlobalScenarioRuleFields(rules,!saving,c.fallenStates.isEmpty()){rules=it}
  if(c.fallenStates.isNotEmpty())Text("存在亡国国家，复国后才能关闭国家兴衰。",style=MaterialTheme.typography.bodySmall)
  Text("应用后保存到当前纪年；不回溯修改已经发生的历史。",style=MaterialTheme.typography.bodySmall)
 }},confirmButton={TextButton(onClick={val chosen=rules;change{chosen.apply(atlas,c)};showSettings=false},enabled=!saving){Text("保存设置")}},dismissButton={TextButton(onClick={showSettings=false},enabled=!saving){Text("取消")}})}
 }
 GlobalPreviewSection {
 if(showMapOptions)AlertDialog(onDismissRequest={showMapOptions=false},title={Text("地图显示")},text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text("地图图层",style=MaterialTheme.typography.titleSmall)
  Choices(listOf("疆域","外交","发展","资源","建设"),layer,{layer=it})
  ChronicleRuleSwitch("显示城市",showCities,true){showCities=it}
  ChronicleRuleSwitch("显示驻地",showUnitMarkers,true){showUnitMarkers=it}
  ChronicleRuleSwitch("显示国名",showNames,true){showNames=it}
  TextButton(onClick={selected="";focusRevision++;nearby=true;showMapOptions=false}){Text("回到本国")}
 }},confirmButton={TextButton(onClick={showMapOptions=false}){Text("完成")}})
 if(showNeighbors)AlertDialog(onDismissRequest={showNeighbors=false},title={Text(countryName(focusCountry)+" · 陆地邻国")},text={Column(Modifier.fillMaxWidth().heightIn(max=400.dp)){
  Text("根据当前归属和共享边界计算；海上邻国不计入。",style=MaterialTheme.typography.bodySmall)
  if(neighbors.isEmpty())Text("暂无可确认的陆地邻国")
  LazyColumn(Modifier.heightIn(max=320.dp)){items(neighbors,key={it}){id->OutlinedButton(onClick={showNeighbors=false;nearby=true;selected=id;focusRevision++},modifier=Modifier.fillMaxWidth()){Text(countryName(id)+" · "+(regionCounts[id]?:0)+"区域")}}}
 }},confirmButton={TextButton(onClick={showNeighbors=false}){Text("关闭")}})
 if(showEvents)campaign?.let{game->AlertDialog(onDismissRequest={showEvents=false},title={Text("世界事件")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("架空随机历史事件",Modifier.weight(1f));Switch(game.historicalEvents,{enabled->change{game.copy(historicalEvents=enabled)}},enabled=!saving)}
  Text("每年最多两项，可能影响国家经济与稳定。关闭后保留历史；并非真实历史事件。",style=MaterialTheme.typography.bodySmall)
  if(game.worldEvents.isEmpty())Text("暂无事件记录")
  game.worldEvents.asReversed().take(24).forEach{event->HorizontalDivider();Text("${event.year}年 · ${countryName(event.country)} · ${event.kind}");Text("国库变化 ${event.treasuryDelta} · 稳定变化 ${event.stabilityDelta} · 繁荣变化 ${event.prosperityDelta}",style=MaterialTheme.typography.bodySmall)}
 }},confirmButton={TextButton(onClick={showEvents=false}){Text("关闭")}})}
 if(showMarket)campaign?.let{game->GlobalLivingEconomyDialog(game,focusCountry.ifBlank{game.home},{enabled->change{GlobalLivingEconomy.setEnabled(game,enabled)}}){showMarket=false}}
 if(showOverview)campaign?.let{game->GlobalCountryOverviewDialog(atlas,game,{id->showOverview=false;select(AtlasSelection("country",id))}){showOverview=false}}
 if(showHistory)campaign?.let{game->GlobalTerritoryReplay(atlas,game){showHistory=false}}
 if(showSearch)AlertDialog(onDismissRequest={showSearch=false},title={Text("地图检索")},text={Column(Modifier.fillMaxWidth().heightIn(max=420.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("国家","地区","城市").forEach{kind->FilterChip(tab==kind,{tab=kind;query=""},label={Text(kind)},modifier=Modifier.testTag("global-search-$kind"))}}
  OutlinedTextField(query,{query=it.take(80)},label={Text("查找"+tab)},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("global-atlas-query"))
  if(tab=="地区")Text("最多显示200个匹配地区；输入名称、ID或所属国家缩小范围。",style=MaterialTheme.typography.bodySmall)
  if(tab=="城市"&&selected.isNotBlank())TextButton(onClick={selected=""}){Text("搜索全部城市")}
  LazyColumn(Modifier.heightIn(max=300.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
   if(tab=="国家")items((campaign?.countries?.keys?:countries.keys).filter{countryName(it).contains(query,true)||it.contains(query,true)||countries[it]?.sourceName?.contains(query,true)==true}.sortedBy{countryName(it)},key={it}){id->
    OutlinedButton(onClick={showSearch=false;select(AtlasSelection("country",id))},modifier=Modifier.fillMaxWidth().testTag("global-atlas-country-$id")){Column(Modifier.weight(1f)){Text(countryName(id));countries[id]?.sourceName?.takeIf{it!=countryName(id)}?.let{Text("原图：$it",style=MaterialTheme.typography.labelSmall)};Text("${regionCounts[id]?:0}区域 · ${cityCounts[id]?:0}城市",style=MaterialTheme.typography.labelSmall)}}
   }else if(tab=="地区")items(atlas.regions.asSequence().filter{it.sourceName.contains(query,true)||it.id.contains(query,true)||countryName(regionOwner[it.id]).contains(query,true)}.sortedWith(compareBy<AtlasRegion>{it.sourceName}.thenBy{it.id}).take(200).toList(),key={it.id}){region->
    OutlinedButton(onClick={showSearch=false;select(AtlasSelection("region",region.id))},modifier=Modifier.fillMaxWidth().testTag("global-atlas-region-${region.id}")){Column(Modifier.weight(1f)){Text(region.sourceName.ifBlank{region.id});Text("当前归属：${countryName(regionOwner[region.id])}",style=MaterialTheme.typography.labelSmall)}}
   }else items(atlas.cities.filter{(selected.isEmpty()||regionOwner[it.regionId]==selected)&&(it.name.contains(query,true)||it.id.contains(query,true))}.sortedBy{it.name},key={it.id}){c->
    OutlinedButton(onClick={showSearch=false;select(AtlasSelection("city",c.id));if(!nearby)camera.value=AtlasCamera(4.0,c.point.lon+180,90-c.point.lat)},modifier=Modifier.fillMaxWidth()){Column(Modifier.weight(1f)){Text(c.name.ifBlank{c.id}+(if(GlobalSyntheticCities.generated(c.id))" · 架空城邑"else""));Text(countryName(c.regionId?.let{regionOwner[it]}),style=MaterialTheme.typography.labelSmall)}}
   }
  }
 }},confirmButton={TextButton(onClick={showSearch=false}){Text("关闭")}})
 }
 GlobalPreviewSection {
 if(moveRegion!=null&&movingUnit!=null)campaign?.let{game->val dest=moveRegion!!;val unit=movingUnit!!
  AlertDialog(onDismissRequest={moveRegion=null},title={Text("确认地图调防")},text={Text("${game.units.firstOrNull{it.id==unit}?.name?:"部队"} → ${regions[dest]?.sourceName?.ifBlank{dest}?:dest}。预计${GlobalMarchEngine.route(atlas,game,unit,dest,borders).size}个月，每月通过一个相邻本国区域。")},confirmButton={TextButton(onClick={change{GlobalMarchEngine.order(atlas,game,unit,dest)};moveRegion=null;movingUnit=null},enabled=!saving){Text("确认调防")}},dismissButton={TextButton(onClick={moveRegion=null}){Text("取消")}})
 }
 if(showCivic)campaign?.let{game->
  val n=game.countries.getValue(game.home);val civic=game.civic
  AlertDialog(onDismissRequest={if(!saving)showCivic=false},title={Text("朝堂与民生")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   if(civic==null){
    Text("可选朝堂系统：启用后增加官员俸禄、年度民生事件和地方巡游；原存档默认不启用。")
    Button(onClick={change{GlobalCivicEngine.enable(game)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)){Text("启用朝堂治理")}
   }else{
    Text("每个官职每年限一次任免；有俸禄支出。")
    Text("年度政策：${civic.policy}。派系立场影响忠诚；两名官员忠诚低于25时，年度稳定下降2。")
    Row(Modifier.horizontalScroll(rememberScrollState())){GlobalCivicEngine.policies.forEach{policy->FilterChip(civic.policy==policy,{change{GlobalCivicEngine.setPolicy(game,policy)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&civic.lastPolicyYear!=game.year&&civic.policy!=policy,label={Text(policy)})}}
    GlobalCivicEngine.offices.forEach{office->
     HorizontalDivider();val m=civic.ministers[office]
     Text(GlobalCivicEngine.officeName(game.era,office),style=MaterialTheme.typography.titleSmall)
     Text(if(m==null)"空缺"else"${m.name} · 能力${m.ability} · 忠诚${m.loyalty} · 派系${m.faction}")
     var name by remember(office){mutableStateOf("")}
     OutlinedTextField(name,{name=it.take(32)},label={Text("候任官员姓名")},singleLine=true)
      TextButton(onClick={name=GlobalAppointments.name(kotlin.random.Random.nextLong())},enabled=!saving){Text("随机官员姓名")}
     OutlinedButton(onClick={change{GlobalCivicEngine.appoint(game,office,name.trim())}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&civic.changed[office]!=game.year&&n.treasury>=10&&GlobalLifeEngine.nameValid(name.trim())){Text("任命／更换 · 10")}
     if(m!=null)TextButton(onClick={change{GlobalCivicEngine.remove(game,office)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&civic.changed[office]!=game.year){Text("免职")}
    }
    HorizontalDivider();Text("年度民生事件",style=MaterialTheme.typography.titleSmall)
    val event=civic.pending
    if(event==null)Text("暂无待处理事件")else{
     Text("${cities[event.city]?.name?:event.city} · ${event.kind}")
     Text(when(event.kind){"歉收"->"不拨款将降低稳定；拨款可改善稳定。";"商贸集会"->"拨款可改善繁荣。";else->"拨款支持文教，改善繁荣。"})
     OutlinedButton(onClick={change{GlobalCivicEngine.respond(atlas,game,true)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&n.treasury>=GlobalCivicEngine.eventCost(event.kind)){Text("拨款处理 · ${GlobalCivicEngine.eventCost(event.kind)}")}
     TextButton(onClick={change{GlobalCivicEngine.respond(atlas,game,false)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)){Text("不拨款")}
    }
   }
   if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={showCivic=false},enabled=!saving){Text("关闭")}})
 }
 if(showDevelopment)campaign?.let{game->
  val n=game.countries.getValue(game.home)
  AlertDialog(onDismissRequest={if(!saving)showDevelopment=false},title={Text("国家科技与发展")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("研究需要资金，次年完成。农业和工艺增加年度收入；航运增加双边海贸收益；教育提升子嗣培养效果。",style=MaterialTheme.typography.bodySmall)
   n.research?.let{Text("在研：${GlobalDevelopmentEngine.fieldName(game.era,it.field)} · ${it.dueYear}年完成")}
   GlobalDevelopmentEngine.fields.forEach{field->
    val level=n.technology[field]?:0;val cost=GlobalDevelopmentEngine.researchCost(n,field)
    Text("${GlobalDevelopmentEngine.fieldName(game.era,field)} · $level/5")
    OutlinedButton(onClick={change{GlobalDevelopmentEngine.research(game,field)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&n.research==null&&level<5&&n.treasury>=cost&&game.year<9999){Text("研究 · $cost")}
   }
   if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={showDevelopment=false},enabled=!saving){Text("关闭")}})
 }
 if(showUnits)campaign?.let{game->
  val n=game.countries.getValue(game.home)
  val domestic=atlas.regions.filter{regionOwner[it.id]==game.home}
  
  
  
  AlertDialog(onDismissRequest={if(!saving)showUnits=false},title={Text("军政 · 虚构编制")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   val ownUnits=game.units.filter{it.owner==game.home}
   ChronicleStatGrid(listOf("本国编制" to "${ownUnits.size}/20","行军中" to game.marches.count{m->ownUnits.any{it.id==m.unitId}}.toString()))
   Text("战备≥30可参战；驻地和平且未受命时可付费补充。外国编制：${game.units.count{it.owner!=game.home}}支 · "+if(game.autonomousWorld)"NPC自主军政开启"else"NPC自主军政关闭（在模拟规则中开启）",style=MaterialTheme.typography.bodySmall)
   ChronicleSection("新建编制",initiallyOpen=ownUnits.isEmpty()){
   OutlinedButton(onClick={pickingStation=true;showUnits=false;picked=null;movingUnit=null;selected=game.home;nearby=true;focusRevision++;failure=""},enabled=!saving&&GlobalLifeEngine.canGovern(game),modifier=Modifier.fillMaxWidth().testTag("global-pick-station")){Text("在地图上选择驻地")}
    OutlinedTextField(stationSearch,{stationSearch=it.take(80)},label={Text("查找本国驻地")},singleLine=true)
   domestic.filter{it.sourceName.contains(stationSearch,true)||it.id.contains(stationSearch,true)}.take(6).forEach{r->FilterChip(station==r.id,{station=r.id},label={Text(r.sourceName.ifBlank{r.id})})}
   Text("所选驻地：${regions[station]?.sourceName?:station.ifBlank{"未选择"}}",modifier=Modifier.testTag("global-station-selected"))
   OutlinedTextField(unitName,{unitName=it.take(32)},label={Text("编制名称")},singleLine=true)
    TextButton(onClick={unitName=listOf("镇远","安疆","威武","定远","长风","护国","青云","靖边").random()+(if(game.era in listOf("近代","现代"))"旅"else"营")},enabled=!saving){Text("随机编制名称")}
   Button(onClick={change{GlobalUnitEngine.create(atlas,game,station,unitName.trim())}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&regionOwner[station]==game.home&&!GlobalConstruction.blocked(game,station)&&GlobalLifeEngine.nameValid(unitName.trim())&&game.units.count{it.owner==game.home}<20&&(GlobalCampaignEngine.perk(game,"FREE_BUILD")||n.treasury>=GlobalUnitEngine.cost)){Text("建立编制")}
   }
   ownUnits.forEach{unit->
    ChronicleSection(unit.name,initiallyOpen=false){
    Text("驻地："+(regions[unit.region]?.sourceName?:unit.region),style=MaterialTheme.typography.bodySmall)
    ChronicleMeter("战备",unit.readiness)
    val supply=GlobalUnitEngine.supplyPlan(atlas,game,unit.id)
    val fullSupply=GlobalUnitEngine.supplyPlan(atlas,game,unit.id,100)
    Row(Modifier.horizontalScroll(rememberScrollState())){OutlinedButton(onClick={change{GlobalUnitEngine.supply(atlas,game,unit.id)}},enabled=!saving&&supply.problem==null,modifier=Modifier.testTag("global-unit-supply-${unit.id}")){Text("补充${supply.gain} · ${supply.cost}")};TextButton(onClick={change{GlobalUnitEngine.supply(atlas,game,unit.id,100)}},enabled=!saving&&fullSupply.problem==null){Text("补满 · ${fullSupply.cost}")}}
    supply.problem?.let{Text(it,style=MaterialTheme.typography.labelSmall)}
    TextButton(onClick={movingUnit=unit.id;showUnits=false;picked=null;failure=""},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&regionOwner[unit.region]==game.home&&!GlobalMarchEngine.locked(game,unit.id)){Text("地图选择调防／进攻")}
    TextButton(onClick={change{GlobalMarchEngine.order(atlas,game,unit.id,station)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&regionOwner[station]==game.home&&station!=unit.region&&regionOwner[unit.region]==game.home&&!GlobalMarchEngine.locked(game,unit.id)){Text("行军至所选驻地")}
    game.marches.firstOrNull{it.unitId==unit.id}?.let{march->Text("行军中 · 剩余${march.remaining.size}月");TextButton(onClick={change{GlobalMarchEngine.cancel(game,unit.id)}},enabled=!saving&&GlobalLifeEngine.canGovern(game)){Text("撤销行军")}}
    var confirm by remember(unit.id){mutableStateOf(false)}
    if(!confirm)TextButton(onClick={confirm=true},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&!GlobalMarchEngine.locked(game,unit.id)){Text("解除编制")}else{TextButton(onClick={change{GlobalUnitEngine.dismiss(game,unit.id)};confirm=false},enabled=!saving){Text("确认解除")};TextButton(onClick={confirm=false}){Text("取消")}}
    }
   }
   if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={showUnits=false},enabled=!saving){Text("关闭")}})
 }
 }
 GlobalPreviewSection {
 if(showChronicle)campaign?.let{game->
  AlertDialog(onDismissRequest={showChronicle=false},title={Text("纪年史册与本地 AI")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("规则史册是事实记录，AI 演绎仅供阅读。",style=MaterialTheme.typography.bodySmall)
   Button(onClick={if(!narrating){narrating=true;narrative="";narrationJob=scope.launch{try{narrative=localNarrate("虚构纪年 ${game.era} ${game.year}年；"+game.notes.takeLast(4).joinToString("；").takeLast(450))}catch(e:CancellationException){narrative="已取消演绎；规则史册仍有效。";throw e}catch(e:Exception){narrative="本地模型未能生成，原始史册仍有效。"}finally{narrating=false;narrationJob=null}}}},enabled=!narrating&&!saving){Text(if(narrating)"本地AI演绎中…"else"本地AI演绎史册")}
   if(narrating)TextButton(onClick={narrationJob?.cancel()}){Text("取消本地演绎")}
   if(narrative.isNotBlank()){Text("AI演绎（非事实记录）",style=MaterialTheme.typography.labelMedium);Text(narrative)}
   HorizontalDivider()
   game.notes.asReversed().forEach{Text(it,style=MaterialTheme.typography.bodySmall)}
  }},confirmButton={TextButton(onClick={showChronicle=false}){Text("关闭")}})
 }
 if(showLife)campaign?.let{game->
  AlertDialog(onDismissRequest={if(!saving)showLife=false},title={Text("人物生涯 · 史官列传")},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
   val p=game.actor
   if(p!=null){
    Text("${p.name} · ${p.role} · ${p.age}岁",style=MaterialTheme.typography.titleMedium)
    ChronicleStatGrid(listOf("年龄" to "${p.age}岁","私产" to p.wealth.toString(),"能力" to p.ability.toString(),"声望" to p.reputation.toString()))
    ChronicleMeter("健康",p.health)
    Text("今年行动 ${p.yearlyActions}/3 · ${if(!p.alive)"已故"else if(p.retired)"已退隐"else"生涯进行中"}")
    if(p.alive&&!p.retired){
     ChronicleSection("个人行动与升迁"){
     GlobalLifeEngine.actions.filter{kind->when(kind){"经商"->p.role in listOf("商人","平民");"军学"->p.role in listOf("君主","皇族","将领");"政务"->p.role in listOf("官员","君主","皇族");else->true}}.forEach{kind->OutlinedButton(onClick={change{GlobalLifeEngine.action(game,kind)}},enabled=!saving&&p.yearlyActions<3&&when(kind){"学习"->p.wealth>=5;"行善"->p.wealth>=4;else->true},modifier=Modifier.fillMaxWidth()){Text(kind)}}
     GlobalLifeEngine.promotion(game)?.let{role->OutlinedButton(onClick={change{GlobalLifeEngine.promote(game)}},enabled=!saving){Text("申请转任：$role")}}
     if(p.career.isNotEmpty())Text(p.career.joinToString("；"),style=MaterialTheme.typography.bodySmall)
     }
     game.social.encounter?.let{e->HorizontalDivider();Text("出游相遇：${e.kind}");Text("参与交流或帮助，支出4私产；不形成司法证据。");OutlinedButton(onClick={change{GlobalSocialEngine.respond(atlas,game,true)}},enabled=!saving&&p.wealth>=4){Text("参与／帮助")};TextButton(onClick={change{GlobalSocialEngine.respond(atlas,game,false)}},enabled=!saving){Text("告别")}}
     ChronicleSection("社会交往",initiallyOpen=false){GlobalSocialFields(game,saving,{name,profession->change{GlobalSocialEngine.meet(game,name,profession)}},{id->change{GlobalSocialEngine.converse(game,id)}})}
     if(game.powerFantasy){if(GlobalCampaignEngine.perk(game,"PERSON_BOOST"))TextButton(onClick={change{GlobalLifeEngine.power(game,"PERSON_BOOST")}},enabled=!saving){Text("人物属性满值（爽文）")};if(GlobalCampaignEngine.perk(game,"PERSON_WEALTH"))TextButton(onClick={change{GlobalLifeEngine.power(game,"PERSON_WEALTH")}},enabled=!saving){Text("个人财富补满（爽文）")}}
     ChronicleSection("家族与继承",initiallyOpen=false){GlobalFamilyFields(game,saving,{change{GlobalFamilyEngine.marry(game,it)}},{change{GlobalFamilyEngine.addChild(game,it)}},{change{GlobalFamilyEngine.educate(game,it)}},{change{GlobalFamilyEngine.setAutonomy(game,it)}},{change{GlobalFamilyEngine.nominate(game,it)}})}
     var confirmRetire by remember(p.id){mutableStateOf(false)}
     if(!confirmRetire)TextButton(onClick={confirmRetire=true},enabled=!saving){Text("结束此人生涯")}else{Text("退隐后归档，世界继续；本人物不能恢复为在职状态。");Button(onClick={change{GlobalLifeEngine.retire(game)};confirmRetire=false},enabled=!saving){Text("确认退隐")};TextButton(onClick={confirmRetire=false}){Text("取消")}}
    }
   }
   if(p==null||!p.alive||p.retired){
    val heirs=GlobalFamilyEngine.eligible(game)
    val designated=p?.let{game.nominatedHeirs[it.id]}
    if(p?.role=="君主"&&game.era in listOf("古代","中世纪","架空")&&heirs.any{it.id==designated})Text("另选指定继承人之外的成年子嗣将使国家稳定下降3。")
    heirs.forEach{child->OutlinedButton(onClick={change{GlobalFamilyEngine.inherit(game,child.id)}},enabled=!saving){Text("承继家族：${child.name} · ${game.year-child.birthYear}岁"+if(child.id==designated)" · 指定"else"")}}
    Text("或选择下一位虚构人物，在原世界继续生活")
    GlobalPersonFields(personName,{personName=it},personRole,{personRole=it},personAge,{personAge=it})
    Button(onClick={change{GlobalLifeEngine.newPerson(game,personName.trim(),personRole,personAge.toInt())}},enabled=!saving&&GlobalLifeEngine.nameValid(personName.trim())&&personAge.toIntOrNull()?.let{it in 18..65}==true){Text("开启新人生")}
   }
   if(game.reigns.isNotEmpty()){HorizontalDivider();Text("王统与君主交接",style=MaterialTheme.typography.titleMedium);game.reigns.asReversed().take(12).forEach{r->Text("第${r.lineage}系 · ${r.name} · ${r.accession}");Text("${r.startYear}年${r.startMonth+1}月 — "+(r.endYear?.let{"${it}年${(r.endMonth?:0)+1}月 · ${r.endReason}"}?:"在位"),style=MaterialTheme.typography.bodySmall)}}
   game.lifeRecords.asReversed().take(12).forEach{r->HorizontalDivider();Text("${r.name} · ${r.title} · ${r.reason}",style=MaterialTheme.typography.titleSmall);Text("${r.startYear}—${r.endYear} · ${r.age}岁${if(r.assisted)" · 爽文模式"else""}");r.facts.forEach{Text(it,style=MaterialTheme.typography.bodySmall)}}
   if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={showLife=false},enabled=!saving){Text("关闭")}})
 }
 if(showPerks)campaign?.takeIf{it.powerFantasy}?.let{game->
  AlertDialog(onDismissRequest={if(!saving)showPerks=false},title={Text("爽文特权 · 独立开关")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){
   Text("关闭特权不撤销既有游戏结果。普通存档无法启用。长生不老默认关闭。",style=MaterialTheme.typography.bodySmall)
   GlobalCampaignEngine.perks.forEach{(id,label)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,Modifier.weight(1f).padding(top=12.dp));Switch(checked=GlobalCampaignEngine.perk(game,id),onCheckedChange={enabled->change{GlobalCampaignEngine.setPerk(game,id,enabled)}},enabled=!saving)}}
  }},confirmButton={TextButton(onClick={showPerks=false},enabled=!saving){Text("完成")}})
 }
 }
 GlobalPreviewSection {
 if(showWar)campaign?.let{game->
  AlertDialog(onDismissRequest={if(!saving)showWar=false},title={Text("全球战事")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("同一交战双方最多三条独立战线，额外战线须有独立编制；旧战事年末结算，新开跨月陆战在3个月后结算。未开启国家兴衰时保护最后领地；开启后可兼并外国最后领地，玩家最后领地仍受保护。",style=MaterialTheme.typography.bodySmall)
   Text("陆上战线 ${game.wars.size} · 海上争端 ${if(game.seaConflict==null)0 else 1} · 历史战报 ${game.warHistory.size}")
   if(game.wars.isEmpty()&&game.seaConflict==null)Text("暂无进行中战事；推进时间后按模拟规则发生新事件。")
   game.seaConflict?.let{w->Text("海上争端：${countryName(w.attacker)} / ${countryName(w.defender)}")}
   game.wars.sortedByDescending{it.attacker==game.home||it.defender==game.home}.forEach{w->
    HorizontalDivider()
    Text("${countryName(w.attacker)} → ${countryName(w.defender)}",style=MaterialTheme.typography.titleSmall)
    Text("目标：${regions[w.target]?.sourceName?:w.target} · ${w.monthsRemaining?.let{"剩余${it}月"}?:"距年末${12-game.month}月"} · 当前归属 ${countryName(regionOwner[w.target])}")
    if(w.participantIds.isEmpty())Text("国家动员（未指定独立编制）")
    game.units.filter{it.id in w.participantIds}.forEach{unit->Text("${unit.name} · 战备${unit.readiness} · 驻地 ${regions[unit.region]?.sourceName?:unit.region}")}
    TextButton(onClick={showWar=false;movingUnit=null;pickingStation=false;select(AtlasSelection("region",w.target))}){Text("查看战区地图与详情")}
   }
   val opponents=(game.wars.flatMap{listOf(it.attacker to it.defender,it.defender to it.attacker)}+game.seaConflict?.let{listOf(it.attacker to it.defender,it.defender to it.attacker)}.orEmpty()).filter{it.first==game.home}.map{it.second}.distinct()
   opponents.forEach{opponent->var confirmPeace by remember(opponent){mutableStateOf(false)};val reason=GlobalPeaceEngine.problem(game,opponent);if(!confirmPeace)OutlinedButton(onClick={confirmPeace=true},enabled=!saving&&reason==null){Text("与${countryName(opponent)}议和 · 40")}else{Text("支付40，双方所有未结算战线停止、动员费不退、现有领土不变。");TextButton(onClick={change{GlobalPeaceEngine.negotiate(game,opponent)};confirmPeace=false},enabled=!saving&&reason==null){Text("确认议和")};TextButton(onClick={confirmPeace=false}){Text("取消")}}}
   game.truces.takeLast(24).forEach{t->Text("停战：${countryName(t.first)} / ${countryName(t.second)} · 至${t.untilYear}年初"+(t.mediator?.let{" · 调停 "+countryName(it)}?:""))}
   game.warHistory.asReversed().take(24).forEach{w->HorizontalDivider();Text("${w.year}年 · ${countryName(w.attacker)} / ${countryName(w.defender)}");Text("${regions[w.target]?.sourceName?:w.target} · ${w.result}",style=MaterialTheme.typography.bodySmall);TextButton(onClick={showWar=false;movingUnit=null;pickingStation=false;select(AtlasSelection("region",w.target))}){Text(if(regionOwner[w.target]==game.home)"查看并治理本国领地"else"查看当前领地")}}
  }},confirmButton={TextButton(onClick={showWar=false}){Text("关闭")}})
 }
 confirmWar?.let{target->campaign?.let{game->
  val selectedUnits=attackUnits.sorted()
  val reason=GlobalWarEngine.groupProblem(atlas,game,target,selectedUnits,borders)
  val eligible=GlobalWarEngine.eligibleUnits(atlas,game,target,borders)
  AlertDialog(onDismissRequest={confirmWar=null;attackUnits=emptySet()},title={Text("确认游戏内领地争夺")},text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
   Text("目标：${regions[target]?.sourceName?:target}；支付${GlobalWarEngine.groupCost(selectedUnits)}资金，关系降为0；${if(game.continuousWars&&borders.reaches(regionOwner,game.home,target))"3个月后"else"年末"}结算。")
   Text("选择前线编制（可选；未选使用原有国家动员公式）")
   FilterChip(selectedUnits.isEmpty(),{attackUnits=emptySet()},label={Text("国家动员")})
   eligible.forEach{unit->FilterChip(unit.id in attackUnits,{attackUnits=if(unit.id in attackUnits)attackUnits-unit.id else attackUnits+unit.id},enabled=unit.id in attackUnits||attackUnits.size<5,label={Text("${unit.name} · 战备${unit.readiness} · 加成${unit.readiness*30/100}")})}
   if(selectedUnits.isNotEmpty())Text("联合动员${selectedUnits.size}/5支 · 费用${GlobalWarEngine.groupCost(selectedUnits)} · 总加成上限90；全部编制锁定，胜利进驻目标、战备-15，失败战备-25。")
   if(reason!=null)Text(reason,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={change{GlobalWarEngine.declareGroup(atlas,game,target,selectedUnits)};confirmWar=null;attackUnits=emptySet();picked=null},enabled=!saving&&reason==null&&GlobalLifeEngine.canGovern(game)){Text("确认动员")}},dismissButton={TextButton(onClick={confirmWar=null;attackUnits=emptySet()}){Text("取消")}})
 }}
 if(showSea)campaign?.let{game->
  val n=game.countries.getValue(game.home);val can=GlobalLifeEngine.canGovern(game)
  AlertDialog(onDismissRequest={if(!saving)showSea=false},title={Text("海贸与舰队")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("架空航线由玩家指定两座城市和水域标记；原图缺少可航行海域数据，非真实港口或航路认证。",style=MaterialTheme.typography.bodySmall)
   Text("本国舰队规模 ${n.fleet}/20")
   Button(onClick={change{GlobalSeaEngine.build(game)}},enabled=can&&!saving&&n.fleet<20&&(GlobalCampaignEngine.perk(game,"FREE_BUILD")||n.treasury>=40)){Text("扩建舰队")}
   Text("本国港口：${cities[portA]?.name?:"请在本国城市面板指定"}")
   Text("外国港口：${cities[portB]?.name?:"请在外国城市面板指定"}")
   var waterQuery by remember{mutableStateOf("")}
   OutlinedTextField(waterQuery,{waterQuery=it.take(60)},label={Text("搜索水域标记")},singleLine=true)
   atlas.waters.filter{it.name.contains(waterQuery,true)}.take(6).forEach{w->FilterChip(water==w.id,{water=w.id},label={Text(w.name.ifBlank{w.id})})}
   Text("所选水域："+(atlas.waters.find{it.id==water}?.name?:"未选定"))
   Button(onClick={change{GlobalSeaEngine.register(atlas,game,GlobalSeaRoute(portA,portB,water))}},enabled=can&&!saving&&portA.isNotEmpty()&&portB.isNotEmpty()&&water.isNotEmpty()){Text("登记架空航线")}
   game.seaConflict?.let{Text("海战进行中 · 下一年结算")}
   game.seaAccess?.let{access->Text("本年度架空登陆资格：${cities[access.route.foreignCity]?.name}；选择对应外国城市预览领地争夺。");TextButton(onClick={showSea=false;select(AtlasSelection("city",access.route.foreignCity))}){Text("定位登陆目标")}}
   game.seaRoutes.forEach{route->HorizontalDivider();Text("${cities[route.homeCity]?.name} ↔ ${cities[route.foreignCity]?.name}");Text(atlas.waters.find{it.id==route.water}?.name.orEmpty(),style=MaterialTheme.typography.bodySmall)
    val pair=GlobalSeaEngine.owners(atlas,game,route)
    Text(if(pair?.first==game.home&&pair.second!=game.home)"航线待年度结算"else"归属变化，航线暂停")
    var confirm by remember(route){mutableStateOf(false)}
    if(!confirm)OutlinedButton(onClick={confirm=true},enabled=can&&!saving&&n.fleet>0&&n.treasury>=30&&game.seaConflict==null&&pair?.first==game.home&&pair.second!=game.home){Text("预览海上争端")}else{Text("支付30资金，下一年结算舰队胜负；不改变陆地归属。");TextButton(onClick={change{GlobalSeaEngine.challenge(atlas,game,route)};confirm=false},enabled=!saving){Text("确认动员")};TextButton(onClick={confirm=false}){Text("取消")}}
   }
   if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={showSea=false},enabled=!saving){Text("关闭")}})
 }
 }
 GlobalPreviewSection {
 chatCountry?.let{id->campaign?.let{c->GlobalRoleChatDialog(c,id,localChat,chatSite,{card,q,a,source->
  check(!saving&&!mapLoading){"存档正在保存"}
  saving=true
  try{val current=requireNotNull(campaign);val next=GlobalDialogue.append(current,card,q,a,source);persist(next);campaign=next;failure=""}finally{saving=false}
 }){chatCountry=null;chatSite=null}}}
 }
 GlobalPreviewSection {
 picked?.let{s->
  val id=owner(s);val c=cities[s.id];val r=regions[s.id]
  AlertDialog(onDismissRequest={picked=null},title={Column{Text((c?.name?:r?.sourceName?:countryName(id)).ifBlank{s.id},maxLines=2,overflow=TextOverflow.Ellipsis);Text(if(id==home)"本国政务"else"地方与外交",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.secondary)}},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(when{id==null->"归属待确认";home.isEmpty()->"未设玩家国家";id==home->"剧本本国";else->"剧本外国"})
   Text("当前归属："+countryName(id))
   campaign?.let{game->
    val region=r?.id?:c?.regionId
    if(region!=null){
     val troops=game.units.filter{it.region==region&&it.owner==id}
     Text("驻地编制：${troops.size}支")
     troops.forEach{unit->Text("${unit.name} · 战备${unit.readiness}")
      if(unit.owner==game.home){val supply=GlobalUnitEngine.supplyPlan(atlas,game,unit.id)
       TextButton(onClick={change{GlobalUnitEngine.supply(atlas,game,unit.id)}},enabled=!saving&&supply.problem==null){Text("补充战备 · ${supply.cost}")}
       TextButton(onClick={movingUnit=unit.id;picked=null;failure=""},enabled=!saving&&GlobalLifeEngine.canGovern(game)&&!GlobalMarchEngine.locked(game,unit.id)){Text("选择地图调防")}
      }
     }
    }else if(s.kind=="country"&&id!=null){val troops=game.units.filter{it.owner==id};Text("全国编制：${troops.size}支 · 行军${game.marches.count{march->troops.any{it.id==march.unitId}}}支");troops.take(20).forEach{unit->Text("${unit.name} · ${regions[unit.region]?.sourceName?:unit.region} · 战备${unit.readiness}",style=MaterialTheme.typography.bodySmall)}}
   }
   if(r!=null&&regionOwner[r.id]!=r.sourceOwner)Text("原始地图归属："+(countries[r.sourceOwner]?.sourceName?:r.sourceOwner))
   if(c!=null){Text("坐标：${c.point.lon}, ${c.point.lat}");Text("区域："+(c.regionId?.let{regions[it]?.sourceName}?.ifBlank{c.regionId.orEmpty()}?:"待确认"))}
   if(id!=null){if(s.kind=="country")Text("${regionCounts[id]?:0} 区域 · ${cityCounts[id]?:0} 城市")else if(r!=null)Text("本区域城市：${atlas.cities.count{it.regionId==r.id}}")
    val game=campaign
    if(game==null){
     if((regionCounts[id]?:0)>0)Button(onClick={home=id;picked=null;showSetup=true},enabled=!saving){Text("选择本国并设置开局")}
    }else{
     val n=game.countries.getValue(id)
     if(s.kind=="country"){
      countries[id]?.sourceName?.takeIf{it!=n.name}?.let{Text("原图国名：$it",style=MaterialTheme.typography.bodySmall)}
      n.identity?.let{p->Text("政权：${p.institution} · 思想：${p.thought}",style=MaterialTheme.typography.titleSmall);Text("${p.rulerTitle}："+(if(id==game.home&&GlobalLifeEngine.canGovern(game))game.actor?.name?:p.leader else p.leader));Text("经济取向：${p.economicFocus} · 税率超过${p.taxTolerance}%时稳定度下降 · 年度行政支出增加${p.administrationCost}",style=MaterialTheme.typography.bodySmall);Text("改革压力：${p.reformPressure}/100 · 历史改革${p.reformCount}次",style=MaterialTheme.typography.labelSmall)}
      if(id==game.home&&preset==null&&game.countries.values.any{it.identity==null})OutlinedButton(onClick={picked=null;confirmEraAdapt=true},enabled=!saving&&GlobalLifeEngine.canGovern(game)){Text("为已有纪年生成时代国情")}
     }
     game.dynamicCountries[id]?.let{founded->Text("新建国家 · ${founded.year}年${founded.month+1}月独立 · 原属 ${countryName(founded.parent)}",style=MaterialTheme.typography.bodySmall)}
     if(id in game.fallenStates)Text("亡国状态 · 财政与研究暂停，历史身份保留。",style=MaterialTheme.typography.bodySmall) else if((regionCounts[id]?:0)==0)Text("当前无归属领地；国家身份及既有记录保留。",style=MaterialTheme.typography.bodySmall)
     TextButton(onClick={chatSite=if(c!=null)"city:"+c.id else if(r!=null)"region:"+r.id else null;picked=null;chatCountry=id},enabled=!saving&&id !in game.fallenStates){Text("与虚构人物交谈")}
     if(c!=null&&GlobalLifeEngine.canGovern(game))TextButton(onClick={if(id==game.home)portA=c.id else portB=c.id;picked=null;showSea=true},enabled=!saving){Text(if(id==game.home)"设为架空本国港口"else"设为架空外国港口")}
     if(s.kind=="country"){
      ChronicleStatGrid(listOf("全国模拟人口" to n.population.toString(),"国家国库" to n.treasury.toString(),"税率" to "${n.tax}%","所属城市" to (cityCounts[id]?:0).toString()))
      Text("所属地方金库合计：${GlobalRegionalFinance.totalByOwner(game,regionOwner)[id]?:0L}（不计入国家国库）",style=MaterialTheme.typography.bodySmall)
      ChronicleMeter("全国稳定",n.stability);ChronicleMeter("全国繁荣",n.prosperity)
     }else{
      val rid=r?.id?:c?.regionId
      if(atlas.countryLevel)Text("此底图没有独立行政区统计；国库与全国人口不作为地方数据。",style=MaterialTheme.typography.bodySmall)
      else if(rid!=null){val local=GlobalRegionalEconomy.localEstimate(atlas,game,rid);val trend=game.regionTrends[rid]?:GlobalLocalTrend();ChronicleStatGrid(listOf("地区模拟人口" to local.population.toString(),"地区城市数" to local.cities.toString(),"地区开发" to "${game.regionalDevelopment[rid]?:0}/5","地方繁荣" to "${trend.prosperity}/100"));Text("上年资源净收入：${trend.lastIncome}；人口随地方发展与战损演化，计入全国总量。",style=MaterialTheme.typography.bodySmall)}
      if(c!=null){val trend=game.cityTrends[c.id]?:GlobalLocalTrend();val population=GlobalLocalEconomy.census(atlas,game).cities[c.id];ChronicleStatGrid(listOf("城市模拟人口" to (population?.toString()?:"归属不明"),"城市发展" to "${game.cities.getValue(c.id).development}/10","城市繁荣" to "${trend.prosperity}/100","预计城市收入" to GlobalLocalEconomy.cityIncome(game,c.id,c.regionId).toString()));if(GlobalSyntheticCities.generated(c.id))Text("模拟生成的城邑，并非真实历史城市位置。",style=MaterialTheme.typography.labelSmall)}
      TextButton(onClick={picked=AtlasSelection("country",id)}){Text("查看所属国家数据")}
     }
     val economyRegion=r?.id?:c?.regionId
     if(economyRegion!=null){
      val activeBattle=game.wars.any{it.target==economyRegion}
      if(id==game.home&&economyRegion in game.annualContested&&!activeBattle){Text("战后接管 · 可安排建设、任官、驻军和财政；本年度仍按战损结算。",style=MaterialTheme.typography.titleSmall);TextButton(onClick={station=economyRegion;picked=null;showUnits=true},enabled=!saving&&GlobalLifeEngine.canGovern(game)){Text("安排本地驻军")}}
      if(activeBattle)Text("正在交战 · 暂停建设、任官、拨款及补给",color=MaterialTheme.colorScheme.error)
      val resource=GlobalRegionalEconomy.profile(game.seed,economyRegion);val level=game.regionalDevelopment[economyRegion]?:0
      val contested=game.wars.any{it.target==economyRegion}||economyRegion in game.annualContested
      ChronicleStatGrid(listOf("架空资源" to resource.kind,"开发等级" to "$level/5"))
      Text("潜力 ${resource.potential}/5",style=MaterialTheme.typography.bodySmall)
      val net=GlobalRegionalEconomy.net(resource,level,contested)
      val fund=game.regionalFunds[economyRegion]
      val balance=GlobalRegionalFinance.balance(game,economyRegion)
      val retained=minOf(net/2,GlobalRegionalFinance.limit-balance)
      Text("预计年度净收益：$net · 地方留存 $retained · 上缴中央 ${net-retained}"+if(contested)"（战区减产）"else"",style=MaterialTheme.typography.bodySmall)
      Text("地方金库：$balance",modifier=Modifier.testTag("regional-treasury"))
      if(atlas.countryLevel)Text("国家级底图仅提供模拟资源账户，不代表真实行政区财政。",style=MaterialTheme.typography.bodySmall)
      if(fund?.lastYear!=null)Text("上次年度结算：${fund.lastYear}年 · 留存 ${fund.retained} · 上缴 ${fund.remitted}",style=MaterialTheme.typography.bodySmall)
      if(id==game.home&&GlobalLifeEngine.canGovern(game)){
       var amountText by remember(economyRegion){mutableStateOf("15")}
       OutlinedTextField(amountText,{value->amountText=value.filter{it in '0'..'9'}.take(12)},label={Text("拨款 / 上缴金额")},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("regional-transfer-amount"))
       val amount=amountText.toLongOrNull()?:0L
       val grantProblem=GlobalRegionalFinance.transferProblem(atlas,game,economyRegion,amount,true)
       val remitProblem=GlobalRegionalFinance.transferProblem(atlas,game,economyRegion,amount,false)
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        OutlinedButton(onClick={change{GlobalRegionalFinance.transfer(atlas,game,economyRegion,amount,true)}},enabled=!saving&&grantProblem==null,modifier=Modifier.testTag("regional-grant")){Text("中央拨款")}
        OutlinedButton(onClick={change{GlobalRegionalFinance.transfer(atlas,game,economyRegion,amount,false)}},enabled=!saving&&remitProblem==null,modifier=Modifier.testTag("regional-remit")){Text("地方上缴")}
       }
       if(grantProblem!=null&&remitProblem!=null)Text("拨款：$grantProblem；上缴：$remitProblem",style=MaterialTheme.typography.bodySmall)
      }
      val original=GlobalStateSuccession.restorationTarget(atlas,game,economyRegion)
      if(original!=null&&original in game.fallenStates&&id==game.home){
       var confirmRestore by remember(economyRegion){mutableStateOf(false)};val reason=GlobalStateSuccession.restoreProblem(atlas,game,economyRegion)
       if(!confirmRestore)OutlinedButton(onClick={confirmRestore=true},enabled=!saving&&reason==null){Text("释放领地并复国 · 50")}else{Text("将该区域与所属城市交还原国家，转移部分人口并支付50资金。");TextButton(onClick={change{GlobalStateSuccession.restore(atlas,game,economyRegion)};confirmRestore=false;picked=null},enabled=!saving&&reason==null){Text("确认复国")};TextButton(onClick={confirmRestore=false}){Text("取消")}}
       if(reason!=null)Text(reason,style=MaterialTheme.typography.bodySmall)
      }
      if(id==game.home&&game.stateSuccession&&GlobalLifeEngine.canGovern(game)){
       var confirmIndependent by remember(economyRegion){mutableStateOf(false)}
       var independenceGroup by remember(economyRegion){mutableStateOf(setOf(economyRegion))}
       val reason=if(confirmIndependent)GlobalIndependenceEngine.groupProblem(atlas,game,economyRegion,independenceGroup)else GlobalIndependenceEngine.problem(atlas,game,economyRegion)
       if(!confirmIndependent)OutlinedButton(onClick={confirmIndependent=true},enabled=!saving&&reason==null){Text("允许该地区独立")}else{
        Text("选择连续接壤的1—4个区域，按领地比例划拨人口和财政；原国家身份保留。")
        independenceGroup.sorted().forEach{rid->TextButton(onClick={independenceGroup=if(rid==economyRegion)setOf(economyRegion)else independenceGroup-rid},enabled=rid!=economyRegion){Text("已选："+(regions[rid]?.sourceName?:rid))}}
        GlobalIndependenceEngine.candidates(atlas,game,economyRegion,independenceGroup).take(24).forEach{rid->TextButton(onClick={independenceGroup=independenceGroup+rid}){Text("添加："+(regions[rid]?.sourceName?:rid))}}
        TextButton(onClick={val group=independenceGroup.toSet();change{GlobalIndependenceEngine.releaseGroup(atlas,game,economyRegion,group)};confirmIndependent=false;picked=null},enabled=!saving&&reason==null){Text("确认建立新国家 · ${independenceGroup.size}区域")}
        TextButton(onClick={confirmIndependent=false}){Text("取消")}
       }
       if(reason!=null)Text(reason,style=MaterialTheme.typography.bodySmall)
      }
      if(id==game.home&&GlobalLifeEngine.canGovern(game)&&level<5){
       val price=GlobalRegionalEconomy.cost(game,economyRegion)
       val reason=GlobalRegionalEconomy.problem(atlas,game,economyRegion)
       OutlinedButton(onClick={change{GlobalRegionalEconomy.invest(atlas,game,economyRegion)}},enabled=!saving&&reason==null){Text("中央出资开发 · $price")}
       val localReason=GlobalRegionalEconomy.problem(atlas,game,economyRegion,local=true)
       OutlinedButton(onClick={change{GlobalRegionalEconomy.invest(atlas,game,economyRegion,local=true)}},enabled=!saving&&localReason==null,modifier=Modifier.testTag("regional-local-invest")){Text("地方出资开发 · $price")}
       if(reason!=null)Text(reason,style=MaterialTheme.typography.bodySmall)
      }
     }
     if(s.kind=="country")Text("已开发区域：${game.regionalDevelopment.keys.count{regionOwner[it]==id}}",style=MaterialTheme.typography.bodySmall)
     if(c!=null&&id==game.home){val actor=game.actor;val social=game.social;OutlinedButton(onClick={change{GlobalSocialEngine.visit(atlas,game,c.id)};picked=null;showLife=true},enabled=!saving&&actor!=null&&actor.alive&&!actor.retired&&actor.yearlyActions<3&&actor.wealth>=3&&social.encounter==null&&(social.visitedYear!=game.year||social.visitedPerson!=actor.id)&&game.civic?.lastVisitYear!=game.year){Text("微服出游 · 3私产")}}
     if(c!=null&&id==game.home&&game.civic!=null){val actor=game.actor;OutlinedButton(onClick={change{GlobalCivicEngine.visit(atlas,game,c.id)}},enabled=!saving&&actor!=null&&actor.alive&&!actor.retired&&actor.yearlyActions<3&&actor.wealth>=3&&game.civic?.lastVisitYear!=game.year){Text("地方巡游 · 3私产")}}
     if(id==game.home&&GlobalLifeEngine.canGovern(game)){
      val target=if(c!=null)"city:"+c.id else if(r!=null)"region:"+r.id else null
      if(target!=null){val levels=game.construction[target].orEmpty();Text("建筑：${levels.values.sum()}级 · "+GlobalConstruction.buildings.joinToString(" / "){b->"${GlobalConstruction.label(game,b)}${levels[b.id]?:0}"},style=MaterialTheme.typography.bodySmall)}
      if(target!=null)game.appointees[target]?.takeIf{it.owner==game.home}?.let{Text("现任地方官：${it.name} · 能力${it.ability} · 忠诚${it.loyalty}",style=MaterialTheme.typography.bodySmall)}
      OutlinedButton(onClick={manageTarget=target;appointFirst=false;picked=null;showConstruction=true},enabled=!saving,modifier=Modifier.testTag("global-open-construction")){Text(if(target==null)"中央建设与任官"else"建筑建设与地方任官")}
     }
     if(!GlobalLifeEngine.canGovern(game)){Text("当前人物没有国家统治权。可查看国情，在人物面板经营个人生涯。",style=MaterialTheme.typography.bodySmall)}else if(id==game.home){
      if(s.kind=="country"){
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){OutlinedButton(onClick={change{GlobalCampaignEngine.setTax(game,-2)}},enabled=!saving&&n.tax>5){Text("减税")};OutlinedButton(onClick={change{GlobalCampaignEngine.setTax(game,2)}},enabled=!saving&&n.tax<35){Text("增税")}}
       if(game.powerFantasy){
        Text("爽文特权 · 操作写入独立游戏史册",style=MaterialTheme.typography.titleSmall)
        OutlinedButton(onClick={change{GlobalCampaignEngine.powerUp(game,"TREASURY")}},enabled=!saving&&GlobalCampaignEngine.perk(game,"TREASURY")){Text("国库补满")}
        OutlinedButton(onClick={change{GlobalCampaignEngine.powerUp(game,"PROSPERITY")}},enabled=!saving&&GlobalCampaignEngine.perk(game,"PROSPERITY")){Text("稳定与繁荣满值")}
        OutlinedButton(onClick={change{GlobalCampaignEngine.powerUp(game,"POPULATION")}},enabled=!saving&&GlobalCampaignEngine.perk(game,"POPULATION")){Text("全国人口翻倍")}
        OutlinedButton(onClick={change{GlobalCampaignEngine.maxCities(atlas,game)}},enabled=!saving&&GlobalCampaignEngine.perk(game,"MAX_CITIES")){Text("本国城市全部满级")}
       }
       OutlinedTextField(newName,{newName=it.take(50)},label={Text("剧本国名")},singleLine=true)
       TextButton(onClick={newName=listOf("景","宁","安","元","昭","永","承","兴").random()+listOf("和","明","川","远","平","华","宁","安").random()+"国"},enabled=!saving){Text("随机国名")}
       TextButton(onClick={change{GlobalCampaignEngine.renameHome(game,newName)}},enabled=!saving&&newName.isNotBlank()){Text("更改国名")}
      }else if(c!=null){
       val level=game.cities.getValue(c.id).development
       Text("城市发展 $level / 10")
       GlobalCourtEngine.office(atlas,game,c.id)?.let{office->
        Text("地方官任次 ${office.generation} · "+if(office.inspectedYear==game.year)"本年证据 ${office.evidence}"else"账目尚未巡查")
        OutlinedButton(onClick={change{GlobalCourtEngine.inspect(atlas,game,c.id)}},enabled=!saving&&office.inspectedYear!=game.year&&n.treasury>=5){Text("巡查账目 · 5")}
        OutlinedButton(onClick={change{GlobalCourtEngine.rectify(atlas,game,c.id)}},enabled=!saving&&office.inspectedYear==game.year&&office.evidence>0){Text("依证追缴并更换地方官")}
        OutlinedButton(onClick={change{GlobalCourtEngine.relief(atlas,game,c.id)}},enabled=!saving&&office.reliefYear!=game.year&&n.treasury>=15){Text("地方赈济 · 15")}
       }
       Button(onClick={change{GlobalCampaignEngine.invest(atlas,game,c.id)}},enabled=!saving&&level<10&&(GlobalCampaignEngine.perk(game,"FREE_BUILD")||n.treasury>=20L*level)){Text(if(GlobalCampaignEngine.perk(game,"FREE_BUILD"))"免费城市建设"else"城市建设 · ${20L*level}")}
      }
     }else{
      ChronicleMeter("与本国关系",game.diplomacy[id]?:50)
      if(id in game.fallenStates){
       val pledge=game.restorationPledges.firstOrNull{it.donor==game.home&&it.beneficiary==id}
       if(pledge!=null){Text("复国援助承诺 · 30资金 · 至${pledge.untilYear}年初");TextButton(onClick={change{GlobalRestorationAid.cancel(game,id)}},enabled=!saving){Text("撤销承诺")}}
       else{val aidReason=GlobalRestorationAid.problem(game,game.home,id);OutlinedButton(onClick={change{GlobalRestorationAid.pledge(game,id)}},enabled=!saving&&aidReason==null){Text("承诺复国援助 · 30")};Text("复国成功时才扣款，届时资金不足则不兑现；不自动夺取领土。",style=MaterialTheme.typography.bodySmall);if(aidReason!=null)Text(aidReason,style=MaterialTheme.typography.bodySmall)}
       Text("已有援助承诺：${game.restorationPledges.count{it.beneficiary==id}}国")
      }else{
       ChronicleSection("盟约与保护关系",initiallyOpen=false){
       val pact=game.alliances.firstOrNull{GlobalNpcEngine.pair(it.first,it.second)==GlobalNpcEngine.pair(game.home,id)}
       if(pact!=null){Text("盟约有效 · 至${pact.untilYear}年初");TextButton(onClick={change{GlobalAllianceEngine.leave(game,id)}},enabled=!saving){Text("退出盟约")}}
       else{val reason=GlobalAllianceEngine.problem(game,game.home,id);OutlinedButton(onClick={change{GlobalAllianceEngine.sign(game,id)}},enabled=!saving&&reason==null){Text("签订五年盟约 · 双方各15")};if(reason!=null)Text(reason,style=MaterialTheme.typography.bodySmall)}
       Text("盟约禁止双方陆战与海战，不自动参战。",style=MaterialTheme.typography.bodySmall)
       if(game.dynamicCountries[id]?.parent==game.home){var confirmUnion by remember(id){mutableStateOf(false)};val unionReason=GlobalReunificationEngine.problem(atlas,game,id);if(!confirmUnion)OutlinedButton(onClick={confirmUnion=true},enabled=!saving&&unionReason==null){Text("协商和平归并")}else{Text("需高友好度与共同接壤。新国家全部现有领土归回原国家，保留历史身份；财政与人口按规则移交。");TextButton(onClick={change{GlobalReunificationEngine.merge(atlas,game,id)};confirmUnion=false;picked=null},enabled=!saving&&unionReason==null){Text("确认和平归并")};TextButton(onClick={confirmUnion=false}){Text("取消")}};if(unionReason!=null)Text(unionReason,style=MaterialTheme.typography.bodySmall)}
       val protectorate=game.protectorates.firstOrNull{GlobalNpcEngine.pair(it.protector,it.subject)==GlobalNpcEngine.pair(game.home,id)}
       if(protectorate!=null){Text("保护协议：${countryName(protectorate.protector)}保护${countryName(protectorate.subject)} · 至${protectorate.untilYear}年初");TextButton(onClick={change{GlobalProtectionEngine.leave(game,id)}},enabled=!saving){Text("解除保护关系")}}else{
        val take=GlobalProtectionEngine.problem(atlas,game,game.home,id,borders);val ask=GlobalProtectionEngine.problem(atlas,game,id,game.home,borders)
        var protectionChoice by remember(id){mutableStateOf(0)}
        if(protectionChoice==0){OutlinedButton(onClick={protectionChoice=1},enabled=!saving&&take==null){Text("接纳为保护国")};OutlinedButton(onClick={protectionChoice=2},enabled=!saving&&ask==null){Text("请求该国保护")};if(take!=null&&ask!=null)Text(take,style=MaterialTheme.typography.bodySmall)}else{Text("五年保护协议：属国每年最多缴纳5资金；遭攻击时保护国可拨付10资金。禁止双方交战，不自动出兵。");TextButton(onClick={val asProtector=protectionChoice==1;change{GlobalProtectionEngine.sign(atlas,game,id,asProtector)};protectionChoice=0},enabled=!saving&&(if(protectionChoice==1)take==null else ask==null)){Text("确认保护协议")};TextButton(onClick={protectionChoice=0}){Text("取消")}}
       }
       }
      }
      val battleRegion=r?.id?:c?.regionId
      if(battleRegion!=null){val reason=GlobalWarEngine.problem(atlas,game,battleRegion,borders);OutlinedButton(onClick={attackUnits=emptySet();confirmWar=battleRegion;picked=null},enabled=!saving&&reason==null){Text("预览领地争夺")};if(reason!=null)Text(reason,style=MaterialTheme.typography.bodySmall)}
      OutlinedButton(onClick={change{GlobalCampaignEngine.envoy(game,id)}},enabled=!saving&&id !in game.fallenStates&&(GlobalCampaignEngine.perk(game,"FREE_ENVOY")||game.countries.getValue(game.home).treasury>=15)&&(game.diplomacy[id]?:50)<100){Text(if(GlobalCampaignEngine.perk(game,"FREE_ENVOY"))"免费派遣使臣"else"派遣使臣 · 15")}
      if(id in game.tradePartners){Text(if(GlobalTradeEngine.active(game,id))"贸易协议生效" else "贸易暂停");TextButton(onClick={change{GlobalTradeEngine.close(game,id)}},enabled=!saving){Text("终止贸易")}}else{val tradeReason=GlobalTradeEngine.problem(game,id);OutlinedButton(onClick={change{GlobalTradeEngine.open(game,id)}},enabled=!saving&&tradeReason==null){Text("签订贸易协议 · 20")};if(tradeReason!=null)Text(tradeReason,style=MaterialTheme.typography.bodySmall)}
      if(game.powerFantasy){OutlinedButton(onClick={change{GlobalCampaignEngine.maxRelation(game,id)}},enabled=!saving&&id !in game.fallenStates&&GlobalCampaignEngine.perk(game,"MAX_RELATION")&&(game.diplomacy[id]?:50)<100){Text("外交关系满值")};val regionId=r?.id?:c?.regionId;if(regionId!=null)OutlinedButton(onClick={change{GlobalCampaignEngine.annexRegion(atlas,game,regionId)};selected=game.home},enabled=!saving&&GlobalCampaignEngine.perk(game,"ANNEX")){Text("接管所选领地（爽文）")}}
     }
    }
    if(s.kind!="country")TextButton(onClick={select(AtlasSelection("country",id))}){Text("打开所属国家")}
    OutlinedButton(onClick={selected=id;tab="城市";query="";picked=null;showSearch=true}){Text("查看所属城市")}
   }
   Text("初始国情、军事及贸易数值均为架空模拟。",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
   if(failure.isNotBlank())Text(failure,color=MaterialTheme.colorScheme.error)
  }},confirmButton={TextButton(onClick={picked=null}){Text("关闭")}})
 }
 }
}

// Non-inline composition boundary: keep generated DEX register pressure out of the main page.
@Composable private fun GlobalPreviewSection(content:@Composable ()->Unit){content()}

@Composable private fun GlobalPersonFields(name:String,onName:(String)->Unit,role:String,onRole:(String)->Unit,age:String,onAge:(String)->Unit){
 OutlinedTextField(name,{onName(it.take(32))},label={Text("人物姓名（架空）")},singleLine=true,modifier=Modifier.fillMaxWidth())
 TextButton(onClick={onName(GlobalAppointments.name(kotlin.random.Random.nextLong()))}){Text("随机姓名")}
 TextButton(onClick={onAge(kotlin.random.Random.nextInt(18,66).toString())}){Text("随机年龄")}
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){GlobalLifeEngine.roles.forEach{r->FilterChip(role==r,{onRole(r)},label={Text(r)})}}
 OutlinedTextField(age,{onAge(it.filter(Char::isDigit).take(2))},label={Text("开局年龄（18–65）")},singleLine=true,modifier=Modifier.fillMaxWidth())
 Text(if(role=="君主")"拥有本国政务权限"else"非君主身份仅可经营个人行动，不可直接下达国家命令",style=MaterialTheme.typography.bodySmall)
}

@Composable private fun GlobalFamilyFields(c:GlobalCampaign,saving:Boolean,marry:(String)->Unit,child:(String)->Unit,educate:(Int)->Unit,autonomy:(Boolean)->Unit,nominate:(Int?)->Unit){
 val p=c.actor?:return
 var name by remember(p.id){mutableStateOf(GlobalAppointments.name(kotlin.random.Random.nextLong()))}
 val spouse=c.marriages.firstOrNull{it.person==p.id}
 HorizontalDivider()
 Text("家族 · 世代传承",style=MaterialTheme.typography.titleSmall)
 Text("配偶："+(spouse?.spouse?:"未婚"))
 if(spouse!=null){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("子嗣自主发展",Modifier.weight(1f));Switch(checked=p.id in c.autonomousFamilies,onCheckedChange=autonomy,enabled=!saving)};Text("自主学习、成年职业与独立积蓄；不自动扣除玩家私产。",style=MaterialTheme.typography.bodySmall)}
 OutlinedTextField(name,{name=it.take(32)},label={Text(if(spouse==null)"虚构配偶姓名"else"子嗣姓名")},singleLine=true,modifier=Modifier.fillMaxWidth())
 TextButton(onClick={name=GlobalAppointments.name(kotlin.random.Random.nextLong())},enabled=!saving){Text("随机姓名")}
 if(spouse==null)OutlinedButton(onClick={marry(name.trim())},enabled=!saving&&GlobalLifeEngine.nameValid(name.trim())&&p.wealth>=5&&p.yearlyActions<3){Text("建立家庭 · 5私产")}
 else OutlinedButton(onClick={child(name.trim())},enabled=!saving&&GlobalLifeEngine.nameValid(name.trim())&&p.yearlyActions<3&&p.wealth>=10&&p.age<=65&&spouse.year<c.year&&c.children.none{it.parent==p.id&&it.birthYear==c.year}&&c.children.count{it.parent==p.id}<6){Text("登记新生子嗣 · 10私产")}
 c.children.filter{it.parent==p.id}.forEach{k->
  val age=c.year-k.birthYear
  Text("${k.name} · ${age}岁 · 教育${k.education}"+if(k.inherited)" · 已承继"else"")
  k.career?.let{Text("职业：$it · 积蓄${k.savings}")}
  if(!k.inherited&&age<=65){val selected=c.nominatedHeirs[p.id]==k.id;TextButton(onClick={nominate(if(selected)null else k.id)},enabled=!saving){Text(if(selected)"取消指定继承"else"指定继承人")}}
  if(age in 6..17)TextButton(onClick={educate(k.id)},enabled=!saving&&p.yearlyActions<3&&p.wealth>=5&&k.education<100){Text("培养子嗣 · 5私产")}
 }
}

@Composable private fun GlobalSocialFields(c:GlobalCampaign,saving:Boolean,meet:(String,String)->Unit,converse:(Int)->Unit){
 val p=c.actor?:return
 var name by remember(p.id){mutableStateOf(GlobalAppointments.name(kotlin.random.Random.nextLong()))}
 var profession by remember(p.id){mutableStateOf(GlobalSocialEngine.professions.random())}
 val contacts=c.social.contacts.filter{it.person==p.id}
 HorizontalDivider();Text("人物交游",style=MaterialTheme.typography.titleSmall)
 Text("关系属于当前人物；不会自动转交后代。三年未交流后逐年减弱。")
 Text(if(c.autonomousWorld)"NPC自主发展开启：推进时间时，每年最多自动结识一位新人物，不扣私产。"else"开启NPC自主发展后，推进时间可自动结识人物。",style=MaterialTheme.typography.bodySmall)
 OutlinedTextField(name,{name=it.take(32)},label={Text("新友姓名")},singleLine=true,modifier=Modifier.fillMaxWidth())
 TextButton(onClick={name=GlobalAppointments.name(kotlin.random.Random.nextLong());profession=GlobalSocialEngine.professions.random()},enabled=!saving){Text("随机生成交游人物")}
 Row(Modifier.horizontalScroll(rememberScrollState())){GlobalSocialEngine.professions.forEach{k->FilterChip(profession==k,{profession=k},label={Text(k)})}}
 OutlinedButton(onClick={meet(name.trim(),profession)},enabled=!saving&&p.wealth>=2&&p.yearlyActions<3&&GlobalLifeEngine.nameValid(name.trim())&&contacts.size<20&&contacts.none{it.name==name.trim()}){Text("结识 · 2私产")}
 contacts.forEach{k->Text("${k.name} · ${k.profession} · 关系${k.affinity}");TextButton(onClick={converse(k.id)},enabled=!saving&&p.wealth>=2&&p.yearlyActions<3&&k.lastYear<c.year&&k.affinity<100){Text("交流 · 2私产")}}
}

@Composable private fun GlobalScenarioRuleFields(rules:GlobalScenarioRules,enabled:Boolean,canChangeSuccession:Boolean,onChange:(GlobalScenarioRules)->Unit){
 Row(Modifier.horizontalScroll(rememberScrollState())){
  TextButton(onClick={onChange(GlobalScenarioRules())},enabled=enabled){Text("完整模拟")}
  TextButton(onClick={onChange(GlobalScenarioRules(true,!canChangeSuccession,false,false,false))},enabled=enabled){Text("简易模拟")}
 }
 ChronicleRuleSwitch("NPC自主发展",rules.autonomy,enabled){onChange(rules.copy(autonomy=it))}
 ChronicleRuleSwitch("国家兴衰、独立与归并",rules.succession,enabled&&canChangeSuccession){onChange(rules.copy(succession=it))}
 ChronicleRuleSwitch("跨月持续战争",rules.continuousWar,enabled){onChange(rules.copy(continuousWar=it))}
 ChronicleRuleSwitch("市场、资源与人口迁移",rules.economy,enabled){onChange(rules.copy(economy=it))}
 ChronicleRuleSwitch("架空随机历史事件",rules.events,enabled){onChange(rules.copy(events=it))}
}
