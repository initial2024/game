package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalChild(val id:Int,val parent:Int,val name:String,val birthYear:Int,val education:Int=25,val inherited:Boolean=false,val career:String?=null,val savings:Long=0)
@Serializable data class GlobalMarriage(val person:Int,val spouse:String,val year:Int)
object GlobalFamilyEngine {
 private fun active(c:GlobalCampaign):GlobalPerson {
  val p=c.actor?:error("尚未建立人物")
  require(p.alive&&!p.retired&&p.yearlyActions<3){"人物当前不可行动"}
  return p
 }
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 fun marry(c:GlobalCampaign,name:String):GlobalCampaign{
  val p=active(c);require(GlobalLifeEngine.nameValid(name)&&name!=p.name)
  require(c.marriages.none{it.person==p.id}&&c.marriages.size<256){"当前人物已有配偶或家谱已满"}
  require(p.wealth>=5){"个人资金不足"}
  return note(c.copy(actor=p.copy(wealth=p.wealth-5,yearlyActions=p.yearlyActions+1),marriages=c.marriages+GlobalMarriage(p.id,name,c.year)),"【家族】${p.name}与虚构人物$name 成婚。")
 }
 fun addChild(c:GlobalCampaign,name:String):GlobalCampaign{
  val p=active(c);require(GlobalLifeEngine.nameValid(name)&&name!=p.name)
  require(c.marriages.any{it.person==p.id&&it.year<c.year}){"需要已建立至少一年的家庭"}
  require(p.age in 18..65&&p.wealth>=10){"家庭条件不足"}
  require(c.children.size<512&&c.children.count{it.parent==p.id}<6&&c.children.none{it.parent==p.id&&it.birthYear==c.year}){"每年最多登记一名子嗣，每个家庭最多六名"}
  val id=(c.children.maxOfOrNull{it.id}?:0)+1
  return note(c.copy(actor=p.copy(wealth=p.wealth-10,yearlyActions=p.yearlyActions+1),children=c.children+GlobalChild(id,p.id,name,c.year)),"【家族】${p.name}家庭迎来子嗣$name。")
 }
 fun educate(c:GlobalCampaign,id:Int):GlobalCampaign{
  val p=active(c);val child=c.children.firstOrNull{it.id==id}?:error("子嗣不存在")
  require(child.parent==p.id&&!child.inherited&&c.year-child.birthYear in 6..17&&child.education<100&&p.wealth>=5){"须为本家庭学龄子嗣，且有个人资金"}
  return c.copy(actor=p.copy(wealth=p.wealth-5,yearlyActions=p.yearlyActions+1),children=c.children.map{if(it.id==id)it.copy(education=(it.education+8+(c.countries.getValue(c.home).technology["教育"]?:0)).coerceAtMost(100))else it})
 }
 val careers=listOf("学者","商人","工匠","乡民")
 fun setAutonomy(c:GlobalCampaign,enabled:Boolean):GlobalCampaign{
  val p=c.actor?:error("没有人物")
  require(p.alive&&!p.retired&&c.marriages.any{it.person==p.id}){"仅可设置当前家庭"}
  return c.copy(autonomousFamilies=if(enabled)c.autonomousFamilies+p.id else c.autonomousFamilies-p.id)
 }
 fun nominate(c:GlobalCampaign,id:Int?):GlobalCampaign{
  val p=c.actor?:error("没有人物")
  require(p.alive&&!p.retired){"生涯已经结束"}
  require(id==null||c.children.any{it.id==id&&it.parent==p.id&&!it.inherited&&c.year-it.birthYear<=65}){"继承人必须属于本家庭"}
  return c.copy(nominatedHeirs=if(id==null)c.nominatedHeirs-p.id else c.nominatedHeirs+(p.id to id))
 }
 fun advance(c:GlobalCampaign):GlobalCampaign{
  if(c.autonomousFamilies.isEmpty())return c
  val kids=c.children.map{child->
   val age=c.year-child.birthYear
   if(child.parent !in c.autonomousFamilies||child.inherited||age !in 6..65)child
   else if(age<18)child.copy(education=(child.education+1).coerceAtMost(100))
   else{
    val career=child.career?:when{
     child.education>=65->"学者"
     child.education>=40->"工匠"
     else->careers[Random(c.seed xor child.id.toLong()*104729L).nextInt(careers.size)]
    }
    child.copy(career=career,savings=(child.savings+2+child.education/20).coerceAtMost(1000000L))
   }
  }
  return c.copy(children=kids)
 }
 fun eligible(c:GlobalCampaign):List<GlobalChild>{
  val p=c.actor?:return emptyList()
  if(p.alive&&!p.retired)return emptyList()
  return c.children.filter{it.parent==p.id&&!it.inherited&&c.year-it.birthYear in 18..65}
 }
 fun inherit(c:GlobalCampaign,id:Int):GlobalCampaign{
  val p=c.actor?:error("没有上一代人物")
  val child=eligible(c).firstOrNull{it.id==id}?:error("子嗣尚未成年、超过年龄上限或已经承继")
  val role=if(p.role=="君主"&&c.era in listOf("古代","中世纪","架空"))"君主"else if(p.role=="皇族")"皇族"else"平民"
  val next=GlobalLifeEngine.newPerson(c,child.name,role,c.year-child.birthYear)
  val nominated=c.nominatedHeirs[p.id]
  val disputed=role=="君主"&&nominated!=null&&nominated!=id&&eligible(c).any{it.id==nominated}
  val country=next.countries.getValue(c.home)
  val states=if(disputed)next.countries+(c.home to country.copy(stability=(country.stability-3).coerceAtLeast(0)))else next.countries
  val result=next.copy(actor=next.actor!!.copy(ability=child.education,wealth=(p.wealth+child.savings).coerceAtMost(1000000L)),children=c.children.map{if(it.id==id)it.copy(inherited=true)else it},countries=states)
  return note(GlobalReignEngine.inherit(c,result),"【家族】${child.name}承接个人财产与生涯；国家国库不属于个人遗产。"+if(disputed)"另选已成年指定继承人之外的人物，稳定下降3。"else"")
 }
 fun verify(c:GlobalCampaign){
  val people=(c.lifeRecords.map{it.id}+listOfNotNull(c.actor?.id)).toSet()
  require(c.marriages.size<=256&&c.marriages.map{it.person}.distinct().size==c.marriages.size)
  require(c.marriages.all{it.person in people&&GlobalLifeEngine.nameValid(it.spouse)&&it.year<=c.year})
  require(c.children.size<=512&&c.children.map{it.id}.distinct().size==c.children.size)
  require(c.children.all{child->child.id>0&&child.parent in people&&GlobalLifeEngine.nameValid(child.name)&&child.birthYear<=c.year&&child.education in 25..100&&child.savings in 0..1000000L&&(child.career==null||child.career in careers)&&c.marriages.any{it.person==child.parent&&it.year<child.birthYear}})
  require(c.children.groupingBy{it.parent}.eachCount().values.all{it<=6})
  require(c.children.filter{it.inherited}.groupingBy{it.parent}.eachCount().values.all{it==1})
  require(c.autonomousFamilies.all{parent->parent in people&&c.marriages.any{it.person==parent}})
  require(c.nominatedHeirs.all{(parent,id)->parent in people&&c.children.any{it.id==id&&it.parent==parent}})
 }
}
