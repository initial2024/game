package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalRestorationPledge(val donor:String,val beneficiary:String,val untilYear:Int)
object GlobalRestorationAid{
 const val amount=30L
 private const val maxPledges=64
 fun problem(c:GlobalCampaign,donor:String,beneficiary:String):String?=when{
  !c.stateSuccession||c.year>=9999->"未启用国家兴衰或达到年份上限"
  donor !in c.countries||donor in c.fallenStates||beneficiary !in c.fallenStates||donor==beneficiary->"须由存续国家援助亡国"
  donor==c.home&&!GlobalLifeEngine.canGovern(c)->"当前无统治权"
  c.restorationPledges.any{it.donor==donor&&it.beneficiary==beneficiary}->"已有承诺"
  c.restorationPledges.size>=maxPledges||c.restorationPledges.count{it.beneficiary==beneficiary}>=4||c.restorationPledges.count{it.donor==donor}>=3->"援助承诺达到上限"
  c.countries.getValue(donor).treasury<amount->"国库不足"
  else->null
 }
 fun pledge(c:GlobalCampaign,beneficiary:String)=pledgeFor(c,c.home,beneficiary)
 private fun pledgeFor(c:GlobalCampaign,donor:String,beneficiary:String):GlobalCampaign{
  val reason=problem(c,donor,beneficiary);require(reason==null){reason.orEmpty()}
  return c.copy(restorationPledges=c.restorationPledges+GlobalRestorationPledge(donor,beneficiary,minOf(9999,c.year+3)),notes=(c.notes+"【外交】${c.countries.getValue(donor).name}承诺支持${c.countries.getValue(beneficiary).name}复国。").takeLast(32))
 }
 fun cancel(c:GlobalCampaign,beneficiary:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c);require(c.restorationPledges.any{it.donor==c.home&&it.beneficiary==beneficiary})
  return c.copy(restorationPledges=c.restorationPledges.filterNot{it.donor==c.home&&it.beneficiary==beneficiary})
 }
 internal fun expire(c:GlobalCampaign)=c.copy(restorationPledges=c.restorationPledges.filter{it.untilYear>c.year&&it.donor !in c.fallenStates&&it.beneficiary in c.fallenStates})
 internal fun eligibleDonors(c:GlobalCampaign,beneficiary:String,sponsor:String)=c.restorationPledges.filter{it.beneficiary==beneficiary&&it.donor!=sponsor&&it.donor !in c.fallenStates&&it.untilYear>c.year&&c.countries.getValue(it.donor).treasury>=amount}.sortedBy{it.donor}
 internal fun fulfill(c:GlobalCampaign,beneficiary:String,sponsor:String):GlobalCampaign{
  val states=c.countries.toMutableMap();var total=0L
  for(p in eligibleDonors(c,beneficiary,sponsor)){
   val donor=states.getValue(p.donor);val recipient=states.getValue(beneficiary)
   if(recipient.treasury>100000000000L-amount)continue
   states[p.donor]=donor.copy(treasury=donor.treasury-amount)
   states[beneficiary]=recipient.copy(treasury=recipient.treasury+amount);total+=amount
  }
  val next=c.copy(countries=states.toMap(),restorationPledges=c.restorationPledges.filterNot{it.beneficiary==beneficiary})
  return if(total==0L)next else next.copy(notes=(next.notes+"【外交】第三方复国援助兑现$total。").takeLast(32))
 }
 internal fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.autonomousWorld||!c.stateSuccession||c.fallenStates.isEmpty()||c.year>=9999)return c
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val held=atlas.regions.mapNotNull{r->GlobalStateSuccession.restorationTarget(atlas,c,r.id)?.let{it to r}}.groupBy({it.first},{it.second})
  var x=c;var count=0
  for(donor in c.countries.keys.sorted()){
   if(count>=3)break
   val n=x.countries.getValue(donor)
   if(donor==x.home||donor in x.fallenStates||n.treasury<200||n.stability<60||donor !in owners.values)continue
   val target=x.fallenStates.sorted().firstOrNull{id->GlobalNpcEngine.relation(x,donor,id)>=50&&held[id].orEmpty().any{r->owners[r.id]!=donor&&owners[r.id]!=x.home}&&problem(x,donor,id)==null}?:continue
   val rng=Random(x.seed xor x.year.toLong()*104729L xor donor.hashCode().toLong())
   if(rng.nextInt(100)>=20)continue
   x=pledgeFor(x,donor,target);count++
  }
  return x
 }
 fun verify(c:GlobalCampaign){
  val p=c.restorationPledges
  require(p.size<=maxPledges&&p.map{it.donor to it.beneficiary}.distinct().size==p.size)
  require(p.groupingBy{it.donor}.eachCount().values.all{it<=3}&&p.groupingBy{it.beneficiary}.eachCount().values.all{it<=4})
  require(p.all{it.donor in c.countries&&it.donor !in c.fallenStates&&it.beneficiary in c.fallenStates&&it.donor!=it.beneficiary&&it.untilYear>c.year&&it.untilYear<=9999})
 }
}
