package cn.chronicle.core

import kotlin.random.Random

data class GlobalResourceProfile(val kind:String,val potential:Int)
object GlobalRegionalEconomy {
 data class LocalEstimate(val population:Long,val cities:Int)
 /** Deterministic proportional display estimate, not a separate fiscal balance. */
 fun localEstimate(atlas:GlobalAtlas,c:GlobalCampaign,region:String):LocalEstimate{
  val owners=GlobalCampaignEngine.owners(atlas,c);val owner=owners.getValue(region)
  val ids=owners.filterValues{it==owner}.keys.sorted();val total=c.countries.getValue(owner).population
  val cityCounts=atlas.cities.mapNotNull{it.regionId}.groupingBy{it}.eachCount()
  val weights=ids.associateWith{1L+(cityCounts[it]?:0)+(c.regionalDevelopment[it]?:0)}
  val weightTotal=weights.values.sum();val floors=weights.mapValues{(_,w)->total*w/weightTotal}
  val remainder=total-floors.values.sum();val rank=ids.indexOf(region)
  return LocalEstimate(floors.getValue(region)+if(rank.toLong()<remainder)1 else 0,cityCounts[region]?:0)
 }
 private val kinds=listOf("农业","矿业","商贸")
 private const val maxDeveloped=512
 // Synthetic scenario values, not inferred real-world resources or historical statistics.
 fun profile(seed:Long,region:String):GlobalResourceProfile{
  val rng=Random(seed xor (region.hashCode().toLong()*524287L))
  return GlobalResourceProfile(kinds[rng.nextInt(kinds.size)],rng.nextInt(1,6))
 }
 fun net(resource:GlobalResourceProfile,level:Int,contested:Boolean):Long{
  require(level in 0..5)
  val gross=level.toLong()*(resource.potential+2)
  return ((if(contested)gross/2 else gross)-level).coerceAtLeast(0)
 }
 fun cost(c:GlobalCampaign,region:String)=if(GlobalCampaignEngine.perk(c,"FREE_BUILD"))0L else 15L*(1+(c.regionalDevelopment[region]?:0))
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,region:String,local:Boolean=false):String?=when{
  !GlobalLifeEngine.canGovern(c)->"当前人物无权开发"
  GlobalCampaignEngine.owners(atlas,c)[region]!=c.home->"仅可开发本国区域"
  c.wars.any{it.target==region}||region in c.annualContested->"战区暂不可开发"
  (c.regionalDevelopment[region]?:0)>=5->"开发等级已满"
  region !in c.regionalDevelopment&&c.regionalDevelopment.size>=maxDeveloped->"开发区域数量已达上限"
  local&&GlobalRegionalFinance.balance(c,region)<cost(c,region)->"地方金库不足"
  !local&&c.countries.getValue(c.home).treasury<cost(c,region)->"国库不足"
  else->null
 }
 fun invest(atlas:GlobalAtlas,c:GlobalCampaign,region:String,local:Boolean=false):GlobalCampaign{
  val error=problem(atlas,c,region,local);require(error==null){error.orEmpty()}
  val n=c.countries.getValue(c.home);val fee=cost(c,region);val level=(c.regionalDevelopment[region]?:0)+1
  val funded=if(local)GlobalRegionalFinance.spend(c,region,fee)else c.copy(countries=c.countries+(c.home to n.copy(treasury=n.treasury-fee)))
  return funded.copy(regionalDevelopment=c.regionalDevelopment+(region to level),notes=(c.notes+"【地方】资源开发至${level}级，${if(local)"地方金库"else"国家国库"}支出$fee。").takeLast(32))
 }
 fun income(c:GlobalCampaign,owners:Map<String,String>):Map<String,Long>{
  val contested=c.wars.map{it.target}.toSet()+c.annualContested
  val totals=mutableMapOf<String,Long>()
  for((region,level) in c.regionalDevelopment){
   val owner=owners[region]?:continue
   totals[owner]=(totals[owner]?:0L)+net(profile(c.seed,region),level,region in contested)
  }
  return totals
 }
 // NPC investment uses normal prices, never the player's fantasy perk.
 fun advanceNpc(atlas:GlobalAtlas,c:GlobalCampaign,blockedRegions:Set<String> = emptySet()):GlobalCampaign{
  if(!c.autonomousWorld||c.year>=9999)return c
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val contested=blockedRegions+c.annualContested+c.wars.map{it.target}
  val states=c.countries.toMutableMap();val levels=c.regionalDevelopment.toMutableMap();val funds=c.regionalFunds.toMutableMap()
  val byOwner=owners.entries.groupBy({it.value},{it.key})
  val ids=states.keys.filter{it!=c.home}.sorted()
  if(ids.isEmpty())return c
  val offset=Math.floorMod(c.year,ids.size)
  var built=0;var spent=0L;var localSpent=0L
  for(id in ids.drop(offset)+ids.take(offset)){
   if(built>=4)break
   val n=states.getValue(id)
   if(id in c.fallenStates||n.stability<60||c.wars.any{it.attacker==id||it.defender==id})continue
   val choice=byOwner[id].orEmpty().asSequence().filter{region->
    val level=levels[region]?:0
    val fee=15L*(level+1)
    region !in contested&&level<5&&(region in levels||levels.size<maxDeveloped)&&((funds[region]?.balance?:0L)>=fee||n.treasury>=200L+fee)
   }.minWithOrNull(compareByDescending<String>{profile(c.seed,it).potential}.thenBy{levels[it]?:0}.thenBy{it})?:continue
   val level=(levels[choice]?:0)+1;val fee=15L*level
   levels[choice]=level
   val fund=funds[choice]
   if(fund!=null&&fund.balance>=fee){funds[choice]=fund.copy(balance=fund.balance-fee);localSpent+=fee}
   else states[id]=n.copy(treasury=n.treasury-fee)
   built++;spent+=fee
  }
  if(built==0)return c
  return c.copy(countries=states.toMap(),regionalDevelopment=levels.toMap(),regionalFunds=funds.toMap(),notes=(c.notes+"【地方】NPC资源开发${built}项，中央支出${spent-localSpent}，地方支出$localSpent。").takeLast(32))
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.regions.map{it.id}.toSet()
  require(c.regionalDevelopment.size<=maxDeveloped&&c.regionalDevelopment.keys.all{it in ids}&&c.regionalDevelopment.values.all{it in 1..5})
 }
}
