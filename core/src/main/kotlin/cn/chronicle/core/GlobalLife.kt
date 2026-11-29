package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalPerson(val id:Int,val name:String,val role:String,val startYear:Int,val age:Int,val ability:Int=35,val reputation:Int=0,val wealth:Long=30,val health:Int=100,val yearlyActions:Int=0,val achievements:Int=0,val initialStability:Int,val initialProsperity:Int,val initialTreasury:Long,val alive:Boolean=true,val retired:Boolean=false,val career:List<String> = emptyList())
@Serializable data class GlobalLifeRecord(val id:Int,val name:String,val role:String,val startYear:Int,val endYear:Int,val age:Int,val reason:String,val title:String,val facts:List<String>,val assisted:Boolean)
object GlobalLifeEngine {
 val roles=listOf("君主","皇族","官员","将领","商人","平民")
 val actions=listOf("学习","行善","经商","军学","政务","休养")
 fun nameValid(name:String)=name.isNotBlank()&&name.length<=32&&name.none{it.isISOControl()}
 fun canGovern(c:GlobalCampaign)=c.actor==null||(c.actor.alive&&!c.actor.retired&&c.actor.role=="君主")
 fun requireGovern(c:GlobalCampaign){require(canGovern(c)){"当前人物没有国家统治权；请使用个人行动。"}}
 fun newPerson(c:GlobalCampaign,name:String,role:String,age:Int):GlobalCampaign{
  require(c.actor==null||!c.actor.alive||c.actor.retired){"当前生涯尚未结束"}
  require(nameValid(name)&&role in roles&&age in 18..65){"人物名称、身份或年龄无效"}
  require(c.lifeRecords.size<256){"生涯档案已达上限"}
  val n=c.countries.getValue(c.home)
  val id=(c.lifeRecords.maxOfOrNull{it.id}?:0)+1
  return GlobalReignEngine.accession(c,c.copy(actor=GlobalPerson(id,name,role,c.year,age,initialStability=n.stability,initialProsperity=n.prosperity,initialTreasury=n.treasury)))
 }
 fun action(c:GlobalCampaign,kind:String):GlobalCampaign{
  val p=c.actor?:error("尚未建立人物")
  require(p.alive&&!p.retired&&p.yearlyActions<3){"人物已结束生涯或本年行动已用完"}
  require(kind in actions)
  val next=when(kind){
   "学习"->{require(p.wealth>=5){"个人资金不足"};p.copy(ability=(p.ability+6).coerceAtMost(100),wealth=p.wealth-5)}
   "行善"->{require(p.wealth>=4){"个人资金不足"};p.copy(reputation=(p.reputation+6).coerceAtMost(100),wealth=p.wealth-4)}
   "经商"->{require(p.role in listOf("商人","平民")){"该身份不能直接经商"};p.copy(wealth=(p.wealth+8+p.ability/4).coerceAtMost(1000000L),achievements=p.achievements+1)}
   "军学"->{require(p.role in listOf("将领","君主","皇族")){"该身份不能参与军学"};p.copy(ability=(p.ability+4).coerceAtMost(100),reputation=(p.reputation+3).coerceAtMost(100),achievements=p.achievements+1)}
   "政务"->{require(p.role in listOf("官员","君主","皇族")){"该身份不能直接参与政务"};p.copy(reputation=(p.reputation+4).coerceAtMost(100),achievements=p.achievements+1)}
   else->p.copy(health=(p.health+10).coerceAtMost(100))
  }
  return c.copy(actor=next.copy(yearlyActions=p.yearlyActions+1))
 }
 fun promotion(c:GlobalCampaign):String? {val p=c.actor?:return null;if(!p.alive||p.retired||p.yearlyActions>=3)return null;return when(p.role){"平民"->if(p.ability>=55&&p.reputation>=18)"官员"else if(p.wealth>=100)"商人"else null;"商人"->if(p.ability>=65&&p.reputation>=30)"官员"else null;"皇族"->if(p.ability>=60&&p.reputation>=20)"将领"else null;"官员"->if(p.ability>=80&&p.reputation>=45)"将领"else null;else->null}}
 fun promote(c:GlobalCampaign):GlobalCampaign {val p=c.actor?:error("尚未建立人物");val role=promotion(c)?:error("升迁条件未达成");return GlobalReignEngine.accession(c,c.copy(actor=p.copy(role=role,yearlyActions=p.yearlyActions+1,career=p.career+"${c.year}年：${p.role} → $role")))}
 fun power(c:GlobalCampaign,kind:String):GlobalCampaign{
  val p=c.actor?:error("没有人物")
  require(p.alive&&!p.retired&&GlobalCampaignEngine.perk(c,kind)){"需要在职人物及启用的爽文特权"}
  val next=when(kind){
   "PERSON_BOOST"->p.copy(ability=100,reputation=100,health=100)
   "PERSON_WEALTH"->p.copy(wealth=1000000L)
   else->error("未知人物特权")
  }
  return c.copy(actor=next,notes=(c.notes+"【爽文】人物属性或私产已强化，国家国库不变。").takeLast(32))
 }
 fun retire(c:GlobalCampaign):GlobalCampaign=close(c,"主动退隐",false)
 private fun close(c:GlobalCampaign,reason:String,death:Boolean):GlobalCampaign{
  val p=c.actor?:error("没有人物")
  require(p.alive&&!p.retired&&c.lifeRecords.size<256)
  val n=c.countries.getValue(c.home);val years=c.year-p.startYear
  val title=when{
   years<3->"史料不足"
   p.role=="君主"&&n.stability<=35&&n.stability-p.initialStability<=-15->"昏君"
   p.role=="君主"&&n.stability>=70&&n.prosperity-p.initialProsperity>=10->"明君"
   p.role=="君主"->"功过并存"
   p.role=="官员"&&p.reputation>=70&&p.achievements>=8->"贤臣"
   p.role=="将领"&&p.ability>=75&&p.achievements>=8->"名将候选（军学有成）"
   p.role=="商人"&&p.wealth>=400->"富商"
   p.reputation>=65->"乡里有名"
   else->"一生平实"
  }
  val facts=buildList{
   add("能力${p.ability} · 声望${p.reputation} · 个人财富${p.wealth} · 实际行动成果${p.achievements}")
   if(p.role=="君主")add("国家稳定 ${p.initialStability} → ${n.stability}；繁荣 ${p.initialProsperity} → ${n.prosperity}；国库 ${p.initialTreasury} → ${n.treasury}")
   if(p.career.isNotEmpty())add("身份历程："+p.career.joinToString("；"))
   add("仅为虚构游戏人物评价；国家变化不全部归因于个人。")
  }
  val record=GlobalLifeRecord(p.id,p.name,p.role,p.startYear,c.year,p.age,reason,title,facts,c.powerFantasy)
  return GlobalReignEngine.end(GlobalSocialEngine.clearEncounter(c.copy(actor=p.copy(alive=!death,retired=!death,health=if(death)0 else p.health),lifeRecords=c.lifeRecords+record)),p.id,reason)
 }
 fun advance(c:GlobalCampaign):GlobalCampaign{
  val p=c.actor?:return c
  if(!p.alive||p.retired)return c
  val ageless=GlobalCampaignEngine.perk(c,"LONG_LIFE")
  val age=if(ageless)p.age else p.age+1
  val rng=Random(c.seed xor c.year.toLong()*1597334677L xor p.id.toLong())
  val health=if(ageless)100 else (p.health-(if(age>=60)rng.nextInt(0,5)else rng.nextInt(0,2))).coerceAtLeast(0)
  val next=c.copy(actor=p.copy(age=age,health=health,yearlyActions=0))
  return if(!ageless&&(health==0||age>=100||(age>=75&&rng.nextInt(100)<age-70)))close(next,"寿终",true)else next
 }
 fun verify(c:GlobalCampaign){
  require(c.lifeRecords.size<=256&&c.lifeRecords.map{it.id}.distinct().size==c.lifeRecords.size)
  require(c.lifeRecords.all{it.id>0&&nameValid(it.name)&&it.role in roles&&it.startYear<=it.endYear&&it.endYear<=c.year&&it.age in 18..100&&it.facts.size<=8})
  c.actor?.let{p->
   require(p.id>0&&nameValid(p.name)&&p.role in roles&&p.startYear<=c.year&&p.age in 18..100&&p.ability in 0..100&&p.reputation in 0..100&&p.wealth in 0..1000000L&&p.health in 0..100&&p.yearlyActions in 0..3&&p.achievements>=0&&p.initialStability in 0..100&&p.initialProsperity in 0..100&&p.initialTreasury in 0..100000000000L)
   require(p.career.size<=6&&p.career.all{it.length<=80})
   require(c.lifeRecords.any{it.id==p.id}==(!p.alive||p.retired))
   require(!p.alive||p.health>0)
  }
 }
}
