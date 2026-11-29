package cn.chronicle.game
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.chronicle.core.*

@Composable internal fun GlobalConstructionDialog(atlas:GlobalAtlas,c:GlobalCampaign,initial:String?,saving:Boolean,commit:((GlobalCampaign)->GlobalCampaign)->Unit,onClose:()->Unit,initialAppointment:Boolean=false){
 val owners=remember(atlas,c.regionOwners,c.warOwners){GlobalCampaignEngine.owners(atlas,c)}
 val targets=remember(atlas,owners,c.home){GlobalConstruction.targets(atlas).filter{owners[it.region]==c.home}.sortedBy{it.name}}
 var selected by remember(initial){mutableStateOf(initial?.let{setOf(it)}?:emptySet())}
 var query by remember{mutableStateOf("")};var type by remember{mutableStateOf("全部")}
 var building by remember{mutableStateOf("FARM")};var local by remember{mutableStateOf(false)}
 var appoint by remember(initialAppointment){mutableStateOf(initialAppointment)};var minAbility by remember{mutableStateOf(50)};var minLoyalty by remember{mutableStateOf(30)};var nameQuery by remember{mutableStateOf("")}
 var chosen by remember{mutableStateOf<GlobalAppointee?>(null)}
 val visible=targets.filter{(type=="全部"||it.key.startsWith(if(type=="城市")"city:"else "region:"))&&(it.name.contains(query,true)||it.key.contains(query,true))}
 val plan=remember(atlas,c,selected,building,local){GlobalConstruction.plan(atlas,c,selected,building,local)}
 val target=targets.firstOrNull{selected.size==1&&it.key in selected}
 val candidates=if(target==null)emptyList()else GlobalAppointments.candidates(c,target).filter{it.ability>=minAbility&&it.loyalty>=minLoyalty&&it.name.contains(nameQuery,true)}.sortedByDescending{it.ability}
 Dialog(onDismissRequest={if(!saving)onClose()},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=true)){
  Surface(Modifier.fillMaxSize()){
   Column(Modifier.fillMaxSize().imePadding().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Text("中央建设与地方任官",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);TextButton(onClick=onClose,enabled=!saving,modifier=Modifier.testTag("global-construction-close")){Text("返回")}}
    Row{FilterChip(!appoint,{appoint=false},label={Text("建筑")});FilterChip(appoint,{appoint=true;chosen=null;if(selected.size>1)selected=emptySet()},label={Text("任官")})}
    if(!appoint||target==null){
     OutlinedTextField(query,{query=it.take(80)},label={Text("筛选城市、地区")},singleLine=true,modifier=Modifier.fillMaxWidth())
     Row(Modifier.horizontalScroll(rememberScrollState())){listOf("全部","城市","地区").forEach{kind->FilterChip(type==kind,{type=kind},label={Text(kind)})}}
     if(!appoint)Row{TextButton(onClick={selected=visible.filter{GlobalConstruction.level(c,it.key,building)<5&&!GlobalConstruction.blocked(c,it.region)}.take(100).map{it.key}.toSet()},enabled=!saving){Text("选择筛选结果（最多100）")};TextButton(onClick={selected=emptySet()}){Text("清空")}}
     Text("已选 ${selected.size} 处 · 中央国库 ${c.countries.getValue(c.home).treasury}")
     if(target!=null)Text("当前地点：${target.name}",style=MaterialTheme.typography.bodySmall)
     LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
      items(visible,key={it.key}){t->OutlinedCard(Modifier.fillMaxWidth()){Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
       Checkbox(t.key in selected,{checked->chosen=null;selected=if(appoint){if(checked)setOf(t.key)else emptySet()}else if(checked&&selected.size<100)selected+t.key else if(!checked)selected-t.key else selected},modifier=Modifier.testTag("global-construction-target-${t.key}"))
       Column(Modifier.weight(1f)){Text(t.name+" · "+if(t.key.startsWith("city:"))"城市"else"地区")
        Text(if(appoint)c.appointees[t.key]?.takeIf{it.owner==c.home}?.let{"${it.name} · 能力${it.ability}"}?:"尚未指定官员"else "等级 ${GlobalConstruction.level(c,t.key,building)}/5 · 地方金库 ${GlobalRegionalFinance.balance(c,t.region)}",style=MaterialTheme.typography.bodySmall)}
      }}}
     }
    }else{
     Row(verticalAlignment=Alignment.CenterVertically){Text(target.name,Modifier.weight(1f));TextButton(onClick={selected=emptySet();chosen=null}){Text("更换辖区")}}
     c.appointees[target.key]?.takeIf{it.owner==c.home}?.let{Text("现任：${it.name} · 能力${it.ability} · 忠诚${it.loyalty} · 建筑收入加成${GlobalAppointments.managementPercent(it)}%")}
     Text("高能力和忠诚增加辖区建筑收入；城市官员忠诚≥60时减缓新增账目问题。既有账目不会因任命消失。",style=MaterialTheme.typography.labelSmall)
     LazyColumn(Modifier.weight(1f)){
      item{OutlinedTextField(nameQuery,{nameQuery=it;chosen=null},label={Text("姓名筛选")},singleLine=true);Text("最低能力 ${minAbility}");Slider(minAbility.toFloat(),{minAbility=it.toInt();chosen=null},valueRange=50f..95f);Text("最低忠诚 ${minLoyalty}");Slider(minLoyalty.toFloat(),{minLoyalty=it.toInt();chosen=null},valueRange=30f..95f);TextButton(onClick={chosen=candidates.randomOrNull()},enabled=candidates.isNotEmpty()){Text("随机选择符合条件者")}}
      items(candidates){p->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(chosen==p,{chosen=p});Text("${p.name} · ${p.age}岁 · 能力${p.ability} · 忠诚${p.loyalty} · 收益+${GlobalAppointments.managementPercent(p)}%")}}
     }
    }
    if(appoint){
     val reason=target?.let{GlobalAppointments.problem(atlas,c,it)}
     Text(chosen?.let{"拟任：${it.name} · 支出10"}?: "选择辖区及候选人")
     if(reason!=null)Text(reason,color=MaterialTheme.colorScheme.error)
     Button(onClick={val p=chosen;val t=target;if(p!=null&&t!=null){commit{GlobalAppointments.appoint(atlas,it,t.key,p)};chosen=null}},enabled=!saving&&target!=null&&chosen?.let{it in candidates}==true&&reason==null,modifier=Modifier.fillMaxWidth()){Text("确认任命")}
    }else{
     Row(Modifier.horizontalScroll(rememberScrollState())){GlobalConstruction.buildings.forEach{b->FilterChip(building==b.id,{building=b.id},label={Text(GlobalConstruction.label(c,b))})}}
     Row(verticalAlignment=Alignment.CenterVertically){Checkbox(local,{local=it});Text("使用地方金库（同地区合计核算）")}
     Text("预计支出 ${plan.cost} · 每处升级一级")
     val chosenBuilding=GlobalConstruction.buildings.first{it.id==building}
     Text("和平年份每级增加 ${chosenBuilding.annualIncome} 国库收入；建设即时完成。",style=MaterialTheme.typography.labelSmall)
     plan.problem?.let{Text(it,color=MaterialTheme.colorScheme.error)}
     Button(onClick={val keys=selected;val kind=building;val payLocal=local;commit{GlobalConstruction.build(atlas,it,keys,kind,payLocal)}},enabled=!saving&&plan.problem==null,modifier=Modifier.fillMaxWidth().testTag("global-build-confirm")){Text("确认建设")}
    }
   }
  }
 }
}
