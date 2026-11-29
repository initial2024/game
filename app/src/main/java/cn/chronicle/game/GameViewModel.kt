package cn.chronicle.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.chronicle.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class UiState(val world:World?=null,val slot:Int=1,val slots:List<Slot> = emptyList(),val busy:Boolean=false,val message:String="",val archive:List<Entry> = emptyList(),val offset:Int=0,val aiText:String="",val generating:Boolean=false,val paused:Boolean=true,val speed:Int=1,val ready:Boolean=false,val cityId:String?=null,val clockCommitting:Boolean=false)
data class ChatState(val person:Int?=null,val records:List<DialogueRecord> = emptyList(),val working:Boolean=false,val partial:String="",val note:String="",val relationship:String="")
class GameViewModel(app:Application):AndroidViewModel(app) {
 private val store=Store(app)
 private val resumePrefs=app.getSharedPreferences("resume-world",0)
 private val lock=Mutex()
 private val mutable=MutableStateFlow(UiState())
 val state=mutable.asStateFlow()
 val models=ModelManager(app)
 private var generation:Job?=null
 private val generationEpoch=java.util.concurrent.atomic.AtomicLong()
 private val chatMutable=MutableStateFlow(ChatState())
 val chat=chatMutable.asStateFlow()
 private var chatJob:Job?=null
 private var chatEpoch=0L
 private val chatOpenEpoch=java.util.concurrent.atomic.AtomicLong()
 @Volatile private var foreground=true
 fun foreground(active:Boolean) {foreground=active;models.foreground=active;if(active)models.resumed()}
 fun toggleClock() {
  mutable.update {ui->
   val world=ui.world
   when{
    !ui.paused->ui.copy(paused=true)
    world==null->ui.copy(message="请先建立游戏存档")
    world.ended->ui.copy(message="本纪年已结束，档案仍可查看。")
    ChronicleEngine.needsPause(world)->ui.copy(message="请先在剧情的目标与奏报中阅毕重大奏报，再继续时间。")
    ui.clockCommitting->ui.copy(message="正在完成此前的时间结算，请在结算结束后继续。")
    else->ui.copy(paused=false)
   }
  }
 }
 fun changeSpeed() {val values=listOf(1,4,16,64);mutable.update { currentUi -> currentUi.copy(speed=values[(values.indexOf(currentUi.speed)+1)%values.size]) }}
 /** Advance exactly one game day while paused, through the authoritative transaction. */
 fun advanceOneDay() = task {
  val current=mutable.value.world?:error("请先建立游戏存档")
  require(mutable.value.paused){"请先暂停时间再单步推进"}
  require(!current.ended){"本纪年已结束"}
  require(!ChronicleEngine.needsPause(current)){"请先阅毕重大奏报"}
  val result=RealtimeEngine.advance(current,1,stopOnImportant=true)
  require(result.world.day==current.day+1){"时间未能推进，请保留存档排查"}
  val meaningful=result.entry.events.isNotEmpty()||result.entry.ledger.isNotEmpty()
  store.commit(mutable.value.slot,current.revision,result,meaningful)
  mutable.update { previous->previous.copy(world=result.world,paused=true,slots=if(meaningful)store.slots() else previous.slots,message="已推进1日：${result.world.date}（已存档）") }
 }
 init {
  viewModelScope.launch(Dispatchers.IO) {
   while(isActive) {
    delay(2000)
    if(!foreground || mutable.value.paused || mutable.value.busy || mutable.value.world==null || lock.isLocked)continue
    lock.withLock {
     // Claim the tick atomically against pause and manual tasks.
      val snapshot=mutable.value
      val current=snapshot.world?:return@withLock
      if(!foreground||snapshot.paused||snapshot.busy||snapshot.clockCommitting)return@withLock
      if(!mutable.compareAndSet(snapshot,snapshot.copy(clockCommitting=true)))return@withLock
      try {
       val out=RealtimeEngine.advance(current,snapshot.speed,stopOnImportant=true)
       val meaningful=out.entry.events.isNotEmpty()||out.entry.ledger.isNotEmpty()
       store.commit(snapshot.slot,current.revision,out,meaningful)
       val updatedSlots=if(meaningful)store.slots()else null
       mutable.update { ui -> ui.copy(world=out.world,paused=ui.paused||ChronicleEngine.needsPause(out.world)||out.world.ended,slots=updatedSlots?:ui.slots,clockCommitting=false) }
      }catch(e:CancellationException){throw e}
      catch(e:Exception){mutable.update {ui->ui.copy(paused=true,message="时间已暂停：${e.message}",clockCommitting=false)}}
      finally{mutable.update{ui->if(ui.clockCommitting)ui.copy(clockCommitting=false)else ui}}
    }
   }
  }
 }
 init { viewModelScope.launch(Dispatchers.IO) { runCatching { val slots=store.slots(); val remembered=resumePrefs.getInt("slot",1); val id=slots.firstOrNull {it.id==remembered}?.id?:slots.firstOrNull()?.id?:1; mutable.value=UiState(world=loadWorld(id),slot=id,slots=slots,ready=true) }.onFailure { mutable.update {currentUi->currentUi.copy(ready=true)};message("存档读取失败：${it.message}。请保留数据并导出排查。") } } }
 private fun loadWorld(id:Int):World? {
  val world=store.load(id)?:return null;val upgraded=RealtimeEngine.refundLegacyChat(world)?:return world
  store.commit(id,world.revision,upgraded);return upgraded.world
 }
 fun openCity(id:String){val w=mutable.value.world?:return;if(MunicipalEngine.all(w).any {it.id==id})mutable.update {it.copy(cityId=id)}}
 fun closeCity(){mutable.update {it.copy(cityId=null)}}
 fun message(text:String) { mutable.update { currentUi -> currentUi.copy(message=text) } }
 fun newGame(name:String,ruler:String,strategy:String,difficulty:String,seed:String,era:String="启元",scale:String="中等国家",atmosphere:String="均势博弈",setting:String="工业初兴",guided:Boolean=false,protection:Boolean=true) = task {
  val id=(1..8).firstOrNull { n -> store.slots().none { it.id==n } } ?: error("8 个存档槽已满，请导出后保留现有游戏。")
  val number=seed.toLongOrNull() ?: error("世界种子须为 64 位整数。")
  cancelAi();chatMutable.value=ChatState();val w=ChronicleEngine.start(NewGame.create(name,ruler,strategy,difficulty,number,era,scale,atmosphere,setting),guided,protection);store.create(id,w);resumePrefs.edit().putInt("slot",id).commit();mutable.update { currentUi -> currentUi.copy(world=w,slot=id,cityId=null,slots=store.slots(),paused=guided,aiText="",archive=emptyList(),message="新纪年已建立。每次行动自动保存。") }
 }
 fun submit(commands:List<Command>,expected:Long) {
  if(mutable.value.busy || commands.isEmpty()) return
  cancelAi()
  task {
   val start=mutable.value.world ?: error("请先新建游戏")
   require(expected<=start.revision) { "局势已改变，请重新预览。" }
   // Preflight the entire bounded plan before any database mutation.
   var preview=start
   commands.take(3).forEach { preview=RealtimeEngine.submit(preview,it,preview.revision).world }
   for(c in commands.take(3)) {
    val current=mutable.value.world!!; val out=RealtimeEngine.submit(current,c,current.revision)
    store.commit(mutable.value.slot,current.revision,out)
    mutable.update { currentUi -> currentUi.copy(world=out.world,paused=currentUi.paused||ChronicleEngine.needsPause(out.world)||out.world.ended,slots=store.slots(),aiText="",message="已执行${Rules.label(c)}，自动存档完成。") }
   }
   if(models.isLoaded) generate()
  }
 }
 fun load(id:Int)=task { cancelAi();chatMutable.value=ChatState(); val w=loadWorld(id)?:error("存档不存在");resumePrefs.edit().putInt("slot",id).commit();mutable.update { currentUi -> currentUi.copy(world=w,slot=id,cityId=null,paused=true,aiText="",archive=emptyList(),offset=0,message="存档已读取。") } }
 fun manualSave()=task { val id=(1..8).firstOrNull { n->store.slots().none { it.id==n } } ?: error("没有空存档槽");store.copyTo(mutable.value.slot,id);mutable.update { currentUi -> currentUi.copy(slots=store.slots(),message="已建立独立快照：槽 $id") } }
 fun deleteSave(id:Int)=task {
  require(id in 1..8){"存档槽超出范围"}
  val active=mutable.value.world!=null&&mutable.value.slot==id
  if(active)cancelAi()
  store.deleteSlot(id)
  val remaining=store.slots()
  if(active) {
   // A removed active world must never keep ticking or accept an old map order.
   mutable.update { it.copy(world=null,paused=true,cityId=null,aiText="",archive=emptyList(),offset=0) }
   chatMutable.value=ChatState()
   val fallback=remaining.firstOrNull()
   val nextId=fallback?.id?:1
   val nextWorld=fallback?.let {loadWorld(it.id)}
   resumePrefs.edit().putInt("slot",nextId).commit()
   mutable.update {it.copy(world=nextWorld,slot=nextId,slots=remaining,paused=true,cityId=null,archive=emptyList(),offset=0,aiText="",message=if(nextWorld==null)"已删除槽 $id，当前没有存档，请重新开局。" else "已删除槽 $id，自动切换至槽 $nextId（时间已暂停）。")}
  } else {
   mutable.update {it.copy(slots=remaining,message="已永久删除槽 $id，其他存档不变。")}
  }
 }
 fun page(offset:Int)=task { val p=offset.coerceAtLeast(0);mutable.update { currentUi -> currentUi.copy(archive=store.history(mutable.value.slot,p,5),offset=p) } }
 suspend fun exportDialogues(uri:android.net.Uri)=withContext(Dispatchers.IO){lock.withLock {getApplication<Application>().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {store.exportDialogues(mutable.value.slot,it)}?:error("文件无法打开")}}
 suspend fun export():String=withContext(Dispatchers.IO) { lock.withLock { store.export(mutable.value.slot) } }
 fun import(text:String)=task { val id=(1..8).firstOrNull { n->store.slots().none { it.id==n } }?:error("没有空槽");store.import(text,id);mutable.update { currentUi -> currentUi.copy(slots=store.slots(),message="导入完成，位于槽 $id。") } }
 fun parse(text:String,ready:(Preview)->Unit) {
  cancelAi();val w=mutable.value.world?:return
  if(!models.isLoaded) {ready(EraRules.parse(text,w));return}
  val token=generationEpoch.incrementAndGet();val slot=mutable.value.slot
  fun current()=generationEpoch.get()==token&&mutable.value.slot==slot&&mutable.value.world?.revision==w.revision
  generation=viewModelScope.launch {
   mutable.update { currentUi -> currentUi.copy(generating=true) }
   try {val result=withContext(Dispatchers.IO){models.interpret(text,w)};if(current())ready(result)}
   catch(e:CancellationException) { }
   catch(e:Exception) {if(current())ready(EraRules.parse(text,w).copy(description="本地 AI 未能解析，已退回规则选项。"))}
   finally {if(generationEpoch.get()==token)mutable.update { currentUi -> currentUi.copy(generating=false) }}
  }
 }
 fun generate() {
  cancelAi();val w=mutable.value.world?:return;val slot=mutable.value.slot;val token=generationEpoch.incrementAndGet()
  generation=viewModelScope.launch {
   mutable.update { currentUi -> currentUi.copy(generating=true) }
   try {
    val text=withContext(Dispatchers.IO) { models.narrate(MemoryEngine.context(w)) }
    if(generationEpoch.get()==token&&mutable.value.slot==slot && mutable.value.world?.revision==w.revision) mutable.update { currentUi -> currentUi.copy(aiText=if(w.setting==EraRules.ANCIENT&&listOf("蒸汽","电力","火车","机枪","飞机","铁路").any(text::contains)) "本次演绎超出古代时代范围，已保留规则叙事。" else if(w.journey?.revealed==false && listOf("陛下","皇帝","君主",w.ruler).any {text.contains(it)}) "本次演绎可能泄露隐藏身份，已丢弃。请参考规则叙事。" else text) }
   } catch(e:CancellationException) { /* authoritative turn was already saved */ }
   catch(e:Exception) { if(generationEpoch.get()==token&&mutable.value.slot==slot)message("AI 暂不可用，已保留规则叙事：${e.message}") }
   finally { if(generationEpoch.get()==token&&mutable.value.slot==slot) mutable.update { currentUi -> currentUi.copy(generating=false) } }
  }
 }
 fun openChat(id:Int){
  cancelAi();val request=chatOpenEpoch.incrementAndGet()
  viewTask {
   if(request!=chatOpenEpoch.get())return@viewTask
   val slot=mutable.value.slot
   val w=mutable.value.world?:error("请先新建游戏");require(w.people.any {it.id==id})
   val records=store.dialogues(slot,id,100)
   val next=ChatState(id,records,note=DialogueEngine.access(w,id)?:"对话仅供交流；实际政策须通过行动确认。")
   publishChat(request,slot,next)
  }
 }
 fun openFamilyChat(family:Int){
  cancelAi();val request=chatOpenEpoch.incrementAndGet()
  viewTask {
   if(request!=chatOpenEpoch.get())return@viewTask
   val slot=mutable.value.slot
   var w=mutable.value.world?:error("请先新建游戏")
   if(family !in w.familyPeople){
    val out=RealtimeEngine.submit(w,Command("FAMILY_CONTACT",target=family.toString()),w.revision)
    store.commit(slot,w.revision,out);w=out.world
    // The durable transaction must remain visible even if the dialogue was dismissed.
    withContext(Dispatchers.Main.immediate){
     if(mutable.value.slot==slot)mutable.update{it.copy(world=out.world)}
    }
   }
   if(request!=chatOpenEpoch.get())return@viewTask
   val id=w.familyPeople.getValue(family)
   val records=store.dialogues(slot,id,100)
   val next=ChatState(id,records,note=DialogueEngine.access(w,id)?:"家族交流免费；关系按规则结算，宫廷和备孕安排须单独确认。")
   publishChat(request,slot,next)
  }
 }
 private suspend fun publishChat(request:Long,slot:Int,next:ChatState)=withContext(Dispatchers.Main.immediate){
  if(request==chatOpenEpoch.get()&&mutable.value.slot==slot){
   models.refreshInstalled()
   chatMutable.value=next
  }
 }
 fun closeChat(){chatOpenEpoch.incrementAndGet();cancelAi();chatMutable.value=ChatState()}
 fun sendChat(text:String,approach:String,auxiliary:AuxiliaryRequest?=null){
  if(chatMutable.value.working||mutable.value.busy||text.isBlank())return
  cancelAi();val token=++chatEpoch
  chatMutable.value=chatMutable.value.copy(working=true,partial="",note="正在准备对话…")
  chatJob=viewModelScope.launch(Dispatchers.IO){
   var world:World?=null;var person:Person?=null;var slot=0;var previous=emptyList<DialogueRecord>()
   try {
    lock.withLock {
     val w=mutable.value.world?:error("请先新建游戏");val id=chatMutable.value.person?:error("人物已关闭");val p=w.people.first {it.id==id};require(DialogueEngine.access(w,id)==null){DialogueEngine.access(w,id)?:"无法交谈"}
     val clean=text.trim().take(400);val cmd=Command("CONVERSE",target=id.toString(),mode=DialogueEngine.approach(approach,clean),objective=DialogueEngine.topic(clean),text=clean)
     val out=RealtimeEngine.submit(w,cmd,w.revision)
     slot=mutable.value.slot;previous=store.dialogues(slot,id,6)
     val record=DialogueRecord(id,"user",clean,w.day,"player");store.startDialogue(slot,w.revision,out,record)
     val x=out.world;world=x;person=x.people.first {it.id==p.id}
     mutable.update {it.copy(world=x,message="交谈已保存；无需支付资金或等待冷却。")}
     chatMutable.value=chatMutable.value.copy(records=(chatMutable.value.records+record).takeLast(100),relationship=DialogueEngine.relationship(p,person!!,if(DialogueEngine.foreign(x,person!!)!=null)"履约意愿"else"忠诚")+(if(p==person)"（重复内容或话题已充分交流）"else""),note=if(models.isLoaded)"本地模型生成中…"else"正在检查默认模型，准备自动加载…")
    }
    val w=world!!;val p=person!!
    var fallbackReason=""
    val localReply=try {
     models.ensureLoadedForChat()
     currentCoroutineContext().ensureActive()
     if(token==chatEpoch)chatMutable.value=chatMutable.value.copy(note="本地模型生成中…")
     models.chat(w,p,previous,text){part->if(token==chatEpoch)chatMutable.value=chatMutable.value.copy(partial=part)}
    }catch(e:Exception){currentCoroutineContext().ensureActive();fallbackReason=e.message?.take(160)?:"本地模型未完成生成";SpokenReply(DialogueEngine.fallback(w,p,text),"template")}
    var enhanced:SpokenReply?=null
    var auxiliaryNote=""
    if(auxiliary!=null){
     if(localReply.source=="model"&&token==chatEpoch&&mutable.value.world?.revision==w.revision&&DialogueEngine.sanitize(w,p,localReply.text)==localReply.text){
      if(token==chatEpoch)chatMutable.value=chatMutable.value.copy(note="已生成本地原稿，正在调用本次授权的辅助 API…")
      try{val polished=withTimeout(25000){AuxiliaryAi.polish(auxiliary,localReply.text)};if(DialogueEngine.sanitize(w,p,polished)==polished)enhanced=SpokenReply(polished,"auxiliary") else auxiliaryNote=" · 辅助回复未通过校验"}catch(e:Exception){currentCoroutineContext().ensureActive();auxiliaryNote=" · 辅助请求未完成，保留本地原稿"}
     }else auxiliaryNote=" · 本地模型未完成或世界已变化，未发送辅助请求"
    }
    currentCoroutineContext().ensureActive()
    lock.withLock {
     if(token!=chatEpoch||mutable.value.slot!=slot)return@withLock
     val current=mutable.value.world?:return@withLock
     val currentPerson=current.people.find {it.id==p.id}?:return@withLock
     if(!currentPerson.alive){chatMutable.value=chatMutable.value.copy(partial="",note="对方已故，未完成的回复已停止，旧记录仍可查看。");return@withLock}
     val reply=enhanced?.takeIf {current.revision==w.revision&&DialogueEngine.sanitize(current,currentPerson,it.text)==it.text}?:localReply
     if(enhanced!=null&&reply==localReply)auxiliaryNote=" · 世界已变化，保留本地原稿"
     val safe=DialogueEngine.sanitize(current,currentPerson,reply.text)?:DialogueEngine.fallback(current,currentPerson,text)
     if(safe!=reply.text)fallbackReason="模型回复未通过当前身份与内容校验"
     val record=DialogueRecord(p.id,"assistant",safe,current.day,if(safe==reply.text)reply.source else "template")
     store.appendDialogue(slot,record);chatMutable.value=chatMutable.value.copy(records=(chatMutable.value.records+record).takeLast(100),partial="",note=when(record.source){"model"->"本地模型回复 · 关系已按规则结算；政策须拟旨确认$auxiliaryNote";"auxiliary"->"本地原稿＋API润色 · 关系已按规则结算；政策须拟旨确认";else->"规则模板回复 · $fallbackReason$auxiliaryNote"})
    }
   }catch(e:CancellationException){}catch(e:Exception){if(token==chatEpoch)chatMutable.value=chatMutable.value.copy(note=e.message?:"对话未完成",partial="")}
   finally {if(token==chatEpoch)chatMutable.value=chatMutable.value.copy(working=false)}
  }
 }
 fun cancelAi() {generationEpoch.incrementAndGet();chatEpoch++;models.cancel();generation?.cancel();chatJob?.cancel();chatMutable.value=chatMutable.value.copy(working=false,partial="");mutable.update {currentUi->currentUi.copy(generating=false)}}
 private fun viewTask(block:suspend ()->Unit){
  val slot=mutable.value.slot
  viewModelScope.launch(Dispatchers.IO){
    lock.withLock {
     if(mutable.value.slot!=slot)return@withLock
     try{block()}catch(e:CancellationException){throw e}
     catch(e:Exception){withContext(Dispatchers.Main.immediate){if(mutable.value.slot==slot)message(e.message?:"人物档案无法打开")}}
    }
   }
 }
 private fun task(block:suspend ()->Unit) {
  if(mutable.value.busy) return
  mutable.update { currentUi -> currentUi.copy(busy=true) }
  viewModelScope.launch(Dispatchers.IO) { lock.withLock { try { block() } catch(e:Exception) { message(e.message?:"操作失败") } finally { mutable.update { currentUi -> currentUi.copy(busy=false) } } } }
 }
 override fun onCleared() { models.close();store.close() }
}
