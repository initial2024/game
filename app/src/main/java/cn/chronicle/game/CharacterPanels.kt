package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.chronicle.core.*

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable fun CharacterChat(vm:GameViewModel,w:World,onDecree:(Int,String)->Unit){
 val chat by vm.chat.collectAsState();val model by vm.models.state.collectAsState()
 val p=w.people.find {it.id==chat.person}?:return
 LaunchedEffect(p.id){vm.models.refreshInstalled()}
 var text by rememberSaveable(p.id){mutableStateOf("")};var approach by rememberSaveable(p.id){mutableStateOf("倾听")}
 var showFeedback by remember {mutableStateOf(false)}
 var showAuxiliary by remember {mutableStateOf(false)}
 var auxiliaryEndpoint by remember {mutableStateOf("")};var auxiliaryModel by remember {mutableStateOf("")};var auxiliaryKey by remember {mutableStateOf("")}
 val list=rememberLazyListState()
 LaunchedEffect(chat.records.size,chat.partial.isNotBlank()){
  val count=chat.records.size+(if(chat.records.isEmpty())1 else 0)+(if(chat.partial.isNotBlank())1 else 0)
  if(count>0)list.scrollToItem(count-1)
 }
 Dialog(onDismissRequest={vm.closeChat()},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=true)){
  val focus=LocalFocusManager.current
  val keyboard=LocalSoftwareKeyboardController.current
  Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId=true }) {Column(Modifier.fillMaxSize().imePadding().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.primaryContainer){Box(Modifier.size(40.dp),contentAlignment=Alignment.Center){Text(p.name.take(1),style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.onPrimaryContainer)}}
    Column(Modifier.weight(1f)){Text("与${p.name}交谈",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);Text(p.role,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)}
    TextButton(onClick={vm.closeChat()}){Text("关闭对话")}
   }
   Text("${p.role} · ${DialogueEngine.identity(w,p)} · ${when{model.loaded->"本地 AI";model.loading->"本地模型加载中";model.exists&&vm.models.autoLoadOnChat->"发送时自动加载本地 AI";else->"规则模板"}}",style=MaterialTheme.typography.labelSmall,modifier=Modifier.testTag("character-model-status"))
   Text("信任${p.trust} / ${if(DialogueEngine.foreign(w,p)!=null)"履约意愿"else"忠诚"}${p.loyalty} / 怀疑${p.suspicion}",style=MaterialTheme.typography.labelSmall)
   HorizontalDivider()
   LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,verticalArrangement=Arrangement.spacedBy(10.dp)){
    if(chat.records.isEmpty())item {Text("可以询问近况、政策或求学意愿。正式调查、派学和任免需要单独确认。")}
    itemsIndexed(chat.records){_,d->
     val user=d.role=="user"
     Row(Modifier.fillMaxWidth(),horizontalArrangement=if(user)Arrangement.End else Arrangement.Start){
      Surface(Modifier.fillMaxWidth(.88f),shape=MaterialTheme.shapes.large,color=if(user)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh){
       Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(if(user)"你 · 第${d.day}日" else "${p.name} · ${when(d.source){"model"->"本地模型";"auxiliary"->"本地＋API";else->"规则模板"}}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)
        Text(d.text,style=MaterialTheme.typography.bodyLarge)
        TextButton(onClick={onDecree(p.id,d.text)},enabled=!chat.working,modifier=Modifier.testTag("decree-${d.role}")){Text("拟为旨意")}
       }
      }
     }
    }
    if(chat.partial.isNotBlank())item {Surface(Modifier.fillMaxWidth(.88f),shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainerHigh){Column(Modifier.padding(12.dp)){Text("正在回复",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary);Text(chat.partial)}}}
   }
   if(chat.relationship.isNotBlank())Text("本次：${chat.relationship}",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelSmall)
   Text(chat.note,maxLines=2,style=MaterialTheme.typography.labelSmall)
   if(model.loading) {LinearProgressIndicator(Modifier.fillMaxWidth());Text(model.status,maxLines=1,style=MaterialTheme.typography.labelSmall)}
   if(DialogueEngine.access(w,p.id)==null){
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){DialogueEngine.approaches.take(3).forEach {a->FilterChip(selected=a==approach,onClick={approach=a},label={Text(a)})}}
    OutlinedTextField(text,{text=it.take(400)},modifier=Modifier.fillMaxWidth().heightIn(max=120.dp).testTag("release-character-chat-input"),label={Text("说些什么…")},enabled=!chat.working,maxLines=3)
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
     if(chat.working)OutlinedButton(onClick={vm.cancelAi()},modifier=Modifier.weight(1f)){Text(if(model.loading)"取消加载"else"取消生成")}else Button(onClick={focus.clearFocus();keyboard?.hide();vm.sendChat(text,approach);text=""},enabled=text.isNotBlank(),modifier=Modifier.weight(1f)){Text("发送对话")}
     if(chat.note.isNotBlank())TextButton(onClick={showFeedback=true}){Text("反馈")}
    }
    ModelPanel(vm,compact=true)
    if(!chat.working)TextButton(onClick={showAuxiliary=true},enabled=text.isNotBlank()){Text("本次使用本地 AI ＋辅助 API")}
   }
  }}
 }
 if(showAuxiliary)AlertDialog(onDismissRequest={showAuxiliary=false},title={Text("本次辅助 API（可选）")},text={Column(Modifier.verticalScroll(rememberScrollState())){
  Text("首先由本地模型生成。仅在成功且身份校验通过后，将本次本地原稿发送给你填写的服务商，可能含游戏人物信息。不会上传存档或历史聊天；可能产生服务商费用。默认发送对话不联网。凭证仅留在当前对话界面的内存中。")
  OutlinedTextField(auxiliaryEndpoint,{auxiliaryEndpoint=it.take(500)},label={Text("HTTPS 完整地址 /chat/completions")},singleLine=true)
  OutlinedTextField(auxiliaryModel,{auxiliaryModel=it.take(100)},label={Text("模型 ID")},singleLine=true)
  OutlinedTextField(auxiliaryKey,{auxiliaryKey=it.take(4096)},label={Text("API Key（如服务要求）")},singleLine=true,visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation())
 }},confirmButton={TextButton(enabled=AuxiliaryRequest(auxiliaryEndpoint.trim(),auxiliaryModel.trim(),auxiliaryKey).valid()&&text.isNotBlank(),onClick={vm.sendChat(text,approach,AuxiliaryRequest(auxiliaryEndpoint.trim(),auxiliaryModel.trim(),auxiliaryKey));text="";showAuxiliary=false}){Text("同意本次发送")}},dismissButton={TextButton(onClick={showAuxiliary=false;auxiliaryKey=""}){Text("取消")}})
 if(showFeedback)AlertDialog(onDismissRequest={showFeedback=false},title={Text("对话反馈")},text={Text(chat.note)},confirmButton={TextButton(onClick={showFeedback=false}){Text("知道了")}})
}

