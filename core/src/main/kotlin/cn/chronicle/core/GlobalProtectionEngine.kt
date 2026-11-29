package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalProtectorate(val protector:String,val subject:String,val untilYear:Int)
object GlobalProtectionEngine {
 const val tribute=5L
 const val defenseGrant=10L
 private fun busy(c:GlobalCampaign,id:String)=c.wars.any{it.attacker==id||it.defender==id}||c.seaConflict?.let{it.attacker==id||it.defender==id}==true
 fun attackProblem(c:GlobalCampaign,a:String,b:String):String?{
  val active=c.protectorates.filter{it.untilYear>c.year}
  if(active.any{it.protector==a&&it.subject==b||it.protector==b&&it.subject==a})return "双方存在保护协议"
  val guardian=active.firstOrNull{it.subject==b}?.protector?:return null
  if(GlobalAllianceEngine.active(c,a,guardian)||GlobalPeaceEngine.active(c,a,guardian))return "目标受盟友或停战伙伴保护"
  return null
 }
 fun problem(atlas:GlobalAtlas,c:GlobalCampaign,protector:String,subject:String,borders:GlobalBorderIndex?=null):String?{
  if(protector==subject||protector !in c.countries||subject !in c.countries||protector in c.fallenStates||subject in c.fallenStates)return "须选择两个存续国家"
  if(c.home in listOf(protector,subject)&&!GlobalLifeEngine.canGovern(c))return "当前人物无统治权"
  if(c.year>=9999)return "达到年份上限"
  if(c.protectorates.size>=48||c.protectorates.count{it.protector==protector}>=3||c.protectorates.any{it.subject==protector||it.subject==subject||it.protector==subject})return "保护关系重复、达到上限或产生多级从属"
  if(busy(c,protector)||busy(c,subject))return "交战期间不可签订保护协议"
  if(GlobalNpcEngine.relation(c,protector,subject)<80)return "外交关系须达到80"
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val a=owners.values.count{it==protector};val b=owners.values.count{it==subject}
  if(b==0||a<b*2)return "保护国须拥有至少两倍于对方的行政区域"
  if(subject !in AtlasCountryFocus.neighbors(owners,protector,borders?:GlobalBorderIndex(atlas)))return "双方须有陆地接壤"
  if(c.countries.getValue(protector).treasury<100||c.countries.getValue(subject).treasury<tribute)return "保护国须有100资金，受保护国须有5资金"
  return null
 }
 fun sign(atlas:GlobalAtlas,c:GlobalCampaign,other:String,asProtector:Boolean):GlobalCampaign=if(asProtector)signFor(atlas,c,c.home,other)else signFor(atlas,c,other,c.home)
 internal fun signFor(atlas:GlobalAtlas,c:GlobalCampaign,protector:String,subject:String):GlobalCampaign{
  val reason=problem(atlas,c,protector,subject);require(reason==null){reason.orEmpty()}
  return c.copy(protectorates=c.protectorates+GlobalProtectorate(protector,subject,minOf(9999,c.year+5)),notes=(c.notes+"【外交】${c.countries.getValue(protector).name}与${c.countries.getValue(subject).name}建立五年保护协议。").takeLast(32))
 }
 fun leave(c:GlobalCampaign,other:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  val p=c.protectorates.firstOrNull{GlobalNpcEngine.pair(it.protector,it.subject)==GlobalNpcEngine.pair(c.home,other)}?:error("保护协议不存在")
  return c.copy(protectorates=c.protectorates-p,annualDefenseClaims=c.annualDefenseClaims-p,notes=(c.notes+"【外交】解除保护协议。").takeLast(32))
 }
 internal fun expire(c:GlobalCampaign)=c.copy(protectorates=c.protectorates.filter{it.untilYear>c.year},annualDefenseClaims=c.annualDefenseClaims.filter{it.untilYear>c.year})
 /** Record only a defensive conflict observed during an active pact, never infer a direction from an unordered pair. */
 internal fun rememberDefense(c:GlobalCampaign):GlobalCampaign{
  val defenders=c.wars.map{it.defender}.toSet()+listOfNotNull(c.seaConflict?.defender)
  val claims=(c.annualDefenseClaims+c.protectorates.filter{it.untilYear>c.year&&it.subject in defenders}).distinct()
  return if(claims==c.annualDefenseClaims)c else c.copy(annualDefenseClaims=claims)
 }
 /** Settle the elapsed fiscal year before expiration and before resolving its pending wars. */
 internal fun settle(c:GlobalCampaign,closingYear:Int=c.year):GlobalCampaign{
  require(closingYear==c.year||closingYear==c.year-1)
  val states=c.countries.toMutableMap();var paid=0L;var aid=0L
  fun transfer(from:String,to:String,amount:Long,reserve:Long):Boolean{
   val a=states.getValue(from);val b=states.getValue(to)
   if(a.treasury<amount+reserve||b.treasury>100000000000L-amount)return false
   states[from]=a.copy(treasury=a.treasury-amount);states[to]=b.copy(treasury=b.treasury+amount);return true
  }
  for(p in c.protectorates.sortedBy{it.subject}){
   if(p.untilYear<=closingYear||p.protector in c.fallenStates||p.subject in c.fallenStates)continue
   if(transfer(p.subject,p.protector,tribute,20))paid+=tribute
   val defending=p in c.annualDefenseClaims||c.wars.any{it.defender==p.subject}||c.seaConflict?.defender==p.subject
   if(defending&&transfer(p.protector,p.subject,defenseGrant,50))aid+=defenseGrant
  }
  if(paid==0L&&aid==0L)return c.copy(annualDefenseClaims=emptyList())
  return c.copy(countries=states.toMap(),annualDefenseClaims=emptyList(),notes=(c.notes+"【外交】保护关系年度贡金$paid，防御补助$aid。").takeLast(32))
 }
 internal fun advance(atlas:GlobalAtlas,c:GlobalCampaign,blocked:Set<Pair<String,String>>):GlobalCampaign{
  // New NPC pacts begin after the elapsed year has been settled; no second transfer.
  var x=c
  if(!x.autonomousWorld||x.year>=9999)return x
  var signed=0
  val borders=GlobalBorderIndex(atlas)
  for(r in x.foreignRelations.filter{it.affinity>=80}.sortedWith(compareBy<GlobalForeignRelation>{it.first}.thenBy{it.second})){
   if(signed>=2)break
   if(GlobalNpcEngine.pair(r.first,r.second) in blocked)continue
   for((a,b) in listOf(r.first to r.second,r.second to r.first)){
    if(problem(atlas,x,a,b,borders)==null){x=signFor(atlas,x,a,b);signed++;break}
   }
  }
  return x
 }
 fun verify(c:GlobalCampaign){
  val p=c.protectorates
  require(c.annualDefenseClaims.size<=48&&c.annualDefenseClaims.distinct().size==c.annualDefenseClaims.size&&c.annualDefenseClaims.all{it in p})
  require(p.size<=48&&p.map{it.subject}.distinct().size==p.size&&p.groupingBy{it.protector}.eachCount().values.all{it<=3})
  require(p.map{it.subject}.toSet().intersect(p.map{it.protector}.toSet()).isEmpty())
  require(p.all{it.protector!=it.subject&&it.protector in c.countries&&it.subject in c.countries&&it.protector !in c.fallenStates&&it.subject !in c.fallenStates&&it.untilYear>c.year&&it.untilYear<=9999&&c.wars.none{w->GlobalNpcEngine.pair(w.attacker,w.defender)==GlobalNpcEngine.pair(it.protector,it.subject)}})
 }
}
