package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalContact(val id:Int,val person:Int,val name:String,val profession:String,val affinity:Int=20,val lastYear:Int)
@Serializable data class GlobalEncounter(val person:Int,val city:String,val kind:String,val year:Int)
@Serializable data class GlobalSocialState(val contacts:List<GlobalContact> = emptyList(),val nextId:Int=1,val encounter:GlobalEncounter?=null,val visitedYear:Int?=null,val visitedPerson:Int?=null,val autoIntroducedYear:Int?=null)
object GlobalSocialEngine {
 val professions=listOf("学者","商旅","乡民","工匠")
 val encounters=listOf("学者论道","商旅求助","乡民诉苦","工匠献艺")
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 private fun actor(c:GlobalCampaign):GlobalPerson{
  val p=c.actor?:error("尚未建立人物")
  require(p.alive&&!p.retired){"当前生涯已经结束"}
  return p
 }
 private fun action(c:GlobalCampaign):GlobalPerson=actor(c).also{require(it.yearlyActions<3){"本年人物行动已用完"}}
 private fun domestic(atlas:GlobalAtlas,c:GlobalCampaign,city:String)=atlas.cities.firstOrNull{it.id==city}?.regionId?.let{GlobalCampaignEngine.owners(atlas,c)[it]}==c.home
 fun meet(c:GlobalCampaign,name:String,profession:String):GlobalCampaign{
  val p=action(c);val s=c.social
  require(GlobalLifeEngine.nameValid(name)&&name!=p.name&&profession in professions&&p.wealth>=2){"姓名、职业或私产无效"}
  require(s.contacts.size<512&&s.contacts.count{it.person==p.id}<20&&s.contacts.none{it.person==p.id&&it.name==name}&&s.nextId<Int.MAX_VALUE){"关系人数已满或姓名重复"}
  val contact=GlobalContact(s.nextId,p.id,name,profession,lastYear=c.year)
  return note(c.copy(actor=p.copy(wealth=p.wealth-2,yearlyActions=p.yearlyActions+1),social=s.copy(contacts=s.contacts+contact,nextId=s.nextId+1)),"【交游】${p.name}结识$name。")
 }
 /** A bounded, deterministic NPC encounter. No player funds or actions are consumed. */
 fun advanceEncounters(c:GlobalCampaign):GlobalCampaign{
  if(!c.autonomousWorld||c.month !in listOf(1,6))return c
  val p=c.actor?.takeIf{it.alive&&!it.retired}?:return c
  val s=c.social
  if(s.autoIntroducedYear==c.year||s.contacts.size>=512||s.contacts.count{it.person==p.id}>=20||s.nextId==Int.MAX_VALUE)return c
  val seed=c.seed xor c.year.toLong()*104729L xor p.id.toLong()*7919L xor s.nextId.toLong()*8191L
  val used=s.contacts.filter{it.person==p.id}.map{it.name}.toSet()+p.name
  val name=(0..31).asSequence().map{GlobalAppointments.name(seed+it*65537L)}.firstOrNull{it !in used}?:return c
  val profession=professions[Random(seed).nextInt(professions.size)]
  val contact=GlobalContact(s.nextId,p.id,name,profession,affinity=10,lastYear=c.year)
  return note(c.copy(social=s.copy(contacts=s.contacts+contact,nextId=s.nextId+1,autoIntroducedYear=c.year)),"【交游】${p.name}偶遇${profession}${name}，已加入人物关系。")
 }
 fun converse(c:GlobalCampaign,id:Int):GlobalCampaign{
  val p=action(c);val s=c.social
  val k=s.contacts.firstOrNull{it.id==id&&it.person==p.id}?:error("不是当前人物的关系")
  require(k.lastYear<c.year&&p.wealth>=2&&k.affinity<100){"每位友人每年限交流一次，需要2私产"}
  val affinity=(k.affinity+8).coerceAtMost(100)
  val next=when(k.profession){
   "学者","工匠"->p.copy(ability=(p.ability+if(affinity>=60)3 else 1).coerceAtMost(100))
   else->p.copy(reputation=(p.reputation+if(affinity>=60)3 else 1).coerceAtMost(100))
  }
  return note(c.copy(actor=next.copy(wealth=p.wealth-2,yearlyActions=p.yearlyActions+1),social=s.copy(contacts=s.contacts.map{if(it.id==id)it.copy(affinity=affinity,lastYear=c.year)else it})),"【交游】与${k.name}交流，关系提升。")
 }
 fun visit(atlas:GlobalAtlas,c:GlobalCampaign,city:String):GlobalCampaign{
  val p=action(c);val s=c.social
  require(domestic(atlas,c,city)&&p.wealth>=3&&s.encounter==null&&(s.visitedYear!=c.year||s.visitedPerson!=p.id)){"须为本国城市；每人每年限一次，需3私产"}
  // Both kinds of visit share the civic visit limit when civic mode is enabled.
  require(c.civic?.lastVisitYear!=c.year){"本年已经巡游"}
  val kind=encounters[Random(c.seed xor c.year.toLong()*8191L xor p.id.toLong() xor city.hashCode().toLong()).nextInt(encounters.size)]
  return note(c.copy(actor=p.copy(wealth=p.wealth-3,yearlyActions=p.yearlyActions+1),social=s.copy(encounter=GlobalEncounter(p.id,city,kind,c.year),visitedYear=c.year,visitedPerson=p.id),civic=c.civic?.copy(lastVisitYear=c.year)),"【微服出游】出现$kind；这不是官员违法证据。")
 }
 fun respond(atlas:GlobalAtlas,c:GlobalCampaign,help:Boolean):GlobalCampaign{
  val p=actor(c);val e=c.social.encounter?:error("没有待处理的相遇")
  require(e.person==p.id&&e.year==c.year){"事件不属于当前人物或已经过期"}
  val cleared=c.copy(social=c.social.copy(encounter=null))
  if(!domestic(atlas,c,e.city))return note(cleared,"【出游】城市归属变化，相遇结束。")
  if(!help)return note(cleared,"【出游】选择告别，未改变人物属性。")
  require(p.wealth>=4){"个人资金不足"}
  val next=when(e.kind){
   "学者论道","工匠献艺"->p.copy(ability=(p.ability+3).coerceAtMost(100))
   else->p.copy(reputation=(p.reputation+3).coerceAtMost(100))
  }
  return note(cleared.copy(actor=next.copy(wealth=p.wealth-4)),"【出游】完成${e.kind}，支出4私产。")
 }
 fun advance(c:GlobalCampaign):GlobalCampaign{
  val s=c.social
  val contacts=s.contacts.map{if(c.year-it.lastYear>3)it.copy(affinity=(it.affinity-1).coerceAtLeast(0))else it}
  return c.copy(social=s.copy(contacts=contacts,encounter=null))
 }
 fun clearEncounter(c:GlobalCampaign)=c.copy(social=c.social.copy(encounter=null))
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val s=c.social;val persons=(c.lifeRecords.map{it.id}+listOfNotNull(c.actor?.id)).toSet()
  require(s.autoIntroducedYear==null||s.autoIntroducedYear in -5000..c.year)
  require(s.nextId>0&&s.contacts.size<=512&&s.contacts.map{it.id}.distinct().size==s.contacts.size)
  require(s.contacts.all{it.id in 1 until s.nextId&&it.person in persons&&GlobalLifeEngine.nameValid(it.name)&&it.profession in professions&&it.affinity in 0..100&&it.lastYear<=c.year})
  require(s.contacts.groupingBy{it.person}.eachCount().values.all{it<=20})
  require(s.contacts.map{it.person to it.name}.distinct().size==s.contacts.size)
  require((s.visitedYear==null)==(s.visitedPerson==null))
  require(s.visitedYear==null||s.visitedYear<=c.year&&s.visitedPerson in persons)
  s.encounter?.let{e->require(e.person==c.actor?.id&&c.actor?.alive==true&&c.actor.retired==false&&e.kind in encounters&&e.year==c.year&&e.year==s.visitedYear&&e.person==s.visitedPerson&&atlas.cities.any{it.id==e.city})}
 }
}
