package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalChild(val id:Int,val parent:Int,val name:String,val birthYear:Int,val education:Int=25,val inherited:Boolean=false)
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
  return note(next.copy(actor=next.actor!!.copy(ability=child.education,wealth=p.wealth),children=c.children.map{if(it.id==id)it.copy(inherited=true)else it}),"【家族】${child.name}承接上一代个人财产与生涯；国家国库不属于个人遗产。")
 }
 fun verify(c:GlobalCampaign){
  val people=(c.lifeRecords.map{it.id}+listOfNotNull(c.actor?.id)).toSet()
  require(c.marriages.size<=256&&c.marriages.map{it.person}.distinct().size==c.marriages.size)
  require(c.marriages.all{it.person in people&&GlobalLifeEngine.nameValid(it.spouse)&&it.year<=c.year})
  require(c.children.size<=512&&c.children.map{it.id}.distinct().size==c.children.size)
  require(c.children.all{child->child.id>0&&child.parent in people&&GlobalLifeEngine.nameValid(child.name)&&child.birthYear<=c.year&&child.education in 25..100&&c.marriages.any{it.person==child.parent&&it.year<child.birthYear}})
  require(c.children.groupingBy{it.parent}.eachCount().values.all{it<=6})
  require(c.children.filter{it.inherited}.groupingBy{it.parent}.eachCount().values.all{it==1})
 }
}
