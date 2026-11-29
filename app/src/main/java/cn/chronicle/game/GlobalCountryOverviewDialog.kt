package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

@Composable internal fun GlobalCountryOverviewDialog(atlas:GlobalAtlas,c:GlobalCampaign,onCountry:(String)->Unit,onClose:()->Unit){
 val data=remember(atlas,c){GlobalCountryOverview.summarize(atlas,c)}
 var query by remember(c.home){mutableStateOf("")}
 var sorting by remember(c.home){mutableStateOf("疆域")}
 val filtered=remember(data,query,sorting){
  val visible=data.filter{it.name.contains(query.trim(),ignoreCase=true)||it.id.contains(query.trim(),ignoreCase=true)}
  when(sorting){"国库"->visible.sortedWith(compareByDescending<GlobalCountrySummary>{it.treasury}.thenBy{it.id});"人口"->visible.sortedWith(compareByDescending<GlobalCountrySummary>{it.population}.thenBy{it.id});else->visible}
 }
 AlertDialog(onDismissRequest=onClose,title={Text("天下形势")},text={Column(Modifier.fillMaxWidth().heightIn(max=460.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text("${c.year}年${c.month+1}月 · 有归属领地国家 ${data.count{it.currentRegions>0}} · 无归属领地 ${data.count{it.currentRegions==0}}",style=MaterialTheme.typography.bodySmall)
  if(c.stateHistory.isNotEmpty())Text("最近兴衰："+c.stateHistory.last().let{r->"${r.year}年${r.month+1}月 · ${c.countries[r.country]?.name?:r.country} · ${if(r.restored)"复国"else"亡国"}"+(r.sponsor?.let{" · 援助国 "+(c.countries[it]?.name?:it)}?:"")+""},style=MaterialTheme.typography.bodySmall)
  Text("按行政区数量而非土地面积统计；亡国身份保留，支持释放原属领地复国。",style=MaterialTheme.typography.bodySmall)
  OutlinedTextField(query,{query=it.take(120)},label={Text("搜索国家")},singleLine=true,modifier=Modifier.fillMaxWidth())
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("疆域","国库","人口").forEach{kind->FilterChip(sorting==kind,{sorting=kind},label={Text(kind)})}}
  if(filtered.isEmpty())Text("没有匹配国家")
  LazyColumn(Modifier.weight(1f,fill=false).testTag("global-country-overview"),verticalArrangement=Arrangement.spacedBy(4.dp)){
   items(filtered,key={it.id}){n->
    OutlinedButton(onClick={onCountry(n.id)},modifier=Modifier.fillMaxWidth()){
     Column(Modifier.fillMaxWidth()){
      Text(n.name+if(n.id==c.home)" · 本国" else "")
      Text("${n.territorialStatus} · ${n.originalRegions} → ${n.currentRegions}区域 · ${n.cities}城",style=MaterialTheme.typography.bodySmall)
      Text("人口${n.population} · 国库${n.treasury} · 驻军${n.units} · 稳定${n.stability}",style=MaterialTheme.typography.bodySmall)
     }
    }
   }
  }
 }},confirmButton={TextButton(onClick=onClose){Text("关闭")}})
}
