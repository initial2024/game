package cn.chronicle.core

object GlobalTradeEngine {
 const val fee=20L
 private fun note(c:GlobalCampaign,s:String)=c.copy(notes=(c.notes+s).takeLast(32))
 private fun conflict(c:GlobalCampaign,target:String)=c.wars.any{(it.attacker==c.home&&it.defender==target)||(it.attacker==target&&it.defender==c.home)}||c.seaConflict?.let{(it.attacker==c.home&&it.defender==target)||(it.attacker==target&&it.defender==c.home)}==true
 fun problem(c:GlobalCampaign,target:String):String?=when{
  target==c.home||target !in c.countries||target in c.fallenStates->"请选择存续外国"
  target in c.tradePartners->"已有贸易协议"
  c.tradePartners.size>=20->"贸易协议已达上限"
  (c.diplomacy[target]?:50)<60->"外交关系须达到60"
  conflict(c,target)->"双方存在战事"
  c.countries.getValue(c.home).treasury<fee->"国库不足"
  else->null
 }
 fun open(c:GlobalCampaign,target:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c);val error=problem(c,target);require(error==null){error.orEmpty()}
  val n=c.countries.getValue(c.home)
  return note(c.copy(tradePartners=c.tradePartners+target,countries=c.countries+(c.home to n.copy(treasury=n.treasury-fee))),"【贸易】签订双边贸易协议，支出$fee。")
 }
 fun close(c:GlobalCampaign,target:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c);require(target in c.tradePartners)
  return note(c.copy(tradePartners=c.tradePartners-target),"【贸易】终止贸易协议。")
 }
 fun active(c:GlobalCampaign,target:String)=target !in c.fallenStates&&target in c.tradePartners&&(c.diplomacy[target]?:50)>=60&&!conflict(c,target)
 internal fun settle(c:GlobalCampaign,blockedPairs:Set<Pair<String,String>> = emptySet()):GlobalCampaign{
  if(c.tradePartners.isEmpty())return c
  val states=c.countries.toMutableMap();var total=0L
  for(target in c.tradePartners.sorted())if(active(c,target)&&GlobalNpcEngine.pair(c.home,target) !in blockedPairs){
   val home=states.getValue(c.home);val partner=states.getValue(target)
   val revenue=2L+minOf(home.prosperity,partner.prosperity)/10
   states[c.home]=home.copy(treasury=(home.treasury+revenue).coerceAtMost(100000000000L))
   states[target]=partner.copy(treasury=(partner.treasury+revenue).coerceAtMost(100000000000L));total+=revenue
  }
  return note(c.copy(countries=states),"【贸易】年度本国贸易收益 $total（敌对或战争中的协议暂停）。")
 }
 fun verify(c:GlobalCampaign){require(c.tradePartners.size<=20&&c.tradePartners.all{it!=c.home&&it in c.countries})}
}
