package cn.chronicle.core

import kotlinx.serialization.Serializable
import java.security.MessageDigest

@Serializable data class GlobalChatTurn(val year:Int,val question:String,val reply:String,val source:String)
data class GlobalRoleCard(val country:String,val role:String,val facts:String,val name:String="",val thread:String="",val history:List<GlobalChatTurn> = emptyList(),val site:String?=null)
object GlobalDialogue {
 val roles=listOf("史官","财政官","外交官","地方官")
 fun card(c:GlobalCampaign,country:String,role:String,site:String?=null):GlobalRoleCard{
  val n=c.countries[country]?:error("国家不存在")
  require(role in roles)
  val facts=when(role){
   "史官"->if(country==c.home)c.notes.takeLast(3).joinToString("；").take(220)else"该国本年度人口${n.population}，稳定${n.stability}，繁荣${n.prosperity}。"
   "财政官"->if(country==c.home)"国库${n.treasury}，税率${n.tax}%，繁荣${n.prosperity}。"else"仅知公开模拟繁荣指数${n.prosperity}，不披露国库。"
   "外交官"->"与玩家所属国家关系："+if(country==c.home)"本国"else(c.diplomacy[country]?:50).toString()
   else->"本国模拟人口${n.population}，稳定${n.stability}。"
  }
  val localSite=site?.takeIf{role=="地方官"}
  val official=localSite?.let{c.appointees[it]}?.takeIf{it.owner==country}
  val identity=listOf(country,role,localSite.orEmpty(),official?.generation?.toString().orEmpty(),official?.appointedYear?.toString().orEmpty(),official?.name.orEmpty())
  val seed=c.seed xor identity.fold(0L){acc,v->acc*1000003L+v.hashCode()}
  val name=official?.name?:GlobalAppointments.name(seed)
  val key=MessageDigest.getInstance("SHA-256").digest((listOf(c.actor?.id?.toString()?:"0")+identity).joinToString(""){v->"${v.length}:$v"}.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
  val political=n.identity?.let{"；政体${it.institution}，思想${it.thought}，经济${it.economicFocus}"}?:""
  val localFacts=if(official==null)""else"；能力${official.ability}，忠诚${official.loyalty}"
  return GlobalRoleCard(country,role,"架空${c.era}，${c.year}年；${n.name.take(60)}的虚构$role，姓名$name；$facts$localFacts$political",name,key,c.conversations[key].orEmpty(),localSite)
 }
 fun append(c:GlobalCampaign,card:GlobalRoleCard,question:String,reply:String,source:String):GlobalCampaign{
  val current=GlobalDialogue.card(c,card.country,card.role,card.site)
  require(current.thread==card.thread&&current.history==card.history){"对话身份或历史已变化"}
  val q=clean(question,180);val a=clean(reply,600)
  require(q.isNotBlank()&&a.isNotBlank()&&source in listOf("本地AI","规则回退"))
  val threads=c.conversations.toMutableMap()
  val turns=(threads.remove(card.thread).orEmpty()+GlobalChatTurn(c.year,q,a,source)).takeLast(8)
  while(threads.size>=32)threads.remove(threads.keys.first())
  threads[card.thread]=turns
  return c.copy(conversations=threads.toMap())
 }
 fun verify(c:GlobalCampaign){
  require(c.conversations.size<=32&&c.conversations.keys.all{it.matches(Regex("[a-f0-9]{64}"))})
  require(c.conversations.values.all{turns->turns.size in 1..8&&turns.zipWithNext().all{(a,b)->a.year<=b.year}&&turns.all{it.year in -5000..c.year&&it.question.isNotBlank()&&it.question==clean(it.question,180)&&it.reply.isNotBlank()&&it.reply==clean(it.reply,600)&&it.source in listOf("本地AI","规则回退")}})
 }
 fun fallback(card:GlobalRoleCard)="据当前模拟记录：${card.facts}。其他情况尚无确切记载。"
 fun clean(text:String,limit:Int)=text.filter{!it.isISOControl()||it=='\n'}.replace("<|","").replace("|>","").take(limit).trim()
}
