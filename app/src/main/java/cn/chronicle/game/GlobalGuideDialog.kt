package cn.chronicle.game
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

@Composable internal fun GlobalGuideDialog(atlas:GlobalAtlas,c:GlobalCampaign?,saving:Boolean,onAction:(String)->Unit,onClose:()->Unit){
 val step=remember(atlas,c){GlobalBeginnerGuide.next(atlas,c)}
 AlertDialog(onDismissRequest=onClose,title={Text("新手指南 · 山河纪年")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("当前建议：${step.short}",style=MaterialTheme.typography.titleMedium)
  Text(step.detail)
  c?.let{game->Text("当前国库：${game.countries.getValue(game.home).treasury} · ${game.year}年${game.month+1}月")}
  HorizontalDivider()
  Text("1. 地图：拖动、双指缩放；点击城点或疆域查看详情，查找可按国家、地区和城市检索。")
  Text("2. 建设：点地图地点或中央建设面板，选择建筑。批量建设前检查总费用；地方出资只使用对应地方金库。")
  Text("3. 任官：先选辖区，再按姓名、能力、忠诚筛选。随机选择只是预选，确认才扣款。")
  Text("4. 时间：开始时建议手动推进一月。年度财政结算后再评估建设与研究，避免一开始就自动高速演化。")
  Text("5. 战事：非必做任务。先理解国情和军政功能；地图颜色和边界反映游戏内状态。")
  Text("6. 本地AI：可选。没有模型也能使用规则叙事与治理。模型中心先勾选许可，再下载安装。")
  if(c!=null){HorizontalDivider();TextButton(onClick={onAction("country")},enabled=!saving){Text("查看本国政务")};TextButton(onClick={onAction("history")},enabled=!saving){Text("阅读纪年史册")}}
  Text("引导不会自动花费资金、改变存档或推进时间。只有确认实际游戏操作才生效。",style=MaterialTheme.typography.labelSmall)
 }},confirmButton={TextButton(onClick={onAction(step.action)},enabled=!saving,modifier=Modifier.testTag("global-guide-next")){Text(if(step.action=="month")"确认推进一月"else"前往下一步")}},dismissButton={TextButton(onClick=onClose,modifier=Modifier.testTag("global-guide-close")){Text("关闭")}})
}