@Composable fun AcademyPanel(w:World,ask:(Command)->Unit){
 var section by rememberSaveable {mutableStateOf("学院")};var person by rememberSaveable {mutableIntStateOf(1)};var destination by rememberSaveable {mutableIntStateOf(-1)}
 var chooseTutor by remember {mutableStateOf(false)};var chooseStudent by remember {mutableStateOf(false)}
 if(chooseTutor)PersonPicker(w,"选择讲席",{it.alive&&it.ability>=40&&!EducationEngine.busy(w,it.id)&&w.journey?.companion!=it.id},{chooseTutor=false}){ask(Command("APPOINT_TUTOR",target=it.toString()))}
 if(chooseStudent)PersonPicker(w,"选择派学人物",{it.alive&&it.ageQuarters>=72&&it.id!=w.academy.tutor&&!EducationEngine.busy(w,it.id)&&w.journey?.let {j->j.companion==it.id||j.regent==it.id}!=true},{chooseStudent=false}){person=it}
 Row {listOf("学院","派学","在读").forEach {t->FilterChip(selected=t==section,onClick={section=t},label={Text(t)})}}
 when(section){
  "学院"->{Text("国家学院 · ${w.academy.level}级",style=MaterialTheme.typography.titleLarge);Text("学额${w.academy.level}，每季维护${w.academy.level*2}万两。学习收益按每日实际学院等级与讲席能力累计。")
   val tutor=EducationEngine.teacher(w);Text("现任讲席：${tutor?.let {"${it.name} · ${EducationEngine.grade(it)}级"}?:"缺席，国内授课暂停"}")
   if(w.academy.level<5)OutlinedButton(onClick={ask(Command("ACADEMY_UPGRADE"))}){Text("扩建学院 · 120万两 / 180日")}
   TextButton(onClick={chooseTutor=true}){Text("更换讲席")}
  }
  "派学"->{val candidates=w.people.filter {it.alive&&it.ageQuarters>=72};val p=candidates.firstOrNull {it.id==person}?:candidates.firstOrNull()
   if(p!=null){Text("派学人物：${p.name} · 能力${p.ability}");OutlinedButton(onClick={chooseStudent=true}){Text("点选派学人物")}
    Column {FilterChip(selected=destination<0,onClick={destination=-1},label={Text("国家学院 · ${w.academy.level}级")});w.neighbors.forEachIndexed {i,n->FilterChip(selected=destination==i,onClick={destination=i},label={Text("${n.name} · 学宫${n.academyLevel}级 / 师资${n.teacherLevel}级")})}}
    Text("完整学期预计能力+${EducationEngine.expected(w,destination)}，受100上限限制；途中不授课，师资缺席或邦交恶化会影响学业。")
    Text("国内：7+90+7日，50万两；国外：往返各${14+destination.coerceAtLeast(0)*7}日，研习180日，140万两。")
    OutlinedButton(onClick={ask(Command(if(destination<0)"STUDY_HOME"else"STUDY_ABROAD",region=destination.coerceAtLeast(0),target=p.id.toString()))}){Text("预览派学")}
   }
  }
  else->{if(w.studies.isEmpty())Text("暂无在读人物。")
   w.studies.forEach {s->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text("${w.people.first {it.id==s.person}.name} · ${if(s.destination<0)"国家学院"else w.neighbors[s.destination].name}");Text("${s.phase} · 行旅剩余${s.travel}日 · 课业剩余${s.remaining}日");TextButton(onClick={ask(Command("RECALL_STUDENT",target=s.person.toString()))},enabled=s.phase!="返程"){Text("召回 · 按实际课业结算")}}}}
  }
 }
}
