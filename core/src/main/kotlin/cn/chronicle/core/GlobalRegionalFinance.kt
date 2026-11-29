package cn.chronicle.core

import kotlinx.serialization.Serializable

/** Separate territorial reserve; balances follow the controlled region, never counted in central treasury. */
@Serializable data class GlobalRegionalFund(val balance:Long=0,val lastYear:Int?=null,val retained:Long=0,val remitted:Long=0)
object GlobalRegionalFinance {
 const val limit=100000000000L
 data class Settlement(val centralIncome:Map<String,Long>,val funds:Map<String,GlobalRegionalFund>)
 fun balance(c:GlobalCampaign,region:String)=c.regionalFunds[region]?.balance?:0L
 fun totalByOwner(c:GlobalCampaign,owners:Map<String,String>):Map<String,Long>{
  val totals=mutableMapOf<String,Long>()
  for((region,fund) in c.regionalFunds){val id=owners[region]?:continue;totals[id]=(totals[id]?:0L)+fund.balance}
  return totals
 }
 /** Half of net resource income is reserved locally (rounded down); overflow returns to central revenue. */
 fun settle(c:GlobalCampaign,owners:Map<String,String>):Settlement{
  val funds=c.regionalFunds.mapValues{(_,f)->f.copy(lastYear=c.year,retained=0,remitted=0)}.toMutableMap()
  val central=mutableMapOf<String,Long>()
  val contested=c.annualContested+c.wars.map{it.target}
  for((region,level) in c.regionalDevelopment){
   val owner=owners[region]?:continue
   if(owner in c.fallenStates)continue
   val net=GlobalRegionalEconomy.net(GlobalRegionalEconomy.profile(c.seed,region),level,region in contested)
   val old=balance(c,region);val retained=minOf(net/2,limit-old);val remitted=net-retained
   funds[region]=GlobalRegionalFund(old+retained,c.year,retained,remitted)
   central[owner]=(central[owner]?:0L)+remitted
  }
  return Settlement(central,funds)
 }
 fun transferProblem(atlas:GlobalAtlas,c:GlobalCampaign,region:String,amount:Long,toLocal:Boolean):String?=when{
  !GlobalLifeEngine.canGovern(c)->"当前人物没有国家统治权"
  GlobalCampaignEngine.owners(atlas,c)[region]!=c.home->"仅可调整本国地方财政"
  region in c.annualContested||c.wars.any{it.target==region}->"战区暂不可拨款或上缴"
  amount !in 1..limit->"金额无效"
  toLocal&&c.countries.getValue(c.home).treasury<amount->"国家国库不足"
  toLocal&&balance(c,region)>limit-amount->"地方金库达到上限"
  !toLocal&&balance(c,region)<amount->"地方金库不足"
  !toLocal&&c.countries.getValue(c.home).treasury>limit-amount->"国家国库达到上限"
  else->null
 }
 fun transfer(atlas:GlobalAtlas,c:GlobalCampaign,region:String,amount:Long,toLocal:Boolean):GlobalCampaign{
  val error=transferProblem(atlas,c,region,amount,toLocal);require(error==null){error.orEmpty()}
  val n=c.countries.getValue(c.home);val fund=c.regionalFunds[region]?:GlobalRegionalFund()
  val delta=if(toLocal)amount else -amount
  return c.copy(countries=c.countries+(c.home to n.copy(treasury=n.treasury-delta)),regionalFunds=c.regionalFunds+(region to fund.copy(balance=fund.balance+delta)),notes=(c.notes+"【地方财政】${if(toLocal)"中央拨款"else"地方上缴"} $amount。").takeLast(32))
 }
 internal fun spend(c:GlobalCampaign,region:String,amount:Long):GlobalCampaign{
  require(amount in 0..balance(c,region))
  if(amount==0L)return c
  val f=c.regionalFunds.getValue(region)
  return c.copy(regionalFunds=c.regionalFunds+(region to f.copy(balance=f.balance-amount)))
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.regions.map{it.id}.toSet()
  require(c.regionalFunds.keys.all{it in ids})
  require(c.regionalFunds.values.all{it.balance in 0..limit&&it.retained in 0..35&&it.remitted in 0..35&&it.retained+it.remitted<=35&&(it.lastYear?.let{y->y in -5000 until c.year}?: (it.retained==0L&&it.remitted==0L))})
 }
}
