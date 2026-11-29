package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalTruce(val first:String,val second:String,val untilYear:Int,val mediator:String?=null)
object GlobalPeaceEngine {
 const val fee=40L
 private fun between(a:String,b:String,x:String,y:String)=a==x&&b==y||a==y&&b==x
 fun active(c:GlobalCampaign,a:String,b:String)=c.truces.any{between(a,b,it.first,it.second)&&c.year<it.untilYear}
 fun problem(c:GlobalCampaign,target:String):String?=problemFor(c,c.home,target)
 internal fun problemFor(c:GlobalCampaign,payer:String,target:String):String?=when{
  payer==c.home&&!GlobalLifeEngine.canGovern(c)->"当前人物无权议和"
  target==payer||target !in c.countries||payer !in c.countries||target in c.fallenStates||payer in c.fallenStates->"请选择存续交战国家"
  c.year>=9999->"达到年份上限"
  c.wars.none{between(payer,target,it.attacker,it.defender)}&&c.seaConflict?.let{between(payer,target,it.attacker,it.defender)}!=true->"双方没有待结算战事"
  c.countries.getValue(payer).treasury<fee->"国库不足"
  c.countries.getValue(target).treasury>100000000000L-fee->"对方国库已达上限"
  c.truces.size>=64->"停战协议达到上限"
  else->null
 }
 fun negotiate(c:GlobalCampaign,target:String):GlobalCampaign=negotiateFor(c,c.home,target)
 internal fun negotiateFor(c:GlobalCampaign,payer:String,target:String,mediator:String?=null):GlobalCampaign{
  val error=problemFor(c,payer,target);require(error==null){error.orEmpty()}
  require(mediator==null||mediator!=payer&&mediator!=target&&mediator in c.countries&&mediator !in c.fallenStates)
  val fronts=c.wars.filter{between(payer,target,it.attacker,it.defender)}
  val naval=c.seaConflict?.takeIf{between(payer,target,it.attacker,it.defender)}
  val home=c.countries.getValue(payer);val other=c.countries.getValue(target)
  val truce=GlobalTruce(minOf(payer,target),maxOf(payer,target),minOf(9999,c.year+2),mediator)
  val history=fronts.map{GlobalWarRecord(it.attacker,it.defender,it.target,c.year,"议和停战 · 领地不变，动员费不退")}
  return GlobalConflictYear.remember(c).copy(wars=c.wars-fronts.toSet(),seaConflict=if(naval!=null)null else c.seaConflict,seaAccess=c.seaAccess?.takeUnless{payer==c.home&&it.defender==target||target==c.home&&it.defender==payer},warHistory=(c.warHistory+history).takeLast(128),truces=c.truces+truce,
   countries=c.countries+(payer to home.copy(treasury=home.treasury-fee))+(target to other.copy(treasury=(other.treasury+fee).coerceAtMost(100000000000L))),
   diplomacy=when{payer==c.home->c.diplomacy+(target to maxOf(30,c.diplomacy[target]?:50));target==c.home->c.diplomacy+(payer to maxOf(30,c.diplomacy[payer]?:50));else->c.diplomacy},notes=(c.notes+"【外交】${home.name}与${other.name}停战，支付$fee，至${truce.untilYear}年初到期；现有领土不变。"+(mediator?.let{"调停："+c.countries.getValue(it).name}?: "")).takeLast(32)).let{GlobalNpcEngine.recordPeace(it,payer,target)}
 }
 // Only NPC-versus-NPC conflicts. Never accept a treaty or spend funds on the player's behalf.
 internal fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.autonomousWorld||c.year>=9999||c.wars.isEmpty())return c
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val borders=GlobalBorderIndex(atlas)
  var x=c;var settled=0
  val pairs=c.wars.map{GlobalNpcEngine.pair(it.attacker,it.defender)}.distinct().sortedWith(compareBy<Pair<String,String>>{it.first}.thenBy{it.second})
  for((a,b) in pairs){
   if(settled>=2)break
   if(c.home in listOf(a,b))continue
   val fronts=x.wars.filter{between(a,b,it.attacker,it.defender)}
   if(fronts.isEmpty()||fronts.any{it.startedYear==c.year&&it.monthsRemaining==3})continue
   if(fronts.all{it.monthsRemaining==null}&&c.month!=11)continue
   val an=x.countries.getValue(a);val bn=x.countries.getValue(b)
   val payer=if(an.stability<bn.stability||an.stability==bn.stability&&an.treasury<=bn.treasury)a else b
   val target=if(payer==a)b else a
   if(problemFor(x,payer,target)!=null)continue
   val neighbors=(AtlasCountryFocus.neighbors(owners,a,borders)+AtlasCountryFocus.neighbors(owners,b,borders)).toSet()
   val mediator=neighbors.asSequence().filter{it!=a&&it!=b&&it!=c.home&&it !in x.fallenStates&&x.countries.getValue(it).stability>=60&&GlobalNpcEngine.relation(x,it,a)>=60&&GlobalNpcEngine.relation(x,it,b)>=60&&x.wars.none{w->w.attacker==it||w.defender==it}}.sorted().firstOrNull()
   val stressed=minOf(an.stability,bn.stability)<60||minOf(an.treasury,bn.treasury)<120
   if(!stressed&&mediator==null)continue
   val chance=(if(stressed)20 else 0)+(if(mediator!=null)25 else 0)
   val rng=Random(c.seed xor c.year.toLong()*32452843L xor c.month.toLong()*8191L xor a.hashCode().toLong() xor b.hashCode().toLong())
   if(rng.nextInt(100)>=chance)continue
   x=negotiateFor(x,payer,target,mediator);settled++
  }
  return x
 }
 internal fun expire(c:GlobalCampaign):GlobalCampaign{
  val remaining=c.truces.filter{it.untilYear>c.year}
  return if(remaining.size==c.truces.size)c else c.copy(truces=remaining,notes=(c.notes+"【外交】部分停战协议到期。").takeLast(32))
 }
 fun verify(c:GlobalCampaign){
  require(c.truces.size<=64&&c.truces.map{it.first to it.second}.distinct().size==c.truces.size)
  require(c.truces.all{it.first<it.second&&it.first in c.countries&&it.second in c.countries&&it.untilYear>c.year&&it.untilYear<=9999&&(it.mediator==null||it.mediator in c.countries&&it.mediator!=it.first&&it.mediator!=it.second)&&c.wars.none{w->between(it.first,it.second,w.attacker,w.defender)}&&c.seaConflict?.let{w->between(it.first,it.second,w.attacker,w.defender)}!=true})
 }
}
