package cn.chronicle.core

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable data class GlobalWorldEvent(val country:String,val year:Int,val kind:String,val treasuryDelta:Long,val stabilityDelta:Int,val prosperityDelta:Int)
object GlobalWorldEvents{
 val kinds=listOf("丰收","歉收","工艺兴盛","地方动荡")
 internal fun advance(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  if(!c.historicalEvents)return c
  val active=GlobalCampaignEngine.owners(atlas,c).values.toSet().filter{it !in c.fallenStates}.sorted()
  if(active.isEmpty())return c
  val rng=Random(c.seed xor c.year.toLong()*15485863L)
  val states=c.countries.toMutableMap();val records=mutableListOf<GlobalWorldEvent>()
  for(id in active.shuffled(rng).take(8)){
   if(records.size>=2)break
   if(rng.nextInt(100)>=25)continue
   val n=states.getValue(id)
   val kind=kinds[rng.nextInt(kinds.size)]
   val (money,stability,prosperity)=when(kind){
    "丰收"->Triple(20L,2,2)
    "歉收"->Triple(-15L,-3,-2)
    "工艺兴盛"->Triple(12L,1,3)
    else->Triple(-10L,-5,-1)
   }
   val next=n.copy(treasury=(n.treasury+money).coerceIn(0,100000000000L),stability=(n.stability+stability).coerceIn(0,100),prosperity=(n.prosperity+prosperity).coerceIn(0,100))
   states[id]=next;records.add(GlobalWorldEvent(id,c.year,kind,next.treasury-n.treasury,next.stability-n.stability,next.prosperity-n.prosperity))
  }
  if(records.isEmpty())return c
  return c.copy(countries=states.toMap(),worldEvents=(c.worldEvents+records).takeLast(64),notes=(c.notes+records.map{"【史事】${states.getValue(it.country).name}：${it.kind}。"}).takeLast(32))
 }
 fun verify(c:GlobalCampaign){
  require(c.worldEvents.size<=64&&c.worldEvents.all{it.country in c.countries&&it.year in -5000..c.year&&it.kind in kinds&&it.treasuryDelta in -15..20&&it.stabilityDelta in -5..2&&it.prosperityDelta in -2..3})
  require(c.worldEvents.zipWithNext().all{(a,b)->a.year<=b.year})
  require(c.worldEvents.groupingBy{it.year}.eachCount().values.all{it<=2})
 }
}
