package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

@Composable internal fun GlobalTerritoryReplay(atlas:GlobalAtlas,c:GlobalCampaign,onClose:()->Unit){
 val frames=remember(c){GlobalTerritoryHistory.frames(c)}
 var index by remember(c){mutableStateOf(frames.lastIndex)}
 val frame=frames[index]
 val owners=remember(atlas,frame){GlobalTerritoryHistory.owners(atlas,frame)}
 val camera=remember(atlas){mutableStateOf(AtlasCamera())}
 AlertDialog(onDismissRequest=onClose,title={Text("疆域历史回放")},text={Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text("${frame.year}年${frame.month+1}月 · ${index+1}/${frames.size}",style=MaterialTheme.typography.titleSmall)
  Text("只读疆域快照；国名采用当前存档名称，不代表该时点人口、军队或财政。旧档启用前的历史无法追溯。",style=MaterialTheme.typography.bodySmall)
  AtlasMapSurface(atlas,owners,c.home,"",false,false,emptySet(),emptyList(),camera,{},Modifier.fillMaxWidth().height(240.dp).testTag("territory-history-map"),null,"疆域",true,null,countryLabels=c.countries.mapValues{it.value.name})
  if(frames.size>1)Slider(value=index.toFloat(),onValueChange={index=it.toInt().coerceIn(0,frames.lastIndex)},valueRange=0f..frames.lastIndex.toFloat(),steps=(frames.size-2).coerceAtLeast(0))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   TextButton(onClick={index=(index-1).coerceAtLeast(0)},enabled=index>0){Text("上一帧")}
   TextButton(onClick={camera.value=AtlasCamera()}){Text("复位")}
   TextButton(onClick={index=(index+1).coerceAtMost(frames.lastIndex)},enabled=index<frames.lastIndex){Text("下一帧")}
  }
  Text("本国区域 ${owners.values.count{it==c.home}} · 地图归属记录 ${frame.overrides.size}",style=MaterialTheme.typography.bodySmall)
 }},confirmButton={TextButton(onClick=onClose){Text("返回当前纪年")}})
}
