package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalReign(val person:Int,val name:String,val lineage:Int,val accession:String,val startYear:Int,val startMonth:Int,val endYear:Int?=null,val endMonth:Int?=null,val endReason:String?=null)
object GlobalReignEngine{
 internal fun accession(before:GlobalCampaign,after:GlobalCampaign):GlobalCampaign{
  val p=after.actor?:return after
  if(p.role!="君主"||!p.alive||p.retired||after.reigns.any{it.person==p.id})return after
  val lineage=(before.reigns.maxOfOrNull{it.lineage}?:0)+1
  val kind=if(before.actor?.id==p.id)"转任君主"else"新君即位"
  return after.copy(reigns=(before.reigns+GlobalReign(p.id,p.name,lineage,kind,after.year,after.month)).takeLast(256))
 }
 internal fun end(c:GlobalCampaign,person:Int,reason:String):GlobalCampaign=c.copy(reigns=c.reigns.map{if(it.person==person&&it.endYear==null)it.copy(endYear=c.year,endMonth=c.month,endReason=reason)else it})
 internal fun inherit(before:GlobalCampaign,after:GlobalCampaign):GlobalCampaign{
  val p=after.actor?:return after
  if(p.role!="君主")return after
  val previous=before.reigns.lastOrNull{it.person==before.actor?.id}
  if(previous==null)return after.copy(reigns=after.reigns.map{if(it.person==p.id)it.copy(accession="家族承继（此前王统未记录）")else it})
  return after.copy(reigns=after.reigns.map{if(it.person==p.id)it.copy(lineage=previous.lineage,accession="家族承继")else it})
 }
 fun verify(c:GlobalCampaign){
  val people=(c.lifeRecords.map{it.id}+listOfNotNull(c.actor?.id)).toSet()
  require(c.reigns.size<=256&&c.reigns.map{it.person}.distinct().size==c.reigns.size)
  require(c.reigns.all{r->r.person in people&&GlobalLifeEngine.nameValid(r.name)&&r.lineage>0&&r.accession in listOf("新君即位","转任君主","家族承继","家族承继（此前王统未记录）")&&r.startYear in -5000..c.year&&r.startMonth in 0..11&&(r.startYear<c.year||r.startMonth<=c.month)&&(if(r.endYear==null)r.endMonth==null&&r.endReason==null&&c.actor?.let{it.id==r.person&&it.alive&&!it.retired&&it.role=="君主"}==true else r.endYear in r.startYear..c.year&&(r.endMonth?:-1) in 0..11&&r.endReason!=null&&(r.endYear>r.startYear||r.endMonth!!>=r.startMonth)&&(r.endYear<c.year||r.endMonth!!<=c.month))})
  require(c.reigns.count{it.endYear==null}<=1)
 }
}
