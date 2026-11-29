package cn.chronicle.core
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Fictional scenario institutions, not historical claims about source geography. */
@Serializable data class GlobalEraIdentity(val institution:String,val thought:String,val rulerTitle:String,val economicFocus:String,val taxTolerance:Int,val administrationCost:Long,val leader:String,val reformPressure:Int=0,val lastReformYear:Int?=null,val reformCount:Int=0)
data class GlobalEraPresentation(val name:String,val identity:GlobalEraIdentity)
object GlobalEraSociety {
 private data class Pattern(val institution:String,val thought:String,val title:String,val focus:String,val tolerance:Int,val expense:Long,val suffix:String)
 private val ancient=listOf(Pattern("王国","宗法礼治","国君","农业与田赋",24,0,"国"),Pattern("帝国","法制集权","皇帝","仓储与工艺",28,2,"帝国"),Pattern("城邦联盟","公议自治","执政官","商贸与手工业",22,0,"城邦"),Pattern("部族联盟","长老议事","首领","牧业与交换",25,1,"部族"))
 private val medieval=listOf(Pattern("封建王国","封建契约","国王","庄园农业",26,1,"王国"),Pattern("皇朝","礼法与官僚治理","皇帝","田赋与官营",28,2,"王朝"),Pattern("商贸共和国","行会自治","执政官","港口与市集",22,0,"共和国"),Pattern("领地联盟","地方议会","盟主","手工业与农业",24,1,"联盟"))
 private val earlyModern=listOf(Pattern("中央集权王国","国家集权","国王","制造业与贸易",28,2,"王国"),Pattern("立宪王国","宪章与议会","君主","工商与税制改革",24,1,"王国"),Pattern("共和政体","公民议政","总统","贸易与工业",22,0,"共和国"),Pattern("联邦政体","地方自治","联邦首长","区域协作",24,1,"联邦"))
 private val modern=listOf(Pattern("议会共和国","代议治理","总理","服务业与制造业",23,1,"共和国"),Pattern("联邦共和国","联邦自治","总统","地区协作与工业",24,1,"联邦"),Pattern("立宪君主国","宪政议会","君主","贸易与公共服务",23,1,"王国"),Pattern("集中行政政体","行政协调","国家首长","基础设施与产业",28,2,"国家"))
 private val prefixes="青玄云宁昭景沧岚星川辰明澄远北南东西金平安永晨海"
 private val stems="原岳泽河阳岭林谷港川野沙泉山平湖城宁华云明海岛岚"
 private fun patterns(era:String)=when(era){"古代"->ancient;"中世纪"->medieval;"近代"->earlyModern;"现代"->modern;else->ancient+medieval+earlyModern+modern}
 private fun generate(era:String,seed:Long,id:String):GlobalEraPresentation{
  val r=Random(seed xor id.fold(17L){a,ch->a*1000003L+ch.code})
  val p=patterns(era).let{it[r.nextInt(it.size)]}
  val name=prefixes[r.nextInt(prefixes.length)].toString()+stems[r.nextInt(stems.length)]+p.suffix
  return GlobalEraPresentation(name,GlobalEraIdentity(p.institution,p.thought,p.title,p.focus,p.tolerance,p.expense,GlobalAppointments.name(r.nextLong())))
 }
 fun preview(atlas:GlobalAtlas,era:String,seed:Long,rename:Boolean,reserved:Set<String> = emptySet()):Map<String,GlobalEraPresentation>{
  require(era in GlobalCampaignEngine.eras)
  val used=reserved.toMutableSet()
  return atlas.countries.sortedBy{it.id}.associate{country->
   val p=generate(era,seed,country.id)
   var name=if(rename)p.name else country.sourceName.ifBlank{country.id}
   if(rename){var suffix=2;while(!used.add(name)){name=p.name+suffix;suffix++}}
   country.id to p.copy(name=name)
  }
 }
 fun apply(atlas:GlobalAtlas,c:GlobalCampaign,rename:Boolean):GlobalCampaign{
  val originals=atlas.countries.associate{it.id to it.sourceName.ifBlank{it.id}}
  val eligible=c.countries.filter{(id,n)->rename&&id in originals&&n.name==originals[id]&&n.identity==null}.keys
  val preserved=c.countries.filterKeys{it !in eligible}.values.map{it.name}.toSet()
  val plan=preview(atlas,c.era,c.seed,rename,preserved)
  val next=c.countries.mapValues{(id,n)->if(n.identity!=null)n else n.copy(name=if(id in eligible)plan.getValue(id).name else n.name,identity=plan[id]?.identity?:generate(c.era,c.seed,id).identity)}
  if(next==c.countries)return c
  return c.copy(countries=next,notes=(c.notes+"【时代】按${c.era}生成架空政体、思想和治理资料；疆域与存档身份不变。").takeLast(32))
 }
 fun forNewState(era:String,seed:Long,id:String)=generate(era,seed,id).identity
 const val reformCost=30L
 const val cooldown=5
 /** Institutions are era-bounded templates. Changing one preserves the actor, name and territory. */
 fun options(c:GlobalCampaign,id:String):List<GlobalEraIdentity>{
  val current=c.countries[id]?.identity?:return emptyList()
  return patterns(c.era).filter{it.institution!=current.institution}.map{p->
   current.copy(institution=p.institution,thought=p.thought,rulerTitle=p.title,economicFocus=p.focus,taxTolerance=p.tolerance,administrationCost=p.expense)
  }
 }
 fun problem(c:GlobalCampaign,id:String):String?{
  val n=c.countries[id]?:return "国家不存在"
  val p=n.identity?:return "尚未生成时代制度"
  return when{
   id==c.home&&!GlobalLifeEngine.canGovern(c)->"当前人物无改革权限"
   id in c.fallenStates->"国家已失去存续资格"
   c.wars.any{it.attacker==id||it.defender==id}->"战争期间暂缓改革"
   c.seaConflict?.let{it.attacker==id||it.defender==id}==true->"海上争端期间暂缓改革"
   p.lastReformYear?.let{c.year-it<cooldown}==true->"制度改革冷却中（5年）"
   p.reformCount>=3000->"改革记录达到上限"
   n.stability<40->"国家稳定度不足40"
   n.treasury<reformCost->"国库不足30"
   else->null
  }
 }
 private fun transition(c:GlobalCampaign,id:String,institution:String):GlobalCampaign{
  val reason=problem(c,id);require(reason==null){reason.orEmpty()}
  val n=c.countries.getValue(id);val p=n.identity!!
  val target=options(c,id).firstOrNull{it.institution==institution}?:error("所选政体不适用于当前时代")
  val changed=target.copy(lastReformYear=c.year,reformCount=p.reformCount+1,reformPressure=(p.reformPressure-35).coerceAtLeast(0))
  val updated=n.copy(identity=changed,treasury=n.treasury-reformCost,stability=(n.stability-5).coerceAtLeast(0))
  return c.copy(countries=c.countries+(id to updated),notes=(c.notes+"【政制】${n.name}由${p.institution}改革为${changed.institution}；思想转为${changed.thought}，支出30，稳定度-5。").takeLast(32))
 }
 fun reform(c:GlobalCampaign,institution:String):GlobalCampaign{
  GlobalLifeEngine.requireGovern(c)
  return transition(c,c.home,institution)
 }
 fun advance(c:GlobalCampaign):GlobalCampaign{
  val states=c.countries.mapValues{(id,n)->
   val p=n.identity?:return@mapValues n
   if(id in c.fallenStates)return@mapValues n
   val change=when{
    n.stability<40->8
    n.tax>p.taxTolerance->5
    n.stability<60->2
    else->-3
   }
   n.copy(identity=p.copy(reformPressure=(p.reformPressure+change).coerceIn(0,100)))
  }
  var next=c.copy(countries=states)
  if(!c.autonomousWorld)return next
  val candidates=states.keys.filter{it!=c.home&&states.getValue(it).identity?.reformPressure?.let{p->p>=60}==true}.sorted()
  if(candidates.isEmpty())return next
  val offset=Math.floorMod(c.year,candidates.size)
  var count=0
  for(id in candidates.drop(offset)+candidates.take(offset)){
   if(count>=4)break
   val n=next.countries.getValue(id);val p=n.identity?:continue
   if(problem(next,id)!=null||n.treasury<reformCost+60)continue
   // Only a reform with an actual fiscal or taxation advantage is considered.
   val target=options(next,id).filter{it.taxTolerance>p.taxTolerance||it.administrationCost<p.administrationCost}
    .sortedWith(compareBy<GlobalEraIdentity>{(n.tax-it.taxTolerance).coerceAtLeast(0)}.thenBy{it.administrationCost}.thenByDescending{it.taxTolerance}.thenBy{it.institution}).firstOrNull()?:continue
   next=transition(next,id,target.institution);count++
  }
  return next
 }
 fun verify(c:GlobalCampaign){
  val options=patterns(c.era)
  require(c.countries.values.all{n->n.identity?.let{p->GlobalLifeEngine.nameValid(p.leader)&&p.reformPressure in 0..100&&p.reformCount in 0..3000&&(p.lastReformYear?.let{it in -5000..c.year}?: (p.reformCount==0))&&(p.reformCount==0)==(p.lastReformYear==null)&&options.any{it.institution==p.institution&&it.thought==p.thought&&it.title==p.rulerTitle&&it.focus==p.economicFocus&&it.tolerance==p.taxTolerance&&it.expense==p.administrationCost}}?:true}){"时代制度数据无效"}
 }
}
