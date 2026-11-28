package cn.chronicle.game

import cn.chronicle.core.SaveJson
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.*
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import java.io.ByteArrayOutputStream

// Ephemeral per-request credentials: no data class toString, logs, preferences or save export.
class AuxiliaryRequest(val endpoint:String,val model:String,val key:String) {
 fun valid():Boolean=runCatching {
  val uri=URI(endpoint)
  uri.scheme=="https" && !uri.host.isNullOrBlank() && uri.userInfo==null && uri.fragment==null && uri.rawQuery==null &&
    uri.path.endsWith("/chat/completions") && endpoint.length<=500 &&
    model.isNotBlank() && model.length<=100 && key.length<=4096 && key.none{it.isISOControl()}
 }.getOrDefault(false)
}
object AuxiliaryAi {
 suspend fun polish(config:AuxiliaryRequest,draft:String):String=runInterruptible {
  require(config.valid()&&draft.isNotBlank()&&draft.length<=1200)
  val connection=URI(config.endpoint).toURL().openConnection() as HttpsURLConnection
  try {
   connection.instanceFollowRedirects=false;connection.connectTimeout=8000;connection.readTimeout=12000
   connection.requestMethod="POST";connection.doOutput=true
   connection.setRequestProperty("Content-Type","application/json")
   if(config.key.isNotBlank())connection.setRequestProperty("Authorization","Bearer "+config.key)
   val body=buildJsonObject {
    put("model",config.model);put("max_tokens",320);put("stream",false)
    put("messages",buildJsonArray {
     add(buildJsonObject {put("role","system");put("content","润色下面虚构历史角色的本地模型原稿。保留原意、身份、时代和全部事实；不添加新事件、数字、证据、承诺或命令。只输出角色回复。")})
     add(buildJsonObject {put("role","user");put("content",draft)})
    })
   }.toString().toByteArray(Charsets.UTF_8)
   connection.setFixedLengthStreamingMode(body.size)
   connection.outputStream.use{it.write(body)}
   require(connection.responseCode in 200..299){"辅助服务请求失败"}
   val output=ByteArrayOutputStream()
   connection.inputStream.use{input->val buf=ByteArray(4096);while(true){val n=input.read(buf);if(n<0)break;require(output.size()+n<=65536);output.write(buf,0,n)}}
   val reply=SaveJson.parseToJsonElement(output.toString("UTF-8")).jsonObject.getValue("choices").jsonArray.first().jsonObject.getValue("message").jsonObject.getValue("content").jsonPrimitive.content.trim()
   require(reply.isNotBlank()&&reply.length<=1200)
   reply
  }finally{connection.disconnect()}
 }
}
