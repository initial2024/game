package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cn.chronicle.core.*
import kotlinx.coroutines.*

@Composable internal fun GlobalRoleChatDialog(c:GlobalCampaign,id:String,localChat:suspend (GlobalRoleCard,String)->String,close:()->Unit){
 val scope=rememberCoroutineScope()
 var role by remember(id){mutableStateOf("史官")}
 var question by remember(id){mutableStateOf("")}
 var reply by remember(id){mutableStateOf("")}
 var original by remember(id){mutableStateOf("")}
 var source by remember(id){mutableStateOf("")}
 var busy by remember(id){mutableStateOf(false)}
 var request by remember(id){mutableStateOf<Job?>(null)}
 var external by remember(id){mutableStateOf(false)}
 var endpoint by remember(id){mutableStateOf("")}
 var model by remember(id){mutableStateOf("")}
 var key by remember(id){mutableStateOf("")}
 var error by remember(id){mutableStateOf("")}
 val card=GlobalDialogue.card(c,id,role)
 AlertDialog(onDismissRequest={if(!busy)close()},title={Text("${c.countries.getValue(id).name} · 虚构角色")},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("独立对话，不执行国家命令，不修改存档。",style=MaterialTheme.typography.bodySmall)
  Row(Modifier.horizontalScroll(rememberScrollState())){GlobalDialogue.roles.forEach{r->FilterChip(role==r,{role=r;reply="";original="";source="";external=false;error=""},enabled=!busy,label={Text(r)})}}
  OutlinedTextField(question,{question=it.take(180)},label={Text("向${role}询问")},modifier=Modifier.fillMaxWidth(),enabled=!busy,maxLines=3)
  Button(onClick={busy=true;error="";external=false;original="";reply="";val q=question;val selected=card;request=scope.launch{
   try{original=localChat(selected,q);reply=original;source="本地AI"}
   catch(e:CancellationException){error="已取消本地生成。";throw e}
   catch(e:Exception){reply=GlobalDialogue.fallback(selected);source="规则回退";error="本地模型未生成有效回复。"}
   finally{busy=false;request=null}
  }},enabled=!busy&&question.isNotBlank()){Text(if(busy)"处理中…"else"本地回复")}
  if(busy)TextButton(onClick={request?.cancel()}){Text("取消当前请求")}
  if(reply.isNotBlank()){Text(source,style=MaterialTheme.typography.labelMedium);Text(if(source=="规则回退")"规则记录"else"AI演绎 · 非事实记录",style=MaterialTheme.typography.bodySmall);Text(reply)}
  if(original.isNotBlank()&&!busy&&!external)TextButton(onClick={external=true}){Text("可选API润色")}
  if(external){
   Text("仅发送以下本地原稿及润色指令。不会上传存档或对话历史。密钥仅保留在当前窗口内。",style=MaterialTheme.typography.bodySmall)
   Text(original,style=MaterialTheme.typography.bodySmall)
   OutlinedTextField(endpoint,{endpoint=it.take(500)},label={Text("HTTPS /chat/completions 地址")},enabled=!busy,singleLine=true)
   OutlinedTextField(model,{model=it.take(100)},label={Text("模型名称")},enabled=!busy,singleLine=true)
   OutlinedTextField(key,{key=it.take(4096)},label={Text("API Key")},enabled=!busy,singleLine=true,visualTransformation=PasswordVisualTransformation())
   val config=AuxiliaryRequest(endpoint.trim(),model.trim(),key)
   Button(onClick={val draft=original;busy=true;error="";request=scope.launch{
    try{reply=withContext(Dispatchers.IO){withTimeout(25000){AuxiliaryAi.polish(config,draft)}};source="本地AI＋API润色";external=false}
    catch(e:TimeoutCancellationException){error="辅助请求超时；保留原有回复。"}
    catch(e:CancellationException){error="已取消辅助请求；保留原有回复。";throw e}
    catch(e:Exception){error="辅助请求失败；保留原有回复。"}
    finally{busy=false;request=null}
   }},enabled=!busy&&config.valid()){Text("确认发送所示原稿")}
   TextButton(onClick={external=false},enabled=!busy){Text("取消发送")}
  }
  if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(onClick=close,enabled=!busy){Text("关闭")}})
}
