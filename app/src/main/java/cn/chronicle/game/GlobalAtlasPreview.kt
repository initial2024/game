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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

@Composable internal fun GlobalAtlasPreview(atlas:GlobalAtlas,onClose:()->Unit){
 var picked by remember(atlas){mutableStateOf<AtlasSelection?>(null)}
 var home by remember(atlas){mutableStateOf("")}
 var tab by remember(atlas){mutableStateOf("国家")}
 var zoom by remember(atlas){mutableFloatStateOf(1f)}
 var pan by remember(atlas){mutableStateOf(Offset.Zero)}
 var showCities by remember(atlas){mutableStateOf(true)}
 BackHandler {if(picked!=null)picked=null else onClose()}
 var selected by remember(atlas){mutableStateOf("")}
 var query by remember(atlas){mutableStateOf("")}
 val regionOwner=remember(atlas){atlas.regions.associate{it.id to it.sourceOwner}}
 val index=remember(atlas){AtlasHitIndex(atlas)}
 val regions=remember(atlas){atlas.regions.associateBy{it.id}}
 val cities=remember(atlas){atlas.cities.associateBy{it.id}}
 val countries=remember(atlas){atlas.countries.associateBy{it.id}}
 fun owner(s:AtlasSelection):String?=when(s.kind){"country"->s.id;"region"->regionOwner[s.id];"city"->cities[s.id]?.regionId?.let{regionOwner[it]};else->null}
 fun select(s:AtlasSelection){picked=s;selected=owner(s).orEmpty()}
 fun countryName(id:String?)=countries[id]?.sourceName?.ifBlank{id.orEmpty()}?:"待确认归属"
 val regionCounts=remember(atlas){atlas.regions.groupingBy{it.sourceOwner}.eachCount()}
 val cityCounts=remember(atlas){atlas.cities.mapNotNull{regionOwner[it.regionId]}.groupingBy{it}.eachCount()}
 val palette=listOf(Color(0xFF80B0A0),Color(0xFFDCAC77),Color(0xFF8BA9D9),Color(0xFFC5A2CE),Color(0xFFD6998B),Color(0xFFA7BC7B))
 val countryColors=remember(atlas){atlas.countries.mapIndexed{i,c->c.id to palette[i%palette.size]}.toMap()}
 Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("全球地图导入预览",style=MaterialTheme.typography.titleLarge);TextButton(onClick=onClose){Text("返回")}}
  Text("${atlas.countries.size} 国家 · ${atlas.regions.size} 区域 · ${atlas.cities.size} 城市 · ${atlas.waters.size} 水域")
  Text(if(atlas.countryLevel)"当前为国家级地图，尚未划分省份。原始现代国家名称不代表历史时期。"else"已存在独立区域。原始国界仅供剧本制作。",style=MaterialTheme.typography.bodySmall)
  Text("本国候选："+if(home.isBlank())"未选定"else countryName(home),style=MaterialTheme.typography.bodySmall)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={zoom=1f;pan=Offset.Zero}){Text("复位")}
   FilterChip(showCities,{showCities=!showCities},label={Text("城市")})
   Text("${(zoom*100).toInt()}%",Modifier.padding(top=10.dp))
  }
  Canvas(Modifier.fillMaxWidth().aspectRatio(2f).testTag("global-atlas-map")
   .pointerInput(atlas){detectTransformGestures{center,drag,scale,_->
    val next=(zoom*scale).coerceIn(1f,24f);val factor=next/zoom
    val nextPan=(pan-center)*factor+center+drag
    zoom=next;pan=Offset(nextPan.x.coerceIn(size.width*(1f-next),0f),nextPan.y.coerceIn(size.height*(1f-next),0f))
   }}
   .pointerInput(atlas){detectTapGestures{pos->
    if(size.width>0&&size.height>0){
     val lon=(pos.x-pan.x)/zoom/size.width*360.0-180.0
     val lat=90.0-(pos.y-pan.y)/zoom/size.height*180.0
     val visible=showCities&&(zoom>=2f||selected.isNotEmpty())
     val radius=if(visible)9.dp.toPx()/zoom/size.width*360.0 else 0.0
     index.at(AtlasPoint(lon,lat),radius,if(zoom<2f)selected.takeIf{it.isNotEmpty()}else null)?.let{select(it)}
    }
   }}){
   drawRect(Color(0xFFDAE8F0))
   fun xy(p:AtlasPoint)=Offset(((p.lon+180)/360*size.width*zoom).toFloat()+pan.x,((90-p.lat)/180*size.height*zoom).toFloat()+pan.y)
   for(region in atlas.regions){
    val tint=when{region.sourceOwner==selected->Color(0xFFD05D44);region.sourceOwner==home->Color(0xFF3F8D75);else->countryColors[region.sourceOwner]?:Color.Gray}
    for(poly in region.polygons){
     val path=Path();path.fillType=PathFillType.EvenOdd
     for(ring in poly.rings){val first=xy(ring.first());path.moveTo(first.x,first.y);for(p in ring.drop(1)){val pos=xy(p);path.lineTo(pos.x,pos.y)};path.close()}
     drawPath(path,tint)
    }
   }
   if(showCities&&(zoom>=2f||selected.isNotEmpty()))atlas.cities.asSequence().filter{zoom>=2f||regionOwner[it.regionId]==selected}.forEach{val at=xy(it.point);if(at.x in 0f..size.width&&at.y in 0f..size.height)drawCircle(Color(0xFF4B2921),radius=2.dp.toPx(),center=at)}
  }
  Text("已空间匹配城市 ${atlas.cities.count{it.regionId!=null}} / ${atlas.cities.size}；未确定者暂不归属。",style=MaterialTheme.typography.bodySmall)
  Text("双指缩放、拖动；点疆域或城市打开面板。重叠城市可搜索。",style=MaterialTheme.typography.bodySmall)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(tab=="国家",{tab="国家";query=""},label={Text("国家")});FilterChip(tab=="城市",{tab="城市";query=""},label={Text("城市")})}
  OutlinedTextField(query,{query=it.take(80)},label={Text("查找"+tab)},singleLine=true,modifier=Modifier.fillMaxWidth())
  if(selected.isNotBlank())TextButton(onClick={selected=""}){Text("清除国家高亮")}
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
   if(tab=="国家")items(atlas.countries.filter{it.sourceName.contains(query,true)||it.id.contains(query,true)}.sortedBy{it.sourceName},key={it.id}){c->
    OutlinedButton(onClick={select(AtlasSelection("country",c.id))},modifier=Modifier.fillMaxWidth()){Column(Modifier.weight(1f)){Text(c.sourceName.ifBlank{c.id});Text("${regionCounts[c.id]?:0} 区域 · ${cityCounts[c.id]?:0} 城市",style=MaterialTheme.typography.bodySmall)};if(selected==c.id)Text("已选中")}
   }else items(atlas.cities.filter{(selected.isEmpty()||regionOwner[it.regionId]==selected)&&(it.name.contains(query,true)||it.id.contains(query,true))}.sortedBy{it.name},key={it.id}){c->
    OutlinedButton(onClick={select(AtlasSelection("city",c.id))},modifier=Modifier.fillMaxWidth()){Column(Modifier.weight(1f)){Text(c.name.ifBlank{c.id});Text(countryName(c.regionId?.let{regionOwner[it]}),style=MaterialTheme.typography.bodySmall)}}
   }
  }
  Text("独立预览，不替换现有存档。后续全球剧本将使用此地理层。",style=MaterialTheme.typography.bodySmall)
 }
 picked?.let{s->
  val id=owner(s);val c=cities[s.id];val r=regions[s.id]
  AlertDialog(onDismissRequest={picked=null},title={Text((c?.name?:r?.sourceName?:countryName(id)).ifBlank{s.id})},text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(when{id==null->"归属待确认";home.isEmpty()->"未设玩家国家";id==home->"剧本本国";else->"剧本外国"})
   Text("原图国家："+countryName(id))
   if(c!=null){Text("坐标：${c.point.lon}, ${c.point.lat}");Text("区域："+(c.regionId?.let{regions[it]?.sourceName}?.ifBlank{c.regionId.orEmpty()}?:"待确认"))}
   if(id!=null){Text("${regionCounts[id]?:0} 区域 · ${cityCounts[id]?:0} 城市")
    if(home!=id)OutlinedButton(onClick={home=id}){Text("设为剧本本国候选")}
    else TextButton(onClick={home=""}){Text("取消本国候选")}
    if(s.kind!="country")TextButton(onClick={select(AtlasSelection("country",id))}){Text("打开所属国家")}
    OutlinedButton(onClick={selected=id;tab="城市";query="";picked=null}){Text("查看所属城市")}
   }
   Text("独立地理预览；本国候选只在本次预览生效。尚未接入全球财政、外交、建设和人物模拟，不执行当前存档政令。",style=MaterialTheme.typography.bodySmall)
  }},confirmButton={TextButton(onClick={picked=null}){Text("关闭")}})
 }
}
