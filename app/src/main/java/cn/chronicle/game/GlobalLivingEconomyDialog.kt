package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

@Composable internal fun GlobalLivingEconomyDialog(atlas:GlobalAtlas,c:GlobalCampaign,selected:String,onToggle:(Boolean)->Unit,onClose:()->Unit){
 val id=selected.takeIf{it in c.countries}?:c.home
 val name=c.countries.getValue(id).name
 val market=c.market[id]
 val migrations=c.migrationHistory.filter{it.from==id||it.to==id}.takeLast(8).asReversed()
 AlertDialog(onDismissRequest=onClose,title={Text("资源市场 · $name")},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("扩展经济模拟",Modifier.weight(1f));Switch(c.livingEconomy,onCheckedChange=onToggle)}
  Text("开启后年度结算实际库存、消耗、邻国市场及人口迁移。数值为架空游戏参数，不是现实统计；关闭保留库存。",style=MaterialTheme.typography.bodySmall)
  if(market==null)Text("尚无市场记录；启用后推进一年生成。")
  else for(g in GlobalLivingEconomy.goods){
   val s=market.goods.getValue(g)
   HorizontalDivider();Text(g,style=MaterialTheme.typography.titleMedium)
   Text("库存 ${s.stock} · 年产 ${s.production} · 消耗 ${s.consumption}")
   Text("缺口 ${s.shortage} · 参考价格 ${s.price}资金/单位",style=MaterialTheme.typography.bodySmall)
  }
  Text("近期跨国迁移",style=MaterialTheme.typography.titleSmall)
  if(migrations.isEmpty())Text("暂无记录")
  for(m in migrations)Text("${m.year}年 · ${c.countries.getValue(m.from).name} → ${c.countries.getValue(m.to).name} · ${m.people}人",style=MaterialTheme.typography.bodySmall)
 }},confirmButton={TextButton(onClick=onClose){Text("关闭")}})
}
