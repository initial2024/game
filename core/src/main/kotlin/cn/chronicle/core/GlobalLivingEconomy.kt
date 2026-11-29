package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalCommodityStock(val stock:Int=0,val production:Int=0,val consumption:Int=0,val shortage:Int=0,val price:Int=1)
@Serializable data class GlobalMarketState(val goods:Map<String,GlobalCommodityStock> = emptyMap())
@Serializable data class GlobalMigration(val year:Int,val from:String,val to:String,val people:Long)
object GlobalLivingEconomy{
 val goods=listOf("农业","矿业","商贸")
 private const val stockLimit=10000
 private const val flowLimit=64
 fun setEnabled(c:GlobalCampaign,enabled:Boolean)=c.copy(livingEconomy=enabled,notes=(c.notes+if(enabled)"【经济】启用模拟库存、市场与人口迁移。"else"【经济】暂停库存、市场与人口迁移；既有库存保留。").takeLast(32))
 private fun price(stock:Int,shortage:Int)= (2+shortage/10+(if(stock==0)2 else 0)-stock/100).coerceIn(1,12)
 private fun pairs(owners:Map<String,String>,borders:GlobalBorderIndex):List<Pair<String,String>>{
  val out=linkedSetOf<Pair<String,String>>()
  for((region,id) in owners)for(other in borders.neighbors(region)){val b=owners[other]?:continue;if(id!=b)out.add(GlobalNpcEngine.pair(id,b))}
  return out.sortedWith(compareBy<Pair<String,String>>{it.first}.thenBy{it.second})
 }
 private fun allowed(c:GlobalCampaign,a:String,b:String,blocked:Set<Pair<String,String>>)=GlobalNpcEngine.pair(a,b) !in blocked&&c.wars.none{GlobalNpcEngine.pair(it.attacker,it.defender)==GlobalNpcEngine.pair(a,b)}&&c.seaConflict?.let{GlobalNpcEngine.pair(it.attacker,it.defender)==GlobalNpcEngine.pair(a,b)}!=true
 internal fun advance(atlas:GlobalAtlas,c:GlobalCampaign,blocked:Set<Pair<String,String>> = emptySet()):GlobalCampaign{
  if(!c.livingEconomy)return c
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val owned=owners.entries.groupBy({it.value},{it.key})
  val neighbors=pairs(owners,GlobalBorderIndex(atlas))
  val states=c.countries.toMutableMap()
  val market=mutableMapOf<String,MutableMap<String,GlobalCommodityStock>>()
  for((id,regions) in owned.toSortedMap()){
   if(id in c.fallenStates)continue
   val n=states.getValue(id)
   val supplies=mutableMapOf<String,Int>()
   for(region in regions){
    val p=GlobalRegionalEconomy.profile(c.seed,region)
    val quantity=p.potential*(1+(c.regionalDevelopment[region]?:0))
    supplies[p.kind]=((supplies[p.kind]?:0)+quantity).coerceAtMost(stockLimit)
   }
   val row=mutableMapOf<String,GlobalCommodityStock>()
   val demand=(n.population/100000L).coerceIn(1,200).toInt()
   for(g in goods){
    val produced=supplies[g]?:0
    val available=((c.market[id]?.goods?.get(g)?.stock?:0)+produced).coerceAtMost(stockLimit)
    val needed=if(g=="农业")demand else (demand/3).coerceAtLeast(1)
    val used=minOf(available,needed);val left=available-used;val unmet=needed-used
    row[g]=GlobalCommodityStock(left,produced,used,unmet,price(left,unmet))
   }
   market[id]=row
  }
  var deals=0;var volume=0;var spending=0L
  val offset=if(neighbors.isEmpty())0 else Math.floorMod(c.year,neighbors.size)
  val rotated=neighbors.drop(offset)+neighbors.take(offset)
  for((a,b) in rotated){
   if(deals>=24)break
   if(a !in market||b !in market||!allowed(c,a,b,blocked)||GlobalNpcEngine.relation(c,a,b)<50)continue
   for(g in goods){
    if(deals>=24)break
    val x=market.getValue(a).getValue(g);val y=market.getValue(b).getValue(g)
    val (seller,buyer)=when{x.stock>0&&y.shortage>0->a to b;y.stock>0&&x.shortage>0->b to a;else->continue}
    val sr=market.getValue(seller);val br=market.getValue(buyer);val s=sr.getValue(g);val d=br.getValue(g)
    val sn=states.getValue(seller);val bn=states.getValue(buyer);val cost=((s.price+d.price)/2).coerceAtLeast(1)
    val qty=minOf(s.stock,d.shortage,20,((bn.treasury-20).coerceAtLeast(0)/cost).coerceAtMost(20).toInt(),((100000000000L-sn.treasury)/cost).coerceAtMost(20).toInt())
    if(qty<=0)continue
    val paid=qty.toLong()*cost
    states[seller]=sn.copy(treasury=sn.treasury+paid);states[buyer]=bn.copy(treasury=bn.treasury-paid)
    sr[g]=s.copy(stock=s.stock-qty,price=price(s.stock-qty,s.shortage))
    br[g]=d.copy(consumption=d.consumption+qty,shortage=d.shortage-qty,price=price(d.stock,d.shortage-qty))
    deals++;volume+=qty;spending+=paid
   }
  }
  val flows=mutableListOf<GlobalMigration>();val used=mutableSetOf<String>()
  for((a,b) in rotated){
   if(flows.size>=8)break
   if(a !in market||b !in market||a in used||b in used||!allowed(c,a,b,blocked)||GlobalNpcEngine.relation(c,a,b)<40)continue
   fun score(id:String):Int{val n=states.getValue(id);return n.stability+n.prosperity-market.getValue(id).getValue("农业").shortage.coerceAtMost(30)}
   val diff=score(a)-score(b)
   if(kotlin.math.abs(diff)<25)continue
   val (from,to)=if(diff>0)b to a else a to b
   val source=states.getValue(from);val dest=states.getValue(to)
   val people=minOf(source.population/200,source.population-1,100000000000L-dest.population,50000L)
   if(people<=0)continue
   states[from]=source.copy(population=source.population-people);states[to]=dest.copy(population=dest.population+people)
   flows.add(GlobalMigration(c.year,from,to,people));used.add(from);used.add(to)
  }
  return c.copy(countries=states.toMap(),market=market.mapValues{GlobalMarketState(it.value.toMap())},migrationHistory=(c.migrationHistory+flows).takeLast(flowLimit),notes=(c.notes+"【经济】资源交易${deals}项、数量$volume、资金$spending；跨国迁移${flows.sumOf{it.people}}人。").takeLast(32))
 }
 fun verify(c:GlobalCampaign){
  require(c.market.keys.all{it in c.countries&&it !in c.fallenStates})
  require(c.market.values.all{m->m.goods.keys==goods.toSet()&&m.goods.values.all{it.stock in 0..stockLimit&&it.production in 0..stockLimit&&it.consumption in 0..200&&it.shortage in 0..200&&it.price in 1..12}})
  require(c.migrationHistory.size<=flowLimit&&c.migrationHistory.all{it.year<=c.year&&it.from!=it.to&&it.from in c.countries&&it.to in c.countries&&it.people in 1..50000})
 }
}
