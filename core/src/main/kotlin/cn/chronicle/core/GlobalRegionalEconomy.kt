package cn.chronicle.core

import kotlin.random.Random

data class GlobalResourceProfile(val kind:String,val potential:Int)
object GlobalRegionalEconomy {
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
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,region:String):String?=when{
  !GlobalLifeEngine.canGovern(c)->"当前人物无权开发"
  GlobalCampaignEngine.owners(atlas,c)[region]!=c.home->"仅可开发本国区域"
  c.wars.any{it.target==region}->"战区暂不可开发"
  (c.regionalDevelopment[region]?:0)>=5->"开发等级已满"
  region !in c.regionalDevelopment&&c.regionalDevelopment.size>=maxDeveloped->"开发区域数量已达上限"
  c.countries.getValue(c.home).treasury<cost(c,region)->"国库不足"
  else->null
 }
 fun invest(atlas:GlobalAtlas,c:GlobalCampaign,region:String):GlobalCampaign{
  val error=problem(atlas,c,region);require(error==null){error.orEmpty()}
  val n=c.countries.getValue(c.home);val fee=cost(c,region);val level=(c.regionalDevelopment[region]?:0)+1
  return c.copy(countries=c.countries+(c.home to n.copy(treasury=n.treasury-fee)),regionalDevelopment=c.regionalDevelopment+(region to level),notes=(c.notes+"【地方】资源开发至$level级，支出$fee。").takeLast(32))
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
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.regions.map{it.id}.toSet()
  require(c.regionalDevelopment.size<=maxDeveloped&&c.regionalDevelopment.keys.all{it in ids}&&c.regionalDevelopment.values.all{it in 1..5})
 }
}
