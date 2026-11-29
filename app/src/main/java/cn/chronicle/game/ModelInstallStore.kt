package cn.chronicle.game

import android.content.Context
import android.content.SharedPreferences
import cn.chronicle.core.ModelSpec
import cn.chronicle.core.SaveJson
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Recoverable same-directory replacement. Never report success before durable metadata commit. */
internal object ModelInstallStore {
 private const val journalKey="model-install-journal-v1"
 private val fields=listOf("sha","active","active-spec")
 private fun move(from:File,to:File)=Files.move(from.toPath(),to.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
 private fun rollback(root:File,prefs:SharedPreferences,journal:JSONObject){
  val active=File(root,"active.gguf");val backup=File(root,"active.previous.gguf")
  if(journal.getBoolean("hadOld")){
   if(backup.isFile)move(backup,active)
   else require(active.isFile){"原模型恢复失败"}
  }else require(!active.exists()||active.delete()){"无法清理未完成安装"}
  val editor=prefs.edit()
  for(key in fields){if(journal.isNull(key))editor.remove(key)else editor.putString(key,journal.getString(key))}
  require(editor.remove(journalKey).commit()){"无法恢复模型元数据"}
 }
 @Synchronized fun recover(context:Context){
  val root=File(context.filesDir,"models");val prefs=context.getSharedPreferences("inference",0)
  val raw=prefs.getString(journalKey,null)
  if(raw!=null)rollback(root,prefs,JSONObject(raw))
  val backup=File(root,"active.previous.gguf")
  // With no journal, metadata is already committed; a leftover backup is cleanup only.
  require(!backup.exists()||backup.delete()){"无法清理旧模型备份"}
 }
 @Synchronized fun install(context:Context,candidate:File,digest:String,label:String,spec:ModelSpec?){
  recover(context)
  val root=File(context.filesDir,"models");val prefs=context.getSharedPreferences("inference",0)
  val active=File(root,"active.gguf");val backup=File(root,"active.previous.gguf")
  require(candidate.parentFile?.canonicalFile==root.canonicalFile&&candidate.name in setOf("qwen.part","import.part")&&candidate.isFile)
  require(digest.matches(Regex("[a-f0-9]{64}")))
  if(spec!=null){spec.verify();require(spec.sha256==digest&&spec.bytes==candidate.length())}
  RandomAccessFile(candidate,"rw").use{it.fd.sync()}
  val journal=JSONObject().put("hadOld",active.isFile)
  fields.forEach{key->journal.put(key,prefs.getString(key,null)?:JSONObject.NULL)}
  require(prefs.edit().putString(journalKey,journal.toString()).commit()){"无法保存安装恢复记录"}
  try{
   if(active.isFile)move(active,backup)
   move(candidate,active)
   val editor=prefs.edit().putString("sha",digest).putString("active",label)
   if(spec==null)editor.remove("active-spec")else editor.putString("active-spec",SaveJson.encodeToString(spec))
   require(editor.remove(journalKey).commit()){"无法保存安装元数据"}
  }catch(e:Exception){
   // Use the original snapshot even if a failed SharedPreferences commit changed in-memory values.
   try{rollback(root,prefs,journal)}catch(recovery:Exception){e.addSuppressed(recovery)}
   throw e
  }
  backup.delete()
 }
}
