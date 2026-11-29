package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*

@Composable internal fun GlobalPoliticsDialog(c:GlobalCampaign,saving:Boolean,onReform:(String)->Unit,onClose:()->Unit){
 val n=c.countries.getValue(c.home)
 val identity=n.identity
 val options=remember(c){GlobalEraSociety.options(c,c.home)}
 val problem=GlobalEraSociety.problem(c,c.home)
 var selected by remember(identity){mutableStateOf<String?>(null)}
 val target=options.firstOrNull{it.institution==selected}
 AlertDialog(onDismissRequest={if(!saving)onClose()},title={Text("政制改革 · "+n.name)},text={
  Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   if(identity!=null){
    Text("现行：${identity.institution} · ${identity.thought}")
    Text("改革压力 ${identity.reformPressure}/100 · 稳定度 ${n.stability}/100")
    LinearProgressIndicator(progress={identity.reformPressure/100f},modifier=Modifier.fillMaxWidth())
    Text("国库 ${n.treasury} · 改革费用30 · 稳定度-5 · 冷却5年")
    identity.lastReformYear?.let{Text("最近改革：${it}年")}
    Text("高税负和低稳定度增加压力。改革会改变制度、治理思想及财政参数，不会自动改变国名、疆域或玩家权限。",style=MaterialTheme.typography.bodySmall)
    options.forEach{p->
     OutlinedCard(Modifier.fillMaxWidth()){Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
      RadioButton(selected==p.institution,{selected=p.institution},enabled=!saving,modifier=Modifier.testTag("global-politics-option-"+p.institution))
      Column(Modifier.weight(1f)){Text(p.institution);Text("${p.thought} · ${p.rulerTitle}",style=MaterialTheme.typography.bodySmall);Text("税收阈值${p.taxTolerance}% · 行政费用+${p.administrationCost}",style=MaterialTheme.typography.labelSmall)}
     }}
    }
   }else Text("请先在本国详情生成时代国情。")
   problem?.let{Text(it,color=MaterialTheme.colorScheme.error)}
  }
 },confirmButton={TextButton(onClick={target?.let{onReform(it.institution)}},enabled=!saving&&target!=null&&problem==null,modifier=Modifier.testTag("global-politics-confirm")){Text("确认改革")}},dismissButton={TextButton(onClick=onClose,enabled=!saving){Text("关闭")}})
}
