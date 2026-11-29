package cn.chronicle.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.chronicle.core.*

/** Fixed consent footer is outside the scrollable source list. No transfer until explicit consent. */
@Composable internal fun ModelInstallDialog(spec:ModelSpec,state:ModelState,source:String,onSource:(String)->Unit,accepted:Boolean,onAccepted:(Boolean)->Unit,autoLoad:Boolean,onAutoLoad:(Boolean)->Unit,onLicense:()->Unit,onConfirm:()->Unit,onClose:()->Unit){
 val problem=ModelCatalog.compatibilityProblem(spec,BuildConfig.EXPERIMENTAL_ENGINE)
 val compatible=problem==null
 val allowed=accepted&&!state.working&&compatible&&ModelSourcePolicy.supports(spec,source)
 Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=true)){
  Surface(Modifier.fillMaxSize().imePadding().semantics { testTagsAsResourceId=true }){
   Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Text("安装模型",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);TextButton(onClick=onClose){Text("取消")}}
    Text(spec.label,style=MaterialTheme.typography.titleMedium)
    Text("${spec.bytes/1048576} MiB · ${spec.license}")
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
     Text("选择下载源")
     ModelTransfer.sources.forEach{(id,label)->Row(verticalAlignment=Alignment.CenterVertically){
      val available=ModelSourcePolicy.supports(spec,id)
      RadioButton(source==id,{onSource(id)},enabled=available,modifier=Modifier.testTag("model-install-source-$id"))
      TextButton(onClick={onSource(id)},enabled=available){Text(label)}
     }}
     Text("固定 SHA-256 校验；失败不安装，不更改游戏存档。")
     if(state.loaded)Text("确认后卸载旧模型，校验成功前保留旧文件。")
     TextButton(onClick=onLicense){Text("查看仓库与许可")}
    }
    HorizontalDivider()
    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(accepted,onAccepted,modifier=Modifier.testTag("model-install-consent"));TextButton(onClick={onAccepted(!accepted)},modifier=Modifier.weight(1f)){Text("我已核对许可并同意下载")}}
    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(autoLoad,onAutoLoad,modifier=Modifier.testTag("model-install-autoload"));Text("安装后自动加载")}
    Text(when{!compatible->problem.orEmpty();state.working->"另一项模型操作正在进行";!accepted->"请勾选许可确认";!ModelSourcePolicy.supports(spec,source)->"请选择兼容下载源";else->"已就绪，可以下载"},style=MaterialTheme.typography.labelSmall)
    Button(onClick={if(allowed)onConfirm()},enabled=allowed,modifier=Modifier.fillMaxWidth().testTag("model-install-confirm")){Text("下载并安装")}
   }
  }
 }
}
