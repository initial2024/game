package cn.chronicle.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
 BackHandler(onBack=onClose)
 var selected by remember(atlas){mutableStateOf("")}
 var query by remember(atlas){mutableStateOf("")}
 val regionOwner=remember(atlas){atlas.regions.associate{it.id to it.sourceOwner}}
 val regionCounts=remember(atlas){atlas.regions.groupingBy{it.sourceOwner}.eachCount()}
 val cityCounts=remember(atlas){atlas.cities.mapNotNull{regionOwner[it.regionId]}.groupingBy{it}.eachCount()}
 val palette=listOf(Color(0xFF80B0A0),Color(0xFFDCAC77),Color(0xFF8BA9D9),Color(0xFFC5A2CE),Color(0xFFD6998B),Color(0xFFA7BC7B))
 val countryColors=remember(atlas){atlas.countries.mapIndexed{i,c->c.id to palette[i%palette.size]}.toMap()}
 Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("全球地图导入预览",style=MaterialTheme.typography.titleLarge);TextButton(onClick=onClose){Text("返回")}}
  Text("${atlas.countries.size} 国家 · ${atlas.regions.size} 区域 · ${atlas.cities.size} 城市 · ${atlas.waters.size} 水域")
  Text(if(atlas.countryLevel)"当前为国家级地图，尚未划分省份。原始现代国家名称不代表历史时期。"else"已存在独立区域。原始国界仅供剧本制作。",style=MaterialTheme.typography.bodySmall)
  Canvas(Modifier.fillMaxWidth().aspectRatio(2f)){
   drawRect(Color(0xFFDAE8F0))
   fun xy(p:AtlasPoint)=Offset(((p.lon+180)/360*size.width).toFloat(),((90-p.lat)/180*size.height).toFloat())
   for(region in atlas.regions){
    val tint=if(region.sourceOwner==selected)Color(0xFFD05D44)else countryColors[region.sourceOwner]?:Color.Gray
    for(poly in region.polygons){
     val path=Path();path.fillType=PathFillType.EvenOdd
     for(ring in poly.rings){val first=xy(ring.first());path.moveTo(first.x,first.y);for(p in ring.drop(1)){val pos=xy(p);path.lineTo(pos.x,pos.y)};path.close()}
     drawPath(path,tint)
    }
   }
   if(selected.isNotBlank())atlas.cities.filter{regionOwner[it.regionId]==selected}.forEach{drawCircle(Color(0xFF4B2921),radius=1.8f,center=xy(it.point))}
  }
  Text("已空间匹配城市 ${atlas.cities.count{it.regionId!=null}} / ${atlas.cities.size}；未确定者暂不归属。",style=MaterialTheme.typography.bodySmall)
  OutlinedTextField(query,{query=it.take(80)},label={Text("查找地图国家或地区")},singleLine=true,modifier=Modifier.fillMaxWidth())
  if(selected.isNotBlank())TextButton(onClick={selected=""}){Text("清除国家高亮")}
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
   items(atlas.countries.filter{it.sourceName.contains(query,true)||it.id.contains(query,true)}.sortedBy{it.sourceName},key={it.id}){c->
    OutlinedButton(onClick={selected=c.id},modifier=Modifier.fillMaxWidth()){Column(Modifier.weight(1f)){Text(c.sourceName.ifBlank{c.id});Text("${regionCounts[c.id]?:0} 区域 · ${cityCounts[c.id]?:0} 城市",style=MaterialTheme.typography.bodySmall)};if(selected==c.id)Text("已选中")}
   }
  }
  Text("独立预览，不替换现有存档。后续全球剧本将使用此地理层。",style=MaterialTheme.typography.bodySmall)
 }
}
